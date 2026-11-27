package com.gremlinkitchen.backend.service;

import java.time.Duration;
import java.time.Instant;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.stream.Stream;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;

import com.gremlinkitchen.backend.dto.PantryResponse;
import com.gremlinkitchen.backend.errors.GenerationError;
import com.gremlinkitchen.backend.model.Craving;
import com.gremlinkitchen.backend.model.ForbiddenIngredient;
import com.gremlinkitchen.backend.model.GenerationContext;
import com.gremlinkitchen.backend.model.GenerationOutcome;
import com.gremlinkitchen.backend.errors.ProviderErrorCause;
import com.gremlinkitchen.backend.model.RawCorrectionResult;
import com.gremlinkitchen.backend.model.RawGenerationResult;
import com.gremlinkitchen.backend.model.RawRecipe;
import com.gremlinkitchen.backend.model.RecipeValidationResult;
import com.gremlinkitchen.backend.model.RecipeValidationResult.RejectionReason;
import com.gremlinkitchen.backend.model.RejectedRecipe;

/**
 * Orchestrates recipe generation: reads the pantry, calls the configured {@link RecipeGenerator},
 * validates structure, retries on a globally invalid response, checks pantry consistency, and maps
 * every failure to one of the contract's errors (spec.md FR-001 to FR-022). The optional craving of the
 * moment (feature 008) only orients the model: it never relaxes the pantry consistency check, which is
 * applied to every recipe, and it is never logged. The declared allergens (feature 009) filter the
 * pantry before the call and reject trapped recipes after it; an unreadable profile refuses the generation.
 * Recipes rejected by those checks are handed once to the {@link RecipeCorrector} (feature 016) when fewer than
 * {@code recipesPerRequest} valid recipes remain; every corrected recipe goes through all the checks again.
 */
@Service
public class GenerationService {

    private static final Logger LOGGER = LoggerFactory.getLogger(GenerationService.class);
    private static final Duration RATE_LIMIT_WINDOW = Duration.ofHours(1);
    private static final String CRAVING_TOO_LONG_MESSAGE =
            "La demande est invalide : l'envie du moment ne doit pas dépasser " + Craving.MAX_LENGTH + " caractères.";
    private static final String NOTICE_TEMPLATE =
            "L'ingrédient « %s » mentionné dans votre envie n'est pas disponible dans votre garde-manger.";
    private static final int MAX_NOTICE_NAME_LENGTH = 100;
    private static final int MAX_NOTICES = 5;
    private static final int MAX_FORBIDDEN_NAME_LENGTH = 100;
    private static final int MAX_FORBIDDEN_INGREDIENTS = 20;

    private final PantryReader pantryReader;
    private final RecipeGenerator recipeGenerator;
    private final RecipeResponseValidator responseValidator;
    private final PantryConsistencyChecker consistencyChecker;
    private final ProviderKeyValidator keyValidator;
    private final GenerationProperties properties;
    private final ProfileService profileService;
    private final AllergenGuard allergenGuard;
    private final RecipeCorrector recipeCorrector;

    private final AtomicInteger generationsInWindow = new AtomicInteger();
    private volatile Instant windowStart = Instant.now();

    public GenerationService(
            PantryReader pantryReader,
            RecipeGenerator recipeGenerator,
            RecipeResponseValidator responseValidator,
            PantryConsistencyChecker consistencyChecker,
            ProviderKeyValidator keyValidator,
            GenerationProperties properties,
            ProfileService profileService,
            AllergenGuard allergenGuard,
            RecipeCorrector recipeCorrector) {
        this.pantryReader = pantryReader;
        this.recipeGenerator = recipeGenerator;
        this.responseValidator = responseValidator;
        this.consistencyChecker = consistencyChecker;
        this.keyValidator = keyValidator;
        this.properties = properties;
        this.profileService = profileService;
        this.allergenGuard = allergenGuard;
        this.recipeCorrector = recipeCorrector;
    }

