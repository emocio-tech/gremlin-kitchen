package com.gremlinkitchen.backend.service;

import java.time.Duration;
import java.time.Instant;
import java.util.LinkedHashSet;
import java.util.List;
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
import com.gremlinkitchen.backend.model.RawGenerationResult;
import com.gremlinkitchen.backend.model.RawRecipe;
import com.gremlinkitchen.backend.model.RecipeValidationResult;

/**
 * Orchestrates recipe generation: reads the pantry, calls the configured {@link RecipeGenerator},
 * validates structure, retries on a globally invalid response, checks pantry consistency, and maps
 * every failure to one of the contract's errors (spec.md FR-001 to FR-022). The optional craving of the
 * moment (feature 008) only orients the model: it never relaxes the pantry consistency check, which is
 * applied to every recipe, and it is never logged. The declared allergens (feature 009) filter the
 * pantry before the call and reject trapped recipes after it; an unreadable profile refuses the generation.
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

    private final PantryReader pantryReader;
    private final RecipeGenerator recipeGenerator;
    private final RecipeResponseValidator responseValidator;
    private final PantryConsistencyChecker consistencyChecker;
    private final ProviderKeyValidator keyValidator;
    private final GenerationProperties properties;
    private final ProfileService profileService;
    private final AllergenGuard allergenGuard;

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
            AllergenGuard allergenGuard) {
        this.pantryReader = pantryReader;
        this.recipeGenerator = recipeGenerator;
        this.responseValidator = responseValidator;
        this.consistencyChecker = consistencyChecker;
        this.keyValidator = keyValidator;
        this.properties = properties;
        this.profileService = profileService;
        this.allergenGuard = allergenGuard;
    }

    /**
     * @param rawCraving the craving of the moment as received (may be {@code null}, empty or blank,
     *                   meaning no craving); validated before anything else, never logged
     */
    public GenerationOutcome generate(String rawCraving) {
        if (Craving.isTooLong(rawCraving)) {
            return new GenerationOutcome.Failure(GenerationError.INVALID_REQUEST, CRAVING_TOO_LONG_MESSAGE);
        }
        PantryResponse pantry = pantryReader.read();
        if (pantry.ingredients().isEmpty()) {
            LOGGER.info("Generation requested with an empty pantry; returning GENERATION_IMPOSSIBLE without calling the generator");
            return generationImpossible();
        }
        if (isRateLimited()) {
            LOGGER.warn("Generation rate limit reached ({} per hour); returning SERVICE_UNAVAILABLE", properties.maxGenerationsPerPeriod());
            return serviceUnavailable(GenerationError.SERVICE_UNAVAILABLE.defaultMessage());
        }
        if (!keyValidator.isKeyAvailable()) {
            return serviceUnavailable(GenerationError.SERVICE_UNAVAILABLE.defaultMessage());
        }

        List<String> allergens;
        try {
            allergens = profileService.readProfile().allergenNames();
        } catch (RuntimeException exception) {
            // Fail closed on any profile read failure (ProfileUnreadableException or not): never generate
            // without a reliable allergen control. The try block holds only the profile read.
            LOGGER.warn("Profile unreadable; refusing to generate without allergen control", exception);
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
            return generationImpossible(notices);
        }
        return attemptGeneration(filteredPantry, new GenerationContext(allergens, craving), notices);
    }

    private GenerationOutcome attemptGeneration(PantryResponse pantry, GenerationContext initialContext, List<String> notices) {
        Set<ForbiddenIngredient> cumulativeForbiddenIngredients = new LinkedHashSet<>(initialContext.forbiddenIngredients());
        GenerationContext context = initialContext;

        for (int attempt = 1; attempt <= properties.maxAttempts(); attempt++) {
            GenerationContext currentContext = context;
            RawGenerationResult result = recipeGenerator.generate(pantry, currentContext);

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
                continue;
            }

            List<RawRecipe> structurallyValidRecipes = structuralResults.stream()
                    .filter(RecipeValidationResult::isAccepted)
                    .map(RecipeValidationResult::recipe)
                    .toList();

            if (currentContext.allergens().isEmpty()) {
                logAttemptsUsed(attempt);
                return acceptConsistentRecipes(
                        structurallyValidRecipes, pantry, currentContext, notices, success.unavailableCravingIngredients());
            }

            List<RawRecipe> safeRecipes = structurallyValidRecipes.stream()
                    .filter(recipe -> !allergenGuard.rejectsRecipe(recipe, currentContext.allergens()))
                    .toList();

            if (!safeRecipes.isEmpty()) {
                // FR-016 (009): at least one safe recipe in this attempt is enough, never retry for the others.
                logAttemptsUsed(attempt);
                return acceptConsistentRecipes(
                        safeRecipes, pantry, currentContext, notices, success.unavailableCravingIngredients());
            }

            for (RawRecipe rejectedRecipe : structurallyValidRecipes) {
                cumulativeForbiddenIngredients.addAll(allergenGuard.matchingIngredients(rejectedRecipe, currentContext.allergens()));
            }

            if (attempt == properties.maxAttempts()) {
                logAttemptsUsed(attempt);
                LOGGER.warn("Every structurally valid recipe still rejected for a declared allergen after {} attempts",
                        properties.maxAttempts());
                return generationImpossible(notices);
            }

            LOGGER.warn("Every structurally valid recipe rejected for a declared allergen (attempt {}/{}, {} forbidden ingredient(s) cumulated)",
                    attempt, properties.maxAttempts(), cumulativeForbiddenIngredients.size());
            context = new GenerationContext(currentContext.allergens(), currentContext.craving(), List.copyOf(cumulativeForbiddenIngredients));
        }

        logAttemptsUsed(properties.maxAttempts());
        LOGGER.warn("Model response still invalid after {} attempts", properties.maxAttempts());
        return new GenerationOutcome.Failure(
                GenerationError.MODEL_RESPONSE_INVALID, GenerationError.MODEL_RESPONSE_INVALID.defaultMessage());
    }

    /** Precondition: candidateRecipes are already allergen-safe (filtered by the caller). */
    private GenerationOutcome acceptConsistentRecipes(
            List<RawRecipe> candidateRecipes, PantryResponse pantry, GenerationContext context,
            List<String> notices, List<String> unavailableCravingIngredients) {
        List<RawRecipe> consistentRecipes = candidateRecipes.stream()
                .map(recipe -> consistencyChecker.check(recipe, pantry))
                .filter(RecipeValidationResult::isAccepted)
                .map(RecipeValidationResult::recipe)
                .limit(properties.recipesPerRequest())
                .toList();

        if (consistentRecipes.isEmpty()) {
            LOGGER.info("No recipe remained consistent with the pantry; returning GENERATION_IMPOSSIBLE");
            return generationImpossible(notices);
        }

        List<String> cravingNotices = context.craving().isPresent()
                ? missingCravingIngredientNotices(unavailableCravingIngredients, pantry)
                : List.of();
        return new GenerationOutcome.Success(consistentRecipes, mergeNotices(notices, cravingNotices));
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

    /** FR-015: logs how many attempts a request used, with no personal data (count only). */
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
