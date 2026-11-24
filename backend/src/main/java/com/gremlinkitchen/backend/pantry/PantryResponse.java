package com.gremlinkitchen.backend.pantry;

import java.util.List;

/**
 * Body of {@code GET /api/pantry}; the list is empty when the pantry holds no ingredient.
 */
public record PantryResponse(List<IngredientResponse> ingredients) {

    public PantryResponse {
        ingredients = List.copyOf(ingredients);
    }
}
