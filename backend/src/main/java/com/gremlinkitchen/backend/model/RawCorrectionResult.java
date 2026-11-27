package com.gremlinkitchen.backend.model;

import java.util.List;
import java.util.Objects;

import com.gremlinkitchen.backend.errors.ProviderErrorCause;

/**
 * Outcome of one {@link com.gremlinkitchen.backend.service.RecipeCorrector#correct} call: either raw (not yet
 * revalidated) corrected recipes (a null list or null elements are dropped), or an explicit technical failure.
 * See contracts/recipe-corrector-interface.md.
 */
public sealed interface RawCorrectionResult {

    record Success(List<RawRecipe> recipes) implements RawCorrectionResult {
        public Success {
            recipes = recipes == null ? List.of() : recipes.stream().filter(Objects::nonNull).toList();
        }
    }

    /** {@code technicalDetail} is reserved for logs: never returned to the caller, never a secret. */
    record Failure(ProviderErrorCause cause, String technicalDetail) implements RawCorrectionResult {
    }
}
