package com.gremlinkitchen.backend.model;

import static org.assertj.core.api.Assertions.assertThat;

import java.math.BigDecimal;
import java.util.List;

import org.junit.jupiter.api.Test;

import com.gremlinkitchen.backend.model.RecipeValidationResult.RejectionReason;
import com.gremlinkitchen.backend.model.RecipeValidationResult.Status;

class RecipeValidationResultTest {

    private static final RawRecipe RECIPE = new RawRecipe(
            "Pancakes", 4, 10, 15,
            List.of(new RecipeIngredient("flour", BigDecimal.ONE, "g")),
            List.of("Mix"));

    @Test
    void rejectedResultKeepsTheRecipeTheReasonAndTheOffendingValue() {
        RecipeValidationResult result = RecipeValidationResult.rejected(RECIPE, RejectionReason.MISSING_INGREDIENT, "flour");

        assertThat(result.status()).isEqualTo(Status.REJECTED);
        assertThat(result.isAccepted()).isFalse();
        assertThat(result.recipe()).isSameAs(RECIPE);
        assertThat(result.rejectionReason()).isEqualTo(RejectionReason.MISSING_INGREDIENT);
        assertThat(result.offendingValue()).isEqualTo("flour");
    }

    @Test
    void allergenIsARejectionReason() {
        assertThat(RejectionReason.valueOf("ALLERGEN")).isEqualTo(RejectionReason.ALLERGEN);
    }

    @Test
    void acceptedResultHasNoRejectionReasonNorOffendingValue() {
        RecipeValidationResult result = RecipeValidationResult.accepted(RECIPE);

        assertThat(result.isAccepted()).isTrue();
        assertThat(result.rejectionReason()).isNull();
        assertThat(result.offendingValue()).isEmpty();
    }
}
