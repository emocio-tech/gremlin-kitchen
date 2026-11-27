package com.gremlinkitchen.backend.model;

import static org.assertj.core.api.Assertions.assertThat;

import java.math.BigDecimal;
import java.util.Arrays;
import java.util.List;

import org.junit.jupiter.api.Test;

import com.gremlinkitchen.backend.errors.ProviderErrorCause;

class RawCorrectionResultTest {

    private static final RawRecipe RECIPE = new RawRecipe(
            "Pancakes", 4, 10, 15,
            List.of(new RecipeIngredient("flour", BigDecimal.ONE, "g")),
            List.of("Mix"));

    @Test
    void successKeepsTheRecipes() {
        RawCorrectionResult.Success success = new RawCorrectionResult.Success(List.of(RECIPE));

        assertThat(success.recipes()).containsExactly(RECIPE);
    }

    @Test
    void successDropsNullElementsAndTurnsANullListIntoAnEmptyOne() {
        assertThat(new RawCorrectionResult.Success(Arrays.asList(RECIPE, null)).recipes()).containsExactly(RECIPE);
        assertThat(new RawCorrectionResult.Success(null).recipes()).isEmpty();
    }

    @Test
    void failureCarriesTheCauseAndTheTechnicalDetail() {
        RawCorrectionResult.Failure failure = new RawCorrectionResult.Failure(ProviderErrorCause.TIMEOUT, "timed out");

        assertThat(failure.cause()).isEqualTo(ProviderErrorCause.TIMEOUT);
        assertThat(failure.technicalDetail()).isEqualTo("timed out");
    }
}
