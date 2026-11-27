package com.gremlinkitchen.backend.model;

/**
 * Result of validating one {@link RawRecipe}, either structurally (RecipeResponseValidator) or
 * against the pantry (PantryConsistencyChecker). See data-model.md "Résultat de validation".
 * A rejected result keeps the rejected recipe and the faulty value (ingredient for a pantry
 * rejection, allergen for an allergen rejection, empty for a structural one) so that the recipe can
 * be handed to the corrector (feature 016). The recipe is {@code null} only when the model returned
 * no recipe at all.
 */
public record RecipeValidationResult(
        RawRecipe recipe, Status status, RejectionReason rejectionReason, String offendingValue) {

    public enum Status {
        ACCEPTED, REJECTED
    }

    public enum RejectionReason {
        INVALID_STRUCTURE, MISSING_INGREDIENT, INSUFFICIENT_QUANTITY, INCOMPATIBLE_UNIT, ALLERGEN
    }

    public static RecipeValidationResult accepted(RawRecipe recipe) {
        return new RecipeValidationResult(recipe, Status.ACCEPTED, null, "");
    }

    public static RecipeValidationResult rejected(RawRecipe recipe, RejectionReason reason, String offendingValue) {
        return new RecipeValidationResult(recipe, Status.REJECTED, reason, offendingValue);
    }

    public boolean isAccepted() {
        return status == Status.ACCEPTED;
    }
}