    /**
     * @param rawCraving the craving of the moment as received (may be {@code null}, empty or blank,
     *                   meaning no craving); validated before anything else, never logged
     */
    public GenerationOutcome generate(String rawCraving) {
        if (Craving.isTooLong(rawCraving)) {
            logAttemptsUsed(0);
            return new GenerationOutcome.Failure(GenerationError.INVALID_REQUEST, CRAVING_TOO_LONG_MESSAGE);
        }
        PantryResponse pantry = pantryReader.read();
        if (pantry.ingredients().isEmpty()) {
            LOGGER.info("Generation requested with an empty pantry; returning GENERATION_IMPOSSIBLE without calling the generator");
            logAttemptsUsed(0);
            return generationImpossible();
        }
        if (isRateLimited()) {
            LOGGER.warn("Generation rate limit reached ({} per hour); returning SERVICE_UNAVAILABLE", properties.maxGenerationsPerPeriod());
            logAttemptsUsed(0);
            return serviceUnavailable(GenerationError.SERVICE_UNAVAILABLE.defaultMessage());
        }
        if (!keyValidator.isKeyAvailable()) {
            logAttemptsUsed(0);
            return serviceUnavailable(GenerationError.SERVICE_UNAVAILABLE.defaultMessage());
        }

        List<String> allergens;
        try {
            allergens = profileService.readProfile().allergenNames();
        } catch (RuntimeException exception) {
            // Fail closed on any profile read failure (ProfileUnreadableException or not): never generate
            // without a reliable allergen control. The try block holds only the profile read.
            LOGGER.warn("Profile unreadable; refusing to generate without allergen control", exception);
            logAttemptsUsed(0);
            return serviceUnavailable(GenerationError.SERVICE_UNAVAILABLE.defaultMessage());
        }
        Craving craving = Craving.of(rawCraving);
        if (allergens.isEmpty()) {
            return attemptGeneration(pantry, new GenerationContext(allergens, craving), List.of());
        }

        AllergenGuard.FilteredPantry filtered = allergenGuard.filterPantry(pantry, allergens);
        PantryResponse filteredPantry = filtered.pantry();
        List<String> notices = allergenGuard.noticesFor(filtered, allergens);
        if (filteredPantry.ingredients().isEmpty()) {
            LOGGER.info("Every pantry ingredient matches a declared allergen; returning GENERATION_IMPOSSIBLE without calling the generator");
            logAttemptsUsed(0);
            return generationImpossible(notices);
        }
        return attemptGeneration(filteredPantry, new GenerationContext(allergens, craving), notices);
    }

