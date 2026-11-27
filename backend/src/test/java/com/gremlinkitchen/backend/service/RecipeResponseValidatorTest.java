package com.gremlinkitchen.backend.service;

import static org.assertj.core.api.Assertions.assertThat;

import java.math.BigDecimal;
import java.util.List;

import org.junit.jupiter.api.Test;

import com.gremlinkitchen.backend.model.RawRecipe;
import com.gremlinkitchen.backend.model.RecipeIngredient;
import com.gremlinkitchen.backend.model.RecipeValidationResult;
import com.gremlinkitchen.backend.model.RecipeValidationResult.RejectionReason;
import com.gremlinkitchen.backend.model.RecipeValidationResult.Status;

class RecipeResponseValidatorTest {

    private final RecipeResponseValidator validator = new RecipeResponseValidator();

    private static RecipeIngredient validIngredient() {
        return new RecipeIngredient("flour", BigDecimal.ONE, "g");
    }

    private static RawRecipe validRecipe() {
        return new RawRecipe(
                "Pancakes",
                4,
                10,
                15,
                List.of(validIngredient()),
                List.of("Mix ingredients", "Cook on a pan"));
    }

    @Test
    void acceptsAStructurallyValidRecipe() {
        RawRecipe recipe = validRecipe();

        RecipeValidationResult result = validator.validateStructure(recipe);

        assertThat(result.status()).isEqualTo(Status.ACCEPTED);
        assertThat(result.recipe()).isEqualTo(recipe);
        assertThat(result.rejectionReason()).isNull();
    }

    @Test
    void acceptsAUnitInAnyCase() {
        RawRecipe recipe = new RawRecipe(
                "Pancakes", 4, 10, 15,
                List.of(new RecipeIngredient("flour", BigDecimal.ONE, "G")),
                List.of("Mix ingredients"));

        RecipeValidationResult result = validator.validateStructure(recipe);

        assertThat(result.status()).isEqualTo(Status.ACCEPTED);
    }

    @Test
    void rejectsAMissingTitle() {
        RawRecipe recipe = new RawRecipe(
                null, 4, 10, 15, List.of(validIngredient()), List.of("Step"));

        RecipeValidationResult result = validator.validateStructure(recipe);

        assertThat(result.status()).isEqualTo(Status.REJECTED);
        assertThat(result.rejectionReason()).isEqualTo(RejectionReason.INVALID_STRUCTURE);
        assertThat(result.recipe()).isEqualTo(recipe);
        assertThat(result.offendingValue()).isEmpty();
    }

    @Test
    void keepsTheRejectedRecipeWithAnEmptyOffendingValueForAStructuralRejection() {
        RawRecipe recipe = new RawRecipe(
                "Pancakes", 0, 10, 15, List.of(validIngredient()), List.of("Step"));

        RecipeValidationResult result = validator.validateStructure(recipe);

        assertThat(result.status()).isEqualTo(Status.REJECTED);
        assertThat(result.recipe()).isSameAs(recipe);
        assertThat(result.offendingValue()).isEmpty();
    }

    @Test
    void rejectsANullRecipeWithoutKeepingAnything() {
        RecipeValidationResult result = validator.validateStructure(null);

        assertThat(result.status()).isEqualTo(Status.REJECTED);
        assertThat(result.rejectionReason()).isEqualTo(RejectionReason.INVALID_STRUCTURE);
        assertThat(result.recipe()).isNull();
    }

    @Test
    void rejectsAnEmptyTitle() {
        RawRecipe recipe = new RawRecipe(
                "", 4, 10, 15, List.of(validIngredient()), List.of("Step"));

        RecipeValidationResult result = validator.validateStructure(recipe);

        assertThat(result.status()).isEqualTo(Status.REJECTED);
        assertThat(result.rejectionReason()).isEqualTo(RejectionReason.INVALID_STRUCTURE);
    }

    @Test
    void rejectsATitleLongerThan120Characters() {
        RawRecipe recipe = new RawRecipe(
                "a".repeat(121), 4, 10, 15, List.of(validIngredient()), List.of("Step"));

        RecipeValidationResult result = validator.validateStructure(recipe);

        assertThat(result.status()).isEqualTo(Status.REJECTED);
        assertThat(result.rejectionReason()).isEqualTo(RejectionReason.INVALID_STRUCTURE);
    }

    @Test
    void rejectsServingsOutOfRange() {
        RawRecipe recipe = new RawRecipe(
                "Pancakes", 21, 10, 15, List.of(validIngredient()), List.of("Step"));

        RecipeValidationResult result = validator.validateStructure(recipe);

        assertThat(result.status()).isEqualTo(Status.REJECTED);
        assertThat(result.rejectionReason()).isEqualTo(RejectionReason.INVALID_STRUCTURE);
    }

