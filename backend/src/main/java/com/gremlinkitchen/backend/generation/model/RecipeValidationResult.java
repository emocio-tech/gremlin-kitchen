package com.gremlinkitchen.backend.generation.model;

/**
 * Result of validating one {@link RawRecipe}, either structurally (RecipeResponseValidator) or
 * against the pantry (PantryConsistencyChecker). See data-model.md "Résultat de validation".
 */
public record RecipeValidationResult(RawRecipe recipe, Status status, RejectionReason rejectionReason) {

    public enum Status {
        ACCEPTED, REJECTED
    }

    public enum RejectionReason {
        INVALID_STRUCTURE, MISSING_INGREDIENT, INSUFFICIENT_QUANTITY, INCOMPATIBLE_UNIT
    }

    public static RecipeValidationResult accepted(RawRecipe recipe) {
        return new RecipeValidationResult(recipe, Status.ACCEPTED, null);
    }

    public static RecipeValidationResult rejected(RejectionReason reason) {
        return new RecipeValidationResult(null, Status.REJECTED, reason);
    }

    public boolean isAccepted() {
        return status == Status.ACCEPTED;
    }
}
