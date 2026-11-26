package com.gremlinkitchen.backend.model;

import java.util.List;

/**
 * Contexte d'une génération de recettes, transmis au générateur. Extensible (envie libre, profil
 * du jalon 72h) sans changer les signatures à chaque nouvelle donnée.
 *
 * @param allergens allergènes déclarés (noms normalisés), liste immuable, éventuellement vide
 */
public record GenerationContext(List<String> allergens) {

    public GenerationContext {
        allergens = List.copyOf(allergens);
    }
}