    /**
     * Runs the retry loop (feature 014): a structurally invalid response is retried silently, an
     * all-rejected-for-allergen response is retried with the cumulated forbidden ingredients added to
     * the next attempt's context. FR-008 tie-break: once attempts are exhausted, the returned error
     * always reflects the LAST attempt's own classification, never a history of prior attempts — a last
     * attempt that is structurally invalid yields MODEL_RESPONSE_INVALID even if earlier attempts were
     * rejected for an allergen, and conversely a last attempt rejected for an allergen yields
     * GENERATION_IMPOSSIBLE even if earlier attempts were structurally invalid.
     * The corrector (feature 016) acts only once the retries are over, on the last attempt's rejected
     * recipes (research R1, D17); when it recovers nothing, the error above is returned unchanged.
     */
    private GenerationOutcome attemptGeneration(PantryResponse pantry, GenerationContext initialContext, List<String> notices) {
        Set<ForbiddenIngredient> cumulativeForbiddenIngredients = new LinkedHashSet<>(initialContext.forbiddenIngredients());
        GenerationContext context = initialContext;
        RawGenerationResult.Success lastInvalidResponse = null;
        List<RecipeValidationResult> lastInvalidResults = List.of();

        for (int attempt = 1; attempt <= properties.maxAttempts(); attempt++) {
            RawGenerationResult result = recipeGenerator.generate(pantry, context);

            if (result instanceof RawGenerationResult.Failure failure) {
                logAttemptsUsed(attempt);
                return mapProviderFailure(failure);
            }

            RawGenerationResult.Success success = (RawGenerationResult.Success) result;
            List<RecipeValidationResult> structuralResults = success.recipes().stream()
                    .map(responseValidator::validateStructure)
                    .toList();

            if (responseValidator.isResponseGloballyInvalid(structuralResults)) {
                LOGGER.warn("Model response structurally invalid (attempt {}/{})", attempt, properties.maxAttempts());
                lastInvalidResponse = success;
                lastInvalidResults = structuralResults;
                continue;
            }

            List<RawRecipe> structurallyValidRecipes = structuralResults.stream()
                    .filter(RecipeValidationResult::isAccepted)
                    .map(RecipeValidationResult::recipe)
                    .toList();

            if (context.allergens().isEmpty()) {
                logAttemptsUsed(attempt);
                return acceptConsistentRecipes(
                        structuralResults, pantry, context, notices, success.unavailableCravingIngredients());
            }

            List<RawRecipe> allergenSafeRecipes = safeRecipesAmong(structurallyValidRecipes, context.allergens());

            if (!allergenSafeRecipes.isEmpty()) {
                // FR-016 (009): at least one safe recipe in this attempt is enough, never retry for the others.
                logAttemptsUsed(attempt);
                return acceptConsistentRecipes(
                        structuralResults, pantry, context, notices, success.unavailableCravingIngredients());
            }

            for (ForbiddenIngredient forbidden : forbiddenIngredientsOf(structurallyValidRecipes, context.allergens())) {
                if (cumulativeForbiddenIngredients.size() >= MAX_FORBIDDEN_INGREDIENTS) {
                    break;
                }
                cumulativeForbiddenIngredients.add(sanitized(forbidden));
            }

            if (attempt == properties.maxAttempts()) {
                LOGGER.warn("Every structurally valid recipe still rejected for a declared allergen after {} attempts",
                        properties.maxAttempts());
                logAttemptsUsed(attempt);
                return acceptConsistentRecipes(
                        structuralResults, pantry, context, notices, success.unavailableCravingIngredients());
            }

            LOGGER.warn("Every structurally valid recipe rejected for a declared allergen (attempt {}/{}, {} forbidden ingredient(s) cumulated)",
                    attempt, properties.maxAttempts(), cumulativeForbiddenIngredients.size());
            context = context.withForbiddenIngredients(List.copyOf(cumulativeForbiddenIngredients));
        }

        LOGGER.warn("Model response still invalid after {} attempts", properties.maxAttempts());
        logAttemptsUsed(properties.maxAttempts());
        List<RawRecipe> correctedRecipes = recipesAfterCorrection(lastInvalidResults, pantry, context);
        if (correctedRecipes.isEmpty()) {
            return new GenerationOutcome.Failure(
                    GenerationError.MODEL_RESPONSE_INVALID, GenerationError.MODEL_RESPONSE_INVALID.defaultMessage());
        }
        return success(correctedRecipes, pantry, context, notices, lastInvalidResponse.unavailableCravingIngredients());
    }

    /** The structurally valid recipes among {@code recipes} not rejected by the allergen guard. */
    private List<RawRecipe> safeRecipesAmong(List<RawRecipe> recipes, List<String> allergens) {
        return recipes.stream()
                .filter(recipe -> !allergenGuard.rejectsRecipe(recipe, allergens))
                .toList();
    }

    /** The forbidden ingredients (one per allergen match) found across every recipe of {@code recipes}. */
    private List<ForbiddenIngredient> forbiddenIngredientsOf(List<RawRecipe> recipes, List<String> allergens) {
        return recipes.stream()
                .flatMap(recipe -> allergenGuard.matchingIngredients(recipe, allergens).stream())
                .toList();
    }

    /**
     * The ingredient name comes from the model's own output and is fed back into the next prompt: strip it
     * and truncate it so a runaway or hostile response cannot inflate or steer the retry prompt.
     */
    private static ForbiddenIngredient sanitized(ForbiddenIngredient forbidden) {
        String name = forbidden.ingredientName().strip();
        if (name.codePointCount(0, name.length()) > MAX_FORBIDDEN_NAME_LENGTH) {
            name = name.substring(0, name.offsetByCodePoints(0, MAX_FORBIDDEN_NAME_LENGTH));
        }
        return new ForbiddenIngredient(name, forbidden.allergen());
    }

    /**
     * Applies the allergen then pantry checks to the structural results of a response and lets the corrector
     * repair the rejected ones when needed; GENERATION_IMPOSSIBLE when no recipe is left.
     */
    private GenerationOutcome acceptConsistentRecipes(
            List<RecipeValidationResult> structuralResults, PantryResponse pantry, GenerationContext context,
            List<String> notices, List<String> unavailableCravingIngredients) {
        List<RawRecipe> consistentRecipes = recipesAfterCorrection(structuralResults, pantry, context);

        if (consistentRecipes.isEmpty()) {
            LOGGER.info("No recipe remained consistent with the pantry; returning GENERATION_IMPOSSIBLE");
            return generationImpossible(notices);
        }
        return success(consistentRecipes, pantry, context, notices, unavailableCravingIngredients);
    }

