package com.gremlinkitchen.backend.generation;

import static org.assertj.core.api.Assertions.assertThat;

import java.math.BigDecimal;
import java.util.List;

import org.junit.jupiter.api.Test;

import com.gremlinkitchen.backend.dto.IngredientResponse;
import com.gremlinkitchen.backend.dto.PantryResponse;
import com.gremlinkitchen.backend.generation.model.RawRecipe;
import com.gremlinkitchen.backend.generation.model.RecipeIngredient;
import com.gremlinkitchen.backend.generation.model.RecipeValidationResult;
import com.gremlinkitchen.backend.model.Unit;

class PantryConsistencyCheckerTest {

    private final GenerationProperties properties = new GenerationProperties(null, null, null, null, null, null);
    private final PantryConsistencyChecker checker = new PantryConsistencyChecker(properties);

    @Test
    void rejectsRecipeWithIngredientMissingFromPantry() {
        RawRecipe recipe = recipeWith(new RecipeIngredient("farine", new BigDecimal("200"), "g"));
        PantryResponse pantry = pantryWith(new IngredientResponse("sucre", new BigDecimal("500"), Unit.G));

        RecipeValidationResult result = checker.check(recipe, pantry);

        assertThat(result.status()).isEqualTo(RecipeValidationResult.Status.REJECTED);
        assertThat(result.rejectionReason()).isEqualTo(RecipeValidationResult.RejectionReason.MISSING_INGREDIENT);
    }

    @Test
    void rejectsRecipeWhenPantryQuantityIsInsufficient() {
        RawRecipe recipe = recipeWith(new RecipeIngredient("farine", new BigDecimal("500"), "g"));
        PantryResponse pantry = pantryWith(new IngredientResponse("farine", new BigDecimal("200"), Unit.G));

        RecipeValidationResult result = checker.check(recipe, pantry);

        assertThat(result.status()).isEqualTo(RecipeValidationResult.Status.REJECTED);
        assertThat(result.rejectionReason()).isEqualTo(RecipeValidationResult.RejectionReason.INSUFFICIENT_QUANTITY);
    }

    @Test
    void rejectsRecipeWhenUnitHasNoKnownConversion() {
        RawRecipe recipe = recipeWith(new RecipeIngredient("huile d'olive", new BigDecimal("2"), "tbsp"));
        PantryResponse pantry = pantryWith(new IngredientResponse("huile d'olive", new BigDecimal("500"), Unit.ML));

        RecipeValidationResult result = checker.check(recipe, pantry);

        assertThat(result.status()).isEqualTo(RecipeValidationResult.Status.REJECTED);
        assertThat(result.rejectionReason()).isEqualTo(RecipeValidationResult.RejectionReason.INCOMPATIBLE_UNIT);
    }

    @Test
    void acceptsRecipeWhenQuantityIsSufficientAfterUnitConversion() {
        RawRecipe recipe = recipeWith(new RecipeIngredient("farine", new BigDecimal("500"), "g"));
        PantryResponse pantry = pantryWith(new IngredientResponse("farine", new BigDecimal("1"), Unit.KG));

        RecipeValidationResult result = checker.check(recipe, pantry);

        assertThat(result.status()).isEqualTo(RecipeValidationResult.Status.ACCEPTED);
        assertThat(result.recipe()).isEqualTo(recipe);
    }

    @Test
    void matchesIngredientNamesIgnoringAccentsAndPlural() {
        RawRecipe recipe = recipeWith(new RecipeIngredient("œufs", new BigDecimal("2"), "unit"));
        PantryResponse pantry = pantryWith(new IngredientResponse("Œuf", new BigDecimal("6"), Unit.UNIT));

        RecipeValidationResult result = checker.check(recipe, pantry);

        assertThat(result.status()).isEqualTo(RecipeValidationResult.Status.ACCEPTED);
    }

    @Test
    void acceptsToleratedBaseIngredientEvenWhenAbsentFromPantry() {
        RawRecipe recipe = recipeWith(
                new RecipeIngredient("farine", new BigDecimal("100"), "g"),
                new RecipeIngredient("sel", new BigDecimal("1"), "g"));
        PantryResponse pantry = pantryWith(new IngredientResponse("farine", new BigDecimal("200"), Unit.G));

        RecipeValidationResult result = checker.check(recipe, pantry);

        assertThat(result.status()).isEqualTo(RecipeValidationResult.Status.ACCEPTED);
    }

    private RawRecipe recipeWith(RecipeIngredient... ingredients) {
        return new RawRecipe("Recette", 4, 10, 20, List.of(ingredients), List.of("Étape 1"));
    }

    private PantryResponse pantryWith(IngredientResponse... ingredients) {
        return new PantryResponse(List.of(ingredients));
    }
}
