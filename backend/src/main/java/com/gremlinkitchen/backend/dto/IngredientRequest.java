package com.gremlinkitchen.backend.dto;

import java.math.BigDecimal;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;

import com.gremlinkitchen.backend.model.Unit;

/**
 * Body shared by {@code POST /api/pantry/ingredients} and {@code PUT /api/pantry/ingredients/{id}};
 * unknown JSON fields are ignored.
 */
@JsonIgnoreProperties(ignoreUnknown = true)
public record IngredientRequest(String name, BigDecimal quantity, Unit unit) {
}