    private GenerationOutcome success(
            List<RawRecipe> recipes, PantryResponse pantry, GenerationContext context, List<String> notices,
            List<String> unavailableCravingIngredients) {
        List<String> cravingNotices = context.craving().isPresent()
                ? missingCravingIngredientNotices(unavailableCravingIngredients, pantry)
                : List.of();
        return new GenerationOutcome.Success(recipes, mergeNotices(notices, cravingNotices));
    }

    /**
     * The valid recipes of a response (allergen then pantry checks applied to the structurally valid ones),
     * completed, when some were rejected and fewer than {@code recipesPerRequest} are valid, by the recipes the
     * corrector managed to repair: originals first, capped at {@code recipesPerRequest}.
     */
    private List<RawRecipe> recipesAfterCorrection(
            List<RecipeValidationResult> structuralResults, PantryResponse pantry, GenerationContext context) {
        List<RecipeValidationResult> checkedResults = structuralResults.stream()
                .map(result -> checkAllergensAndPantry(result, pantry, context))
                .toList();
        List<RawRecipe> validRecipes = checkedResults.stream()
                .filter(RecipeValidationResult::isAccepted)
                .map(RecipeValidationResult::recipe)
                .limit(properties.recipesPerRequest())
                .toList();
        List<RejectedRecipe> rejectedRecipes = checkedResults.stream()
                .filter(result -> !result.isAccepted() && result.recipe() != null)
                .map(result -> new RejectedRecipe(result.recipe(), result.rejectionReason(), result.offendingValue()))
                .toList();

        if (rejectedRecipes.isEmpty() || validRecipes.size() >= properties.recipesPerRequest()) {
            return validRecipes;
        }
        return Stream.concat(validRecipes.stream(), correctedRecipes(rejectedRecipes, pantry, context).stream())
                .limit(properties.recipesPerRequest())
                .toList();
    }

    /** A structurally accepted result goes through the allergen then the pantry check; a rejected one is kept as is. */
    private RecipeValidationResult checkAllergensAndPantry(
            RecipeValidationResult structuralResult, PantryResponse pantry, GenerationContext context) {
        if (!structuralResult.isAccepted()) {
            return structuralResult;
        }
        RawRecipe recipe = structuralResult.recipe();
        Optional<String> allergen = allergenGuard.firstRejectingAllergen(recipe, context.allergens());
        if (allergen.isPresent()) {
            return RecipeValidationResult.rejected(recipe, RejectionReason.ALLERGEN, allergen.get());
        }
        return consistencyChecker.check(recipe, pantry);
    }

    /**
     * Asks the corrector once and keeps the corrected recipes that pass every check again. On a technical
     * failure nothing is recovered: the caller falls back on the original valid recipes (D7). Logs exactly one
     * line per call (D14): model, number of recipes sent, rejection reasons, number recovered or technical cause;
     * never any recipe content, offending value or craving.
     */
    private List<RawRecipe> correctedRecipes(List<RejectedRecipe> rejectedRecipes, PantryResponse pantry, GenerationContext context) {
        List<RejectionReason> reasons = rejectedRecipes.stream().map(RejectedRecipe::reason).toList();
        RawCorrectionResult result = recipeCorrector.correct(rejectedRecipes, pantry, context);
        if (result instanceof RawCorrectionResult.Failure failure) {
            LOGGER.warn("Corrector (model {}) failed: {} recipe(s) sent, rejection reasons {}, cause {}: {}",
                    properties.correctorModel(), rejectedRecipes.size(), reasons, failure.cause(), failure.technicalDetail());
            return List.of();
        }
        List<RawRecipe> recovered = ((RawCorrectionResult.Success) result).recipes().stream()
                .map(responseValidator::validateStructure)
                .map(structuralResult -> checkAllergensAndPantry(structuralResult, pantry, context))
                .filter(RecipeValidationResult::isAccepted)
                .map(RecipeValidationResult::recipe)
                .toList();
        LOGGER.info("Corrector (model {}) answered: {} recipe(s) sent, rejection reasons {}, {} recipe(s) recovered",
                properties.correctorModel(), rejectedRecipes.size(), reasons, recovered.size());
        return recovered;
    }

