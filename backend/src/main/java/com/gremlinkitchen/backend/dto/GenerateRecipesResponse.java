package com.gremlinkitchen.backend.dto;

import java.util.List;

import com.gremlinkitchen.backend.generation.model.RawRecipe;

/**
 * Body of {@code POST /api/recipes/generate} on success: 1 to 3 recipes accepted by the generation
 * service (structurally valid and consistent with the pantry). Reuses {@link RawRecipe} as-is:
 * once accepted, its fields already match the contract's {@code Recipe}/{@code Ingredient} schema.
 */
public record GenerateRecipesResponse(List<RawRecipe> recipes) {

    public GenerateRecipesResponse {
        recipes = List.copyOf(recipes);
    }
}
