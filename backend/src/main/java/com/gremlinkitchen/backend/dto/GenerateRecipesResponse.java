package com.gremlinkitchen.backend.dto;

import java.util.List;

import com.fasterxml.jackson.annotation.JsonInclude;
import com.gremlinkitchen.backend.model.RawRecipe;

/**
 * Body of {@code POST /api/recipes/generate} on success: 1 to 3 recipes accepted by the generation
 * service (structurally valid and consistent with the pantry). Reuses {@link RawRecipe} as-is:
 * once accepted, its fields already match the contract's {@code Recipe}/{@code Ingredient} schema.
 * {@code notices} is omitted from the JSON when empty, so the body stays identical to contract 1.0.0.
 */
public record GenerateRecipesResponse(
        List<RawRecipe> recipes,
        @JsonInclude(JsonInclude.Include.NON_EMPTY) List<String> notices) {

    public GenerateRecipesResponse {
        recipes = List.copyOf(recipes);
        notices = List.copyOf(notices);
    }
}