    /** Allergen notices first, then craving notices (production order), capped at the contract's maximum. */
    private static List<String> mergeNotices(List<String> allergenNotices, List<String> cravingNotices) {
        return Stream.concat(allergenNotices.stream(), cravingNotices.stream())
                .limit(MAX_NOTICES)
                .toList();
    }

    /**
     * Turns names the model reported as absent from the craving into user-facing notices, in this
     * exact order: strip surrounding whitespace, drop blank names, drop oversized names, deduplicate
     * case/accent/plural variants of the same ingredient, drop tolerated base ingredients (salt,
     * water...) and names really present in the pantry (the model's claim is never trusted), format
     * the message with the stripped name, then apply the contract's safety truncation.
     */
    private List<String> missingCravingIngredientNotices(List<String> reportedNames, PantryResponse pantry) {
        Set<String> seenKeys = new LinkedHashSet<>();
        return reportedNames.stream()
                .map(String::strip)
                .filter(name -> !name.isEmpty())
                .filter(name -> name.codePointCount(0, name.length()) <= MAX_NOTICE_NAME_LENGTH)
                .filter(name -> seenKeys.add(IngredientNameNormalizer.singularKey(name)))
                .filter(name -> !consistencyChecker.isToleratedBaseIngredient(name))
                .filter(name -> !consistencyChecker.isAvailable(name, pantry))
                .map(NOTICE_TEMPLATE::formatted)
                .limit(MAX_NOTICES)
                .toList();
    }

    /**
     * FR-015: logs how many attempts a request used, with no personal data (count only). Called on
     * every exit path of {@code generate}, including the early returns before {@link
     * #attemptGeneration} is ever invoked (craving too long, empty pantry, rate limit, missing
     * provider key, unreadable profile, fully allergen-filtered pantry): those genuinely used zero
     * attempts, so {@code 0} is the accurate count, not a placeholder.
     */
    private void logAttemptsUsed(int attemptsUsed) {
        LOGGER.info("Generation request used {} attempt(s)", attemptsUsed);
    }

    private GenerationOutcome mapProviderFailure(RawGenerationResult.Failure failure) {
        String reason = switch (failure.cause()) {
            case INVALID_KEY -> "clé refusée";
            case QUOTA_EXCEEDED -> "quota dépassé";
            case UNAVAILABLE -> "fournisseur indisponible";
            case TIMEOUT -> "délai maximal dépassé";
        };
        LOGGER.warn("Provider call failed ({}): {}", reason, failure.technicalDetail());

        String message = failure.cause() == ProviderErrorCause.QUOTA_EXCEEDED
                ? "Le service est momentanément indisponible (quota dépassé). Veuillez réessayer plus tard."
                : GenerationError.SERVICE_UNAVAILABLE.defaultMessage();
        return serviceUnavailable(message);
    }

    private GenerationOutcome generationImpossible() {
        return generationImpossible(List.of());
    }

    /**
     * @param notices allergen notices (research.md R9) that would otherwise be lost: GENERATION_IMPOSSIBLE
     *                 carries no dedicated notices field in the contract, so they are appended to the message
     */
    private GenerationOutcome generationImpossible(List<String> notices) {
        String message = notices.isEmpty()
                ? GenerationError.GENERATION_IMPOSSIBLE.defaultMessage()
                : GenerationError.GENERATION_IMPOSSIBLE.defaultMessage() + " " + String.join(" ", notices);
        return new GenerationOutcome.Failure(GenerationError.GENERATION_IMPOSSIBLE, message);
    }

    private GenerationOutcome serviceUnavailable(String message) {
        return new GenerationOutcome.Failure(GenerationError.SERVICE_UNAVAILABLE, message);
    }

    private synchronized boolean isRateLimited() {
        Instant now = Instant.now();
        if (Duration.between(windowStart, now).compareTo(RATE_LIMIT_WINDOW) >= 0) {
            windowStart = now;
            generationsInWindow.set(0);
        }
        return generationsInWindow.incrementAndGet() > properties.maxGenerationsPerPeriod();
    }
}