    @Test
    void rejectsAMissingServings() {
        RawRecipe recipe = new RawRecipe(
                "Pancakes", null, 10, 15, List.of(validIngredient()), List.of("Step"));

        RecipeValidationResult result = validator.validateStructure(recipe);

        assertThat(result.status()).isEqualTo(Status.REJECTED);
        assertThat(result.rejectionReason()).isEqualTo(RejectionReason.INVALID_STRUCTURE);
    }

    @Test
    void rejectsANegativePrepTime() {
        RawRecipe recipe = new RawRecipe(
                "Pancakes", 4, -1, 15, List.of(validIngredient()), List.of("Step"));

        RecipeValidationResult result = validator.validateStructure(recipe);

        assertThat(result.status()).isEqualTo(Status.REJECTED);
        assertThat(result.rejectionReason()).isEqualTo(RejectionReason.INVALID_STRUCTURE);
    }

    @Test
    void rejectsANegativeCookTime() {
        RawRecipe recipe = new RawRecipe(
                "Pancakes", 4, 10, -1, List.of(validIngredient()), List.of("Step"));

        RecipeValidationResult result = validator.validateStructure(recipe);

        assertThat(result.status()).isEqualTo(Status.REJECTED);
        assertThat(result.rejectionReason()).isEqualTo(RejectionReason.INVALID_STRUCTURE);
    }

    @Test
    void rejectsAnEmptyIngredientList() {
        RawRecipe recipe = new RawRecipe(
                "Pancakes", 4, 10, 15, List.of(), List.of("Step"));

        RecipeValidationResult result = validator.validateStructure(recipe);

        assertThat(result.status()).isEqualTo(Status.REJECTED);
        assertThat(result.rejectionReason()).isEqualTo(RejectionReason.INVALID_STRUCTURE);
    }

    @Test
    void rejectsAnEmptyStepList() {
        RawRecipe recipe = new RawRecipe(
                "Pancakes", 4, 10, 15, List.of(validIngredient()), List.of());

        RecipeValidationResult result = validator.validateStructure(recipe);

        assertThat(result.status()).isEqualTo(Status.REJECTED);
        assertThat(result.rejectionReason()).isEqualTo(RejectionReason.INVALID_STRUCTURE);
    }

    @Test
    void rejectsABlankStep() {
        RawRecipe recipe = new RawRecipe(
                "Pancakes", 4, 10, 15, List.of(validIngredient()), List.of("Mix", "  "));

        RecipeValidationResult result = validator.validateStructure(recipe);

        assertThat(result.status()).isEqualTo(Status.REJECTED);
        assertThat(result.rejectionReason()).isEqualTo(RejectionReason.INVALID_STRUCTURE);
    }

    @Test
    void rejectsAnIngredientQuantityOfZeroOrLess() {
        RawRecipe recipe = new RawRecipe(
                "Pancakes", 4, 10, 15,
                List.of(new RecipeIngredient("flour", BigDecimal.ZERO, "g")),
                List.of("Step"));

        RecipeValidationResult result = validator.validateStructure(recipe);

        assertThat(result.status()).isEqualTo(Status.REJECTED);
        assertThat(result.rejectionReason()).isEqualTo(RejectionReason.INVALID_STRUCTURE);
    }

    @Test
    void rejectsAnUnknownUnit() {
        RawRecipe recipe = new RawRecipe(
                "Pancakes", 4, 10, 15,
                List.of(new RecipeIngredient("flour", BigDecimal.ONE, "cup")),
                List.of("Step"));

        RecipeValidationResult result = validator.validateStructure(recipe);

        assertThat(result.status()).isEqualTo(Status.REJECTED);
        assertThat(result.rejectionReason()).isEqualTo(RejectionReason.INVALID_STRUCTURE);
    }

    @Test
    void isNotGloballyInvalidWhenAtLeastOneRecipeIsAccepted() {
        List<RecipeValidationResult> results = List.of(
                RecipeValidationResult.accepted(validRecipe()),
                RecipeValidationResult.accepted(validRecipe()),
                RecipeValidationResult.rejected(null, RejectionReason.INVALID_STRUCTURE, ""));

        boolean globallyInvalid = validator.isResponseGloballyInvalid(results);

        assertThat(globallyInvalid).isFalse();
    }

    @Test
    void isGloballyInvalidWhenNoRecipeIsAccepted() {
        List<RecipeValidationResult> results = List.of(
                RecipeValidationResult.rejected(null, RejectionReason.INVALID_STRUCTURE, ""),
                RecipeValidationResult.rejected(null, RejectionReason.INVALID_STRUCTURE, ""));

        boolean globallyInvalid = validator.isResponseGloballyInvalid(results);

        assertThat(globallyInvalid).isTrue();
    }

    @Test
    void isGloballyInvalidWhenResultListIsEmpty() {
        boolean globallyInvalid = validator.isResponseGloballyInvalid(List.of());

        assertThat(globallyInvalid).isTrue();
    }
}
