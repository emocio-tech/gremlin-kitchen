package com.gremlinkitchen.backend.model;

import java.util.List;
import java.util.Objects;

/**
 * Contexte d'une génération de recettes, transmis au générateur. Extensible sans changer les
 * signatures à chaque nouvelle donnée.
 *
 * @param allergens allergènes déclarés (noms normalisés), liste immuable, éventuellement vide
 * @param craving   envie du moment (feature 008), jamais {@code null} ({@link Craving#none()} si absente)
 */
public record GenerationContext(List<String> allergens, Craving craving) {

    public GenerationContext {
        allergens = List.copyOf(allergens);
        Objects.requireNonNull(craving, "craving");
    }
}
