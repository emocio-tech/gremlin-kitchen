package com.gremlinkitchen.backend.model;

import java.util.List;
import java.util.Objects;

/**
 * Contexte d'une génération de recettes, transmis au générateur. Extensible sans changer les
 * signatures à chaque nouvelle donnée.
 *
 * @param allergens            allergènes déclarés (noms normalisés), liste immuable, éventuellement vide
 * @param craving              envie du moment (feature 008), jamais {@code null} ({@link Craving#none()} si absente)
 * @param forbiddenIngredients ingrédients interdits à reprendre lors d'une relance (feature 014), liste immuable,
 *                             éventuellement vide
 */
public record GenerationContext(List<String> allergens, Craving craving, List<ForbiddenIngredient> forbiddenIngredients) {

    public GenerationContext {
        allergens = List.copyOf(allergens);
        Objects.requireNonNull(craving, "craving");
        forbiddenIngredients = List.copyOf(forbiddenIngredients);
    }

    /** Contexte sans ingrédient interdit, pour les appelants qui ne connaissent pas cette notion. */
    public GenerationContext(List<String> allergens, Craving craving) {
        this(allergens, craving, List.of());
    }

    /**
     * Copie de ce contexte (mêmes {@code allergens}/{@code craving}) avec la liste d'ingrédients
     * interdits remplacée, pour construire le contexte de la tentative suivante d'une relance (feature 014).
     */
    public GenerationContext withForbiddenIngredients(List<ForbiddenIngredient> forbiddenIngredients) {
        return new GenerationContext(allergens, craving, forbiddenIngredients);
    }
}
