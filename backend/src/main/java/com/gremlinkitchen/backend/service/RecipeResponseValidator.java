package com.gremlinkitchen.backend.service;

import java.math.BigDecimal;
import java.util.List;
import java.util.Locale;
import java.util.Set;

import org.springframework.stereotype.Component;

import com.gremlinkitchen.backend.model.RawRecipe;
import com.gremlinkitchen.backend.model.RecipeIngredient;
import com.gremlinkitchen.backend.model.RecipeValidationResult;
import com.gremlinkitchen.backend.model.RecipeValidationResult.RejectionReason;

/**
 * Validates the structure of a {@link RawRecipe} returned by a
 * {@link RecipeGenerator}, independently of pantry
 * consistency (see {@code PantryConsistencyChecker}). Rules come from data-model.md "Recette
 * candidate" and the frozen contract 002 (contract/openapi.yaml, schema Unit).
 */
@Component
public class RecipeResponseValidator {

    private static final int MIN_TITLE_LENGTH = 1;
    private static final int MAX_TITLE_LENGTH = 120;
    private static final int MIN_SERVINGS = 1;
    private static final int MAX_SERVINGS = 20;
    private static final Set<String> ALLOWED_UNITS = Set.of("g", "kg", "ml", "l", "tsp", "tbsp", "unit");

    public RecipeValidationResult validateStructure(RawRecipe recipe) {
        if (recipe != null && isStructurallyValid(recipe)) {
            return RecipeValidationResult.accepted(normalizeUnits(recipe));
        }
        return RecipeValidationResult.rejected(recipe, RejectionReason.INVALID_STRUCTURE, "");
    }

    public boolean isResponseGloballyInvalid(List<RecipeValidationResult> validationResults) {
        return validationResults.stream().noneMatch(RecipeValidationResult::isAccepted);
    }

    private RawRecipe normalizeUnits(RawRecipe recipe) {
        List<RecipeIngredient> normalizedIngredients = recipe.ingredients().stream()
                .map(ingredient -> new RecipeIngredient(
                        ingredient.name(), ingredient.quantity(), ingredient.unit().toLowerCase(Locale.ROOT)))
                .toList();
        return new RawRecipe(
                recipe.title(),
                recipe.servings(),
                recipe.prepTimeMinutes(),
                recipe.cookTimeMinutes(),
                normalizedIngredients,
                recipe.steps());
    }

    private boolean isStructurallyValid(RawRecipe recipe) {
        return hasValidTitle(recipe.title())
                && hasValidServings(recipe.servings())
                && hasValidDuration(recipe.prepTimeMinutes())
                && hasValidDuration(recipe.cookTimeMinutes())
                && hasValidIngredients(recipe.ingredients())
                && hasValidSteps(recipe.steps());
    }

    private boolean hasValidTitle(String title) {
        return title != null
                && title.length() >= MIN_TITLE_LENGTH
                && title.length() <= MAX_TITLE_LENGTH;
    }

    private boolean hasValidServings(Integer servings) {
        return servings != null && servings >= MIN_SERVINGS && servings <= MAX_SERVINGS;
    }

    private boolean hasValidDuration(Integer durationInMinutes) {
        return durationInMinutes != null && durationInMinutes >= 0;
    }

    private boolean hasValidIngredients(List<RecipeIngredient> ingredients) {
        return ingredients != null
                && !ingredients.isEmpty()
                && ingredients.stream().allMatch(this::isValidIngredient);
    }

    private boolean isValidIngredient(RecipeIngredient ingredient) {
        return ingredient != null
                && ingredient.name() != null
                && !ingredient.name().isBlank()
                && hasPositiveQuantity(ingredient.quantity())
                && isAllowedUnit(ingredient.unit());
    }

    private boolean hasPositiveQuantity(BigDecimal quantity) {
        return quantity != null && quantity.signum() > 0;
    }

    private boolean isAllowedUnit(String unit) {
        return unit != null && ALLOWED_UNITS.contains(unit.toLowerCase(Locale.ROOT));
    }

    private boolean hasValidSteps(List<String> steps) {
        return steps != null
                && !steps.isEmpty()
                && steps.stream().allMatch(step -> step != null && !step.isBlank());
    }
}
