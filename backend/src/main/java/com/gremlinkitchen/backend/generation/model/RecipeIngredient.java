package com.gremlinkitchen.backend.generation.model;

import java.math.BigDecimal;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;

/**
 * Ingredient of a raw (not yet validated) candidate recipe. {@code unit} is kept as a free-form
 * String, not the closed {@link com.gremlinkitchen.backend.model.Unit} enum: the model's response is
 * unreliable and an unknown unit must be rejected as an invalid recipe, not crash deserialization.
 * Unknown fields are ignored (contract/openapi.yaml: "Un client ignore les champs inconnus").
 */
@JsonIgnoreProperties(ignoreUnknown = true)
public record RecipeIngredient(String name, BigDecimal quantity, String unit) {
}
