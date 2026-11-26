package com.gremlinkitchen.backend.model;

import java.util.List;

import com.gremlinkitchen.backend.errors.GenerationError;

/**
 * Result of {@link com.gremlinkitchen.backend.service.GenerationService#generate(String)}: either 1 to 3 accepted recipes
 * (with the optional notices to show to the user), or one of the three contract errors (data-model.md
 * "Réponse de génération" / "Erreur de génération").
 */
public sealed interface GenerationOutcome {

    /**
     * Accepted recipes.
     *
     * @param recipes recipes to return, 1 to 3
     * @param notices human-readable notices in French (0 to 5, each at most 200 code points); empty when there is nothing to report
     */
    record Success(List<RawRecipe> recipes, List<String> notices) implements GenerationOutcome {
        public Success {
            recipes = List.copyOf(recipes);
            notices = List.copyOf(notices);
        }

        /** Success without any notice. */
        public Success(List<RawRecipe> recipes) {
            this(recipes, List.of());
        }
    }

    record Failure(GenerationError error, String message) implements GenerationOutcome {
    }
}
