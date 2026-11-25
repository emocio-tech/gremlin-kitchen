package com.gremlinkitchen.backend.generation;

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
        List<String> toleratedBaseIngredients) {

    private static final int DEFAULT_MAX_ATTEMPTS = 3;
    private static final int DEFAULT_TIMEOUT_SECONDS = 60;
    private static final int DEFAULT_MAX_GENERATIONS_PER_PERIOD = 10;
    private static final int DEFAULT_RECIPES_PER_REQUEST = 3;
    private static final int CONTRACT_MAX_RECIPES = 3;
    private static final int DEFAULT_CANDIDATE_RECIPES_REQUESTED = 6;
    private static final List<String> DEFAULT_TOLERATED_BASE_INGREDIENTS = List.of("eau", "sel", "poivre", "huile");

    public GenerationProperties {
        maxAttempts = maxAttempts == null ? DEFAULT_MAX_ATTEMPTS : maxAttempts;
        timeoutSeconds = timeoutSeconds == null ? DEFAULT_TIMEOUT_SECONDS : timeoutSeconds;
        maxGenerationsPerPeriod = maxGenerationsPerPeriod == null
                ? DEFAULT_MAX_GENERATIONS_PER_PERIOD
                : maxGenerationsPerPeriod;
        int requested = recipesPerRequest == null ? DEFAULT_RECIPES_PER_REQUEST : recipesPerRequest;
        recipesPerRequest = Math.min(requested, CONTRACT_MAX_RECIPES);
        candidateRecipesRequested = candidateRecipesRequested == null
                ? DEFAULT_CANDIDATE_RECIPES_REQUESTED
                : candidateRecipesRequested;
        toleratedBaseIngredients = toleratedBaseIngredients == null
                ? DEFAULT_TOLERATED_BASE_INGREDIENTS
                : List.copyOf(toleratedBaseIngredients);
    }
}
