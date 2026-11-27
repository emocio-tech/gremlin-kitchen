package com.gremlinkitchen.backend.model;

/**
 * Ingrédient interdit détecté dans une recette rejetée pour allergène, transmis au modèle lors d'une
 * relance (retour correctif, FR-001, FR-002).
 *
 * @param ingredientName nom de l'ingrédient tel que renvoyé par le modèle dans la recette rejetée
 * @param allergen       allergène déclaré qui a provoqué le rejet
 */
public record ForbiddenIngredient(String ingredientName, String allergen) {
}
