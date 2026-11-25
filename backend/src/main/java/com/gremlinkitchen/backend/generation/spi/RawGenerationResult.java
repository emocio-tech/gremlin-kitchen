package com.gremlinkitchen.backend.generation.spi;

import java.util.List;

import com.gremlinkitchen.backend.generation.model.RawRecipe;

/**
 * Outcome of one {@link RecipeGenerator#generate} call: either a raw (not yet validated) list of
 * candidate recipes, or an explicit technical failure. See contracts/recipe-generator-interface.md.
 */
public sealed interface RawGenerationResult {

    record Success(List<RawRecipe> recipes) implements RawGenerationResult {
        public Success {
            recipes = List.copyOf(recipes);
        }
    }

    /** {@code technicalDetail} is reserved for logs: never returned to the caller, never a secret. */
    record Failure(ProviderErrorCause cause, String technicalDetail) implements RawGenerationResult {
    }
}
