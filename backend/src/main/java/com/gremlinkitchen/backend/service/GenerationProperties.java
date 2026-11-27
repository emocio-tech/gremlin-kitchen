package com.gremlinkitchen.backend.service;

import java.util.List;

import org.springframework.boot.context.properties.ConfigurationProperties;

/**
 * Non-secret generation configuration (data-model.md "Configuration du fournisseur"). The access
 * key itself is never a property of this class: it lives in {@code spring.ai.openai.api-key}
 * (local, non-versioned).
 */
@ConfigurationProperties(prefix = "generation")
public record GenerationProperties(
        Integer maxAttempts,
        Integer timeoutSeconds,
        Integer maxGenerationsPerPeriod,
        Integer recipesPerRequest,
        Integer candidateRecipesRequested,
        List<String> toleratedBaseIngredients,
        String correctorModel) {

    private static final int DEFAULT_MAX_ATTEMPTS = 3;
    private static final int DEFAULT_TIMEOUT_SECONDS = 60;
    private static final int DEFAULT_MAX_GENERATIONS_PER_PERIOD = 10;
    private static final int DEFAULT_RECIPES_PER_REQUEST = 3;
    private static final int CONTRACT_MAX_RECIPES = 3;
    private static final int DEFAULT_CANDIDATE_RECIPES_REQUESTED = 6;
    private static final List<String> DEFAULT_TOLERATED_BASE_INGREDIENTS = List.of("eau", "sel", "poivre", "huile");
    private static final String DEFAULT_CORRECTOR_MODEL = "claude-haiku-4-5-20251001";

    public GenerationProperties {
        maxAttempts = requireAtLeastOne("generation.max-attempts", maxAttempts, DEFAULT_MAX_ATTEMPTS);
        timeoutSeconds = requireAtLeastOne("generation.timeout-seconds", timeoutSeconds, DEFAULT_TIMEOUT_SECONDS);
        maxGenerationsPerPeriod = requireAtLeastOne(
                "generation.max-generations-per-period", maxGenerationsPerPeriod, DEFAULT_MAX_GENERATIONS_PER_PERIOD);
        int requested = requireAtLeastOne("generation.recipes-per-request", recipesPerRequest, DEFAULT_RECIPES_PER_REQUEST);
        recipesPerRequest = Math.min(requested, CONTRACT_MAX_RECIPES);
        candidateRecipesRequested = requireAtLeastOne(
                "generation.candidate-recipes-requested", candidateRecipesRequested, DEFAULT_CANDIDATE_RECIPES_REQUESTED);
        toleratedBaseIngredients = toleratedBaseIngredients == null
                ? DEFAULT_TOLERATED_BASE_INGREDIENTS
                : List.copyOf(toleratedBaseIngredients);
        correctorModel = correctorModel == null || correctorModel.isBlank() ? DEFAULT_CORRECTOR_MODEL : correctorModel;
    }

    private static int requireAtLeastOne(String propertyKey, Integer value, int defaultValue) {
        if (value == null) {
            return defaultValue;
        }
        if (value < 1) {
            throw new IllegalArgumentException(propertyKey + " must be >= 1 but was " + value);
        }
        return value;
    }
}
