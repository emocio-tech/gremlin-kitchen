package com.gremlinkitchen.backend.generation.model;

import java.util.List;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;

/**
 * Candidate recipe as returned by a {@link com.gremlinkitchen.backend.generation.spi.RecipeGenerator},
 * before structural validation and pantry consistency checks. Fields are nullable: the model's
 * response is unreliable and may be incomplete (data-model.md, "Recette candidate"). Unknown fields
 * are ignored (contract/openapi.yaml: "Un client ignore les champs inconnus des réponses.").
 */
@JsonIgnoreProperties(ignoreUnknown = true)
public record RawRecipe(
        String title,
        Integer servings,
        Integer prepTimeMinutes,
        Integer cookTimeMinutes,
        List<RecipeIngredient> ingredients,
        List<String> steps) {
}
