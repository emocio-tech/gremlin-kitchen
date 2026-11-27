package com.gremlinkitchen.backend.service;

import static org.assertj.core.api.Assertions.assertThat;

import java.math.BigDecimal;
import java.util.List;

import org.junit.jupiter.api.Test;

import com.gremlinkitchen.backend.dto.IngredientResponse;
import com.gremlinkitchen.backend.dto.PantryResponse;
import com.gremlinkitchen.backend.model.RawRecipe;
import com.gremlinkitchen.backend.model.RecipeIngredient;
import com.gremlinkitchen.backend.model.RecipeValidationResult;
import com.gremlinkitchen.backend.model.Unit;

class PantryConsistencyCheckerTest {

    private final GenerationProperties properties = new GenerationProperties(null, null, null, null, null, null, null);
    private final PantryConsistencyChecker checker = new PantryConsistencyChecker(properties);

    @Test
    void rejectsRecipeWithIngredientMissingFromPantry() {
        RawRecipe recipe = recipeWith(new RecipeIngredient("farine", new BigDecimal("200"), "g"));
        PantryResponse pantry = pantryWith(new IngredientResponse("id", "sucre", new BigDecimal("500"), Unit.G));

        RecipeValidationResult result = checker.check(recipe, pantry);

        assertThat(result.status()).isEqualTo(RecipeValidationResult.Status.REJECTED);
        assertThat(result.rejectionReason()).isEqualTo(RecipeValidationResult.RejectionReason.MISSING_INGREDIENT);
        assertThat(result.recipe()).isSameAs(recipe);
        assertThat(result.offendingValue()).isEqualTo("farine");
    }

    @Test
    void rejectsRecipeWhenPantryQuantityIsInsufficient() {
        RawRecipe recipe = recipeWith(new RecipeIngredient("farine", new BigDecimal("500"), "g"));
        PantryResponse pantry = pantryWith(new IngredientResponse("id", "farine", new BigDecimal("200"), Unit.G));

        RecipeValidationResult result = checker.check(recipe, pantry);

        assertThat(result.status()).isEqualTo(RecipeValidationResult.Status.REJECTED);
        assertThat(result.rejectionReason()).isEqualTo(RecipeValidationResult.RejectionReason.INSUFFICIENT_QUANTITY);
        assertThat(result.recipe()).isSameAs(recipe);
        assertThat(result.offendingValue()).isEqualTo("farine");
    }

    @Test
    void rejectsRecipeWhenUnitHasNoKnownConversion() {
        RawRecipe recipe = recipeWith(new RecipeIngredient("huile d'olive", new BigDecimal("2"), "tbsp"));
        PantryResponse pantry = pantryWith(new IngredientResponse("id", "huile d'olive", new BigDecimal("500"), Unit.ML));

        RecipeValidationResult result = checker.check(recipe, pantry);

        assertThat(result.status()).isEqualTo(RecipeValidationResult.Status.REJECTED);
        assertThat(result.rejectionReason()).isEqualTo(RecipeValidationResult.RejectionReason.INCOMPATIBLE_UNIT);
        assertThat(result.recipe()).isSameAs(recipe);
        assertThat(result.offendingValue()).isEqualTo("huile d'olive");
    }

    @Test
    void reportsTheFirstFaultyIngredientAsOffendingValue() {
        RawRecipe recipe = recipeWith(
                new RecipeIngredient("farine", new BigDecimal("100"), "g"),
                new RecipeIngredient("sucre", new BigDecimal("100"), "g"),
                new RecipeIngredient("beurre", new BigDecimal("100"), "g"));
        PantryResponse pantry = pantryWith(new IngredientResponse("id", "farine", new BigDecimal("200"), Unit.G));

        RecipeValidationResult result = checker.check(recipe, pantry);

        assertThat(result.offendingValue()).isEqualTo("sucre");
    }

