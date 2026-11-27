package com.gremlinkitchen.backend.model;

import java.util.Objects;

import com.gremlinkitchen.backend.model.RecipeValidationResult.RejectionReason;

/**
 * A recipe rejected by a back-end check, kept with its reason so that the corrector can repair it
 * (data-model.md "RejectedRecipe").
 *
 * @param recipe         the recipe as received from the generator, never {@code null}
 * @param reason         why it was rejected, never {@code null}
 * @param offendingValue the faulty ingredient (pantry) or allergen (allergen); empty for a structural
 *                       rejection, where no faulty field is known
 */
public record RejectedRecipe(RawRecipe recipe, RejectionReason reason, String offendingValue) {

    public RejectedRecipe {
        Objects.requireNonNull(recipe, "recipe");
        Objects.requireNonNull(reason, "reason");
        offendingValue = offendingValue == null ? "" : offendingValue;
    }
}
