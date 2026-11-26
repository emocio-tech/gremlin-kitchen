package com.gremlinkitchen.backend.model;

import java.util.List;

import com.gremlinkitchen.backend.errors.GenerationError;

/**
 * Result of {@link com.gremlinkitchen.backend.service.GenerationService#generate(String)}: either 1 to 3 accepted recipes, or one of the
 * contract errors (data-model.md "Réponse de génération" / "Erreur de génération").
 */
public sealed interface GenerationOutcome {

    record Success(List<RawRecipe> recipes) implements GenerationOutcome {
        public Success {
            recipes = List.copyOf(recipes);
        }
    }

    record Failure(GenerationError error, String message) implements GenerationOutcome {
    }
}