    @Test
    void acceptsRecipeWhenQuantityIsSufficientAfterUnitConversion() {
        RawRecipe recipe = recipeWith(new RecipeIngredient("farine", new BigDecimal("500"), "g"));
        PantryResponse pantry = pantryWith(new IngredientResponse("id", "farine", new BigDecimal("1"), Unit.KG));

        RecipeValidationResult result = checker.check(recipe, pantry);

        assertThat(result.status()).isEqualTo(RecipeValidationResult.Status.ACCEPTED);
        assertThat(result.recipe()).isEqualTo(recipe);
    }

    @Test
    void matchesIngredientNamesIgnoringAccentsAndPlural() {
        RawRecipe recipe = recipeWith(new RecipeIngredient("œufs", new BigDecimal("2"), "unit"));
        PantryResponse pantry = pantryWith(new IngredientResponse("id", "Œuf", new BigDecimal("6"), Unit.UNIT));

        RecipeValidationResult result = checker.check(recipe, pantry);

        assertThat(result.status()).isEqualTo(RecipeValidationResult.Status.ACCEPTED);
    }

    @Test
    void matchesPantryEntryWrittenWithoutTheLigatureAgainstARecipeIngredientUsingIt() {
        RawRecipe recipe = recipeWith(new RecipeIngredient("œufs", new BigDecimal("2"), "unit"));
        PantryResponse pantry = pantryWith(new IngredientResponse("id", "Oeuf", new BigDecimal("6"), Unit.UNIT));

        RecipeValidationResult result = checker.check(recipe, pantry);

        assertThat(result.status()).isEqualTo(RecipeValidationResult.Status.ACCEPTED);
    }

    @Test
    void matchesPantryEntryWrittenWithTheLigatureAgainstARecipeIngredientWithoutIt() {
        RawRecipe recipe = recipeWith(new RecipeIngredient("oeuf", new BigDecimal("2"), "unit"));
        PantryResponse pantry = pantryWith(new IngredientResponse("id", "Œufs", new BigDecimal("6"), Unit.UNIT));

        RecipeValidationResult result = checker.check(recipe, pantry);

        assertThat(result.status()).isEqualTo(RecipeValidationResult.Status.ACCEPTED);
    }

    @Test
    void acceptsToleratedBaseIngredientEvenWhenAbsentFromPantry() {
        RawRecipe recipe = recipeWith(
                new RecipeIngredient("farine", new BigDecimal("100"), "g"),
                new RecipeIngredient("sel", new BigDecimal("1"), "g"));
        PantryResponse pantry = pantryWith(new IngredientResponse("id", "farine", new BigDecimal("200"), Unit.G));

        RecipeValidationResult result = checker.check(recipe, pantry);

        assertThat(result.status()).isEqualTo(RecipeValidationResult.Status.ACCEPTED);
    }

    @Test
    void isAvailableReturnsTrueWhenNameIsPresentExactly() {
        PantryResponse pantry = pantryWith(new IngredientResponse("id", "farine", new BigDecimal("200"), Unit.G));

        assertThat(checker.isAvailable("farine", pantry)).isTrue();
    }

    @Test
    void isAvailableReturnsTrueForCaseAccentOrPluralVariants() {
        PantryResponse pantry = pantryWith(new IngredientResponse("id", "Œuf", new BigDecimal("6"), Unit.UNIT));

        assertThat(checker.isAvailable("œufs", pantry)).isTrue();
    }

    @Test
    void isAvailableReturnsTrueWhenPantryEntryLacksTheLigatureTheQueriedNameUses() {
        PantryResponse pantry = pantryWith(new IngredientResponse("id", "Oeuf", new BigDecimal("6"), Unit.UNIT));

        assertThat(checker.isAvailable("œufs", pantry)).isTrue();
    }

    @Test
    void isAvailableReturnsFalseWhenNameIsAbsentFromPantry() {
        PantryResponse pantry = pantryWith(new IngredientResponse("id", "sucre", new BigDecimal("500"), Unit.G));

        assertThat(checker.isAvailable("farine", pantry)).isFalse();
    }

    private RawRecipe recipeWith(RecipeIngredient... ingredients) {
        return new RawRecipe("Recette", 4, 10, 20, List.of(ingredients), List.of("Étape 1"));
    }

    private PantryResponse pantryWith(IngredientResponse... ingredients) {
        return new PantryResponse(List.of(ingredients));
    }
}
