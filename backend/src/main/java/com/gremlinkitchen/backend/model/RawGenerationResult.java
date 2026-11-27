package com.gremlinkitchen.backend.model;

import java.util.List;
import java.util.Objects;

import com.gremlinkitchen.backend.errors.ProviderErrorCause;

/**
 * Outcome of one {@link com.gremlinkitchen.backend.service.RecipeGenerator#generate} call: either a raw (not yet validated) list of
 * candidate recipes (a null list or null elements are dropped, so an unusable response becomes an empty list that the
 * service treats as invalid and retries), or an explicit technical failure. See contracts/recipe-generator-interface.md.
 */
public sealed interface RawGenerationResult {

    record Success(List<RawRecipe> recipes, List<String> unavailableCravingIngredients) implements RawGenerationResult {
        public Success {
            recipes = recipes == null ? List.of() : recipes.stream().filter(Objects::nonNull).toList();
            unavailableCravingIngredients = unavailableCravingIngredients == null
                    ? List.of()
                    : unavailableCravingIngredients.stream().filter(Objects::nonNull).toList();
        }

        public Success(List<RawRecipe> recipes) {
            this(recipes, List.of());
        }
    }

    /** {@code technicalDetail} is reserved for logs: never returned to the caller, never a secret. */
    record Failure(ProviderErrorCause cause, String technicalDetail) implements RawGenerationResult {
    }
}
