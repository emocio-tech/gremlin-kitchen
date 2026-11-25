package com.gremlinkitchen.backend.generation;

import java.time.Duration;
import java.time.Instant;
import java.util.List;
import java.util.concurrent.atomic.AtomicInteger;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;

import com.gremlinkitchen.backend.dto.PantryResponse;
import com.gremlinkitchen.backend.generation.model.RawRecipe;
import com.gremlinkitchen.backend.generation.model.RecipeValidationResult;
import com.gremlinkitchen.backend.generation.spi.PantryReader;
import com.gremlinkitchen.backend.generation.spi.ProviderErrorCause;
import com.gremlinkitchen.backend.generation.spi.RawGenerationResult;
import com.gremlinkitchen.backend.generation.spi.RecipeGenerator;

/**
 * Orchestrates recipe generation: reads the pantry, calls the configured {@link RecipeGenerator},
 * validates structure, retries on a globally invalid response, checks pantry consistency, and maps
 * every failure to one of the three frozen contract errors (spec.md FR-001 to FR-022).
 */
@Service
public class GenerationService {

    private static final Logger LOGGER = LoggerFactory.getLogger(GenerationService.class);
    private static final Duration RATE_LIMIT_WINDOW = Duration.ofHours(1);

    private final PantryReader pantryReader;
    private final RecipeGenerator recipeGenerator;
    private final RecipeResponseValidator responseValidator;
    private final PantryConsistencyChecker consistencyChecker;
    private final ProviderKeyValidator keyValidator;
    private final GenerationProperties properties;

    private final AtomicInteger generationsInWindow = new AtomicInteger();
    private volatile Instant windowStart = Instant.now();

    public GenerationService(
            PantryReader pantryReader,
            RecipeGenerator recipeGenerator,
            RecipeResponseValidator responseValidator,
            PantryConsistencyChecker consistencyChecker,
            ProviderKeyValidator keyValidator,
            GenerationProperties properties) {
        this.pantryReader = pantryReader;
        this.recipeGenerator = recipeGenerator;
        this.responseValidator = responseValidator;
        this.consistencyChecker = consistencyChecker;
        this.keyValidator = keyValidator;
        this.properties = properties;
    }

    public GenerationOutcome generate() {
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

        return attemptGeneration(pantry);
    }

    private GenerationOutcome attemptGeneration(PantryResponse pantry) {
        for (int attempt = 1; attempt <= properties.maxAttempts(); attempt++) {
            RawGenerationResult result = recipeGenerator.generate(pantry);

            if (result instanceof RawGenerationResult.Failure failure) {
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

            return acceptConsistentRecipes(structuralResults, pantry);
        }

        LOGGER.warn("Model response still invalid after {} attempts", properties.maxAttempts());
        return new GenerationOutcome.Failure(
                GenerationError.MODEL_RESPONSE_INVALID, GenerationError.MODEL_RESPONSE_INVALID.defaultMessage());
    }

    private GenerationOutcome acceptConsistentRecipes(List<RecipeValidationResult> structuralResults, PantryResponse pantry) {
        List<RawRecipe> consistentRecipes = structuralResults.stream()
                .filter(RecipeValidationResult::isAccepted)
                .map(RecipeValidationResult::recipe)
                .map(recipe -> consistencyChecker.check(recipe, pantry))
                .filter(RecipeValidationResult::isAccepted)
                .map(RecipeValidationResult::recipe)
                .limit(properties.recipesPerRequest())
                .toList();

        if (consistentRecipes.isEmpty()) {
            LOGGER.info("No recipe remained consistent with the pantry; returning GENERATION_IMPOSSIBLE");
            return generationImpossible();
        }
        return new GenerationOutcome.Success(consistentRecipes);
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
        return new GenerationOutcome.Failure(GenerationError.GENERATION_IMPOSSIBLE, GenerationError.GENERATION_IMPOSSIBLE.defaultMessage());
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
