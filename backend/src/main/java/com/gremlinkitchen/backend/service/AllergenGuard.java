package com.gremlinkitchen.backend.service;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

import com.gremlinkitchen.backend.dto.IngredientResponse;
import com.gremlinkitchen.backend.dto.PantryResponse;
import com.gremlinkitchen.backend.model.ForbiddenIngredient;
import com.gremlinkitchen.backend.model.RawRecipe;
import com.gremlinkitchen.backend.model.RecipeIngredient;

/**
 * Applique les allergènes déclarés au garde-manger et aux recettes candidates en s'appuyant sur
 * {@link AllergenMatcher}. Sans état entre les requêtes : les allergènes sont fournis à chaque appel.
 * Seuls les ingrédients sont contrôlés, jamais le texte des étapes.
 */
final class AllergenGuard {

    /**
     * Ingrédient du garde-manger écarté.
     *
     * @param ingredientName nom de l'ingrédient écarté
     * @param allergen       allergène déclaré qui a provoqué l'exclusion
     */
    record DiscardedIngredient(String ingredientName, String allergen) {
    }

    /**
     * Garde-manger après filtrage.
     *
     * @param pantry    ingrédients conservés, ordre d'origine
     * @param discarded ingrédients écartés avec leur allergène, ordre d'origine
     */
    record FilteredPantry(PantryResponse pantry, List<DiscardedIngredient> discarded) {

        FilteredPantry {
            discarded = List.copyOf(discarded);
        }
    }

    private final AllergenMatcher matcher;

    AllergenGuard(AllergenMatcher matcher) {
        this.matcher = matcher;
    }

    /** Écarte du garde-manger tout ingrédient correspondant à un allergène déclaré. */
    FilteredPantry filterPantry(PantryResponse pantry, List<String> declaredAllergens) {
        List<IngredientResponse> kept = new ArrayList<>();
        List<DiscardedIngredient> discarded = new ArrayList<>();
        for (IngredientResponse ingredient : pantry.ingredients()) {
            Optional<String> allergen = matcher.firstMatchingAllergen(ingredient.name(), declaredAllergens);
            if (allergen.isPresent()) {
                discarded.add(new DiscardedIngredient(ingredient.name(), allergen.get()));
            } else {
                kept.add(ingredient);
            }
        }
        return new FilteredPantry(new PantryResponse(kept), discarded);
    }

    /**
     * Compose les avis de génération (research.md R9) : un par allergène ayant écarté des ingrédients du
     * garde-manger, un seul pour tous les allergènes hors table, au plus 5 au total.
     *
     * @param filtered          résultat de {@link #filterPantry}
     * @param declaredAllergens allergènes déclarés, ordre de déclaration
     * @return avis en français, liste vide s'il n'y a rien à signaler
     */
    List<String> noticesFor(FilteredPantry filtered, List<String> declaredAllergens) {
        List<String> uncovered = declaredAllergens.stream()
                .filter(allergen -> !IngredientNameNormalizer.tokens(allergen).isEmpty())
                .filter(allergen -> !matcher.isCoveredByTable(allergen))
                .toList();
        return AllergenNotices.compose(filtered.discarded(), declaredAllergens, uncovered);
    }

    /** Indique si au moins un ingrédient de la recette correspond à un allergène déclaré. */
    boolean rejectsRecipe(RawRecipe recipe, List<String> declaredAllergens) {
        return firstRejectingAllergen(recipe, declaredAllergens).isPresent();
    }

    /**
     * Retourne l'allergène déclaré (tel que fourni) qui correspond à un ingrédient de la recette, ou vide si
     * aucun. Les ingrédients sont parcourus dans l'ordre de la recette, puis les allergènes dans l'ordre de
     * déclaration : le premier couple qui correspond l'emporte.
     */
    Optional<String> firstRejectingAllergen(RawRecipe recipe, List<String> declaredAllergens) {
        return recipe.ingredients().stream()
                .map(RecipeIngredient::name)
                .map(name -> matcher.firstMatchingAllergen(name, declaredAllergens))
                .flatMap(Optional::stream)
                .findFirst();
    }

    /** Liste, dans l'ordre de la recette, les ingrédients qui correspondent à un allergène déclaré. */
    List<ForbiddenIngredient> matchingIngredients(RawRecipe recipe, List<String> declaredAllergens) {
        List<ForbiddenIngredient> forbiddenIngredients = new ArrayList<>();
        for (RecipeIngredient ingredient : recipe.ingredients()) {
            matcher.firstMatchingAllergen(ingredient.name(), declaredAllergens)
                    .map(allergen -> new ForbiddenIngredient(ingredient.name(), allergen))
                    .ifPresent(forbiddenIngredients::add);
        }
        return List.copyOf(forbiddenIngredients);
    }
}
