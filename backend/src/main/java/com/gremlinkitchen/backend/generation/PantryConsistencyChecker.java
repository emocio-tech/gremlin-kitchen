package com.gremlinkitchen.backend.generation;

import java.math.BigDecimal;
import java.text.Normalizer;
import java.util.Locale;
import java.util.Optional;
import java.util.regex.Pattern;

import org.springframework.stereotype.Component;

import com.gremlinkitchen.backend.dto.IngredientResponse;
import com.gremlinkitchen.backend.dto.PantryResponse;
import com.gremlinkitchen.backend.generation.model.RawRecipe;
import com.gremlinkitchen.backend.generation.model.RecipeIngredient;
import com.gremlinkitchen.backend.generation.model.RecipeValidationResult;
import com.gremlinkitchen.backend.generation.model.RecipeValidationResult.RejectionReason;
import com.gremlinkitchen.backend.model.Unit;

/**
 * Checks whether a structurally valid {@link RawRecipe} can actually be cooked with the pantry's
 * content: every ingredient must either be a tolerated base ingredient (data-model.md
 * "Ingrédients de base tolérés") or be present in the pantry in a sufficient, unit-compatible
 * quantity (data-model.md "Résultat de validation").
 */
@Component
public class PantryConsistencyChecker {

    private static final Pattern DIACRITICS = Pattern.compile("\\p{M}");
    private static final BigDecimal MASS_OR_VOLUME_SCALE = BigDecimal.valueOf(1000);

    private final GenerationProperties properties;

    public PantryConsistencyChecker(GenerationProperties properties) {
        this.properties = properties;
    }

    public RecipeValidationResult check(RawRecipe recipe, PantryResponse pantry) {
        for (RecipeIngredient ingredient : recipe.ingredients()) {
            Optional<RejectionReason> rejection = checkIngredient(ingredient, pantry);
            if (rejection.isPresent()) {
                return RecipeValidationResult.rejected(rejection.get());
            }
        }
        return RecipeValidationResult.accepted(recipe);
    }

    private Optional<RejectionReason> checkIngredient(RecipeIngredient ingredient, PantryResponse pantry) {
        if (isToleratedBaseIngredient(ingredient.name())) {
            return Optional.empty();
        }

        Optional<IngredientResponse> pantryIngredient = findInPantry(ingredient.name(), pantry);
        if (pantryIngredient.isEmpty()) {
            return Optional.of(RejectionReason.MISSING_INGREDIENT);
        }

        return checkQuantity(ingredient, pantryIngredient.get());
    }

    private Optional<RejectionReason> checkQuantity(RecipeIngredient ingredient, IngredientResponse pantryIngredient) {
        Optional<BigDecimal> requiredQuantityInPantryUnit = convertToPantryUnit(ingredient, pantryIngredient.unit());
        if (requiredQuantityInPantryUnit.isEmpty()) {
            return Optional.of(RejectionReason.INCOMPATIBLE_UNIT);
        }

        if (requiredQuantityInPantryUnit.get().compareTo(pantryIngredient.quantity()) > 0) {
            return Optional.of(RejectionReason.INSUFFICIENT_QUANTITY);
        }

        return Optional.empty();
    }

    private Optional<BigDecimal> convertToPantryUnit(RecipeIngredient ingredient, Unit pantryUnit) {
        Unit recipeUnit = parseUnit(ingredient.unit());
        if (recipeUnit == null) {
            return Optional.empty();
        }
        if (recipeUnit == pantryUnit) {
            return Optional.of(ingredient.quantity());
        }
        if (isConversionPair(recipeUnit, Unit.G, pantryUnit, Unit.KG)) {
            return Optional.of(ingredient.quantity().divide(MASS_OR_VOLUME_SCALE));
        }
        if (isConversionPair(recipeUnit, Unit.KG, pantryUnit, Unit.G)) {
            return Optional.of(ingredient.quantity().multiply(MASS_OR_VOLUME_SCALE));
        }
        if (isConversionPair(recipeUnit, Unit.ML, pantryUnit, Unit.L)) {
            return Optional.of(ingredient.quantity().divide(MASS_OR_VOLUME_SCALE));
        }
        if (isConversionPair(recipeUnit, Unit.L, pantryUnit, Unit.ML)) {
            return Optional.of(ingredient.quantity().multiply(MASS_OR_VOLUME_SCALE));
        }
        return Optional.empty();
    }

    private boolean isConversionPair(Unit actualFrom, Unit expectedFrom, Unit actualTo, Unit expectedTo) {
        return actualFrom == expectedFrom && actualTo == expectedTo;
    }

    private Unit parseUnit(String rawUnit) {
        if (rawUnit == null) {
            return null;
        }
        try {
            return Unit.valueOf(rawUnit.toUpperCase(Locale.ROOT));
        } catch (IllegalArgumentException invalidUnit) {
            return null;
        }
    }

    private Optional<IngredientResponse> findInPantry(String ingredientName, PantryResponse pantry) {
        String normalizedName = normalize(ingredientName);
        return pantry.ingredients().stream()
                .filter(pantryIngredient -> normalize(pantryIngredient.name()).equals(normalizedName))
                .findFirst();
    }

    private boolean isToleratedBaseIngredient(String ingredientName) {
        String normalizedName = normalize(ingredientName);
        return properties.toleratedBaseIngredients().stream()
                .map(this::normalize)
                .anyMatch(normalizedName::equals);
    }

    private String normalize(String name) {
        String withoutDiacritics = DIACRITICS.matcher(Normalizer.normalize(name, Normalizer.Form.NFD))
                .replaceAll("");
        String lowerCase = withoutDiacritics.toLowerCase(Locale.ROOT);
        return lowerCase.endsWith("s") ? lowerCase.substring(0, lowerCase.length() - 1) : lowerCase;
    }
}
