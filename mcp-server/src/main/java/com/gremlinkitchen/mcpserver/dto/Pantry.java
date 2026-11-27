package com.gremlinkitchen.mcpserver.dto;

import java.util.List;

/** Body of {@code GET /api/pantry}. */
public record Pantry(List<PantryIngredient> ingredients) {

    public Pantry {
        ingredients = List.copyOf(ingredients);
    }
}
