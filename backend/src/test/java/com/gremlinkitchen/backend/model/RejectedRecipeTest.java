package com.gremlinkitchen.backend.model;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.math.BigDecimal;
import java.util.List;

import org.junit.jupiter.api.Test;

import com.gremlinkitchen.backend.model.RecipeValidationResult.RejectionReason;

class RejectedRecipeTest {

    private static final RawRecipe RECIPE = new RawRecipe(
            "Pancakes", 4, 10, 15,
            List.of(new RecipeIngredient("flour", BigDecimal.ONE, "g")),
            List.of("Mix"));

    @Test
    void carriesRecipeReasonAndOffendingValue() {
        RejectedRecipe rejected = new RejectedRecipe(RECIPE, RejectionReason.ALLERGEN, "lactose");

        assertThat(rejected.recipe()).isSameAs(RECIPE);
        assertThat(rejected.reason()).isEqualTo(RejectionReason.ALLERGEN);
        assertThat(rejected.offendingValue()).isEqualTo("lactose");
    }

    @Test
    void rejectsANullRecipe() {
        assertThatThrownBy(() -> new RejectedRecipe(null, RejectionReason.ALLERGEN, "lactose"))
                .isInstanceOf(NullPointerException.class);
    }

    @Test
    void rejectsANullReason() {
        assertThatThrownBy(() -> new RejectedRecipe(RECIPE, null, "lactose"))
                .isInstanceOf(NullPointerException.class);
    }

    @Test
    void turnsANullOffendingValueIntoAnEmptyOne() {
        RejectedRecipe rejected = new RejectedRecipe(RECIPE, RejectionReason.INVALID_STRUCTURE, null);

        assertThat(rejected.offendingValue()).isEmpty();
    }
}
