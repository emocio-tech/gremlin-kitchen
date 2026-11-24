package com.gremlinkitchen.backend.dto;

import java.math.BigDecimal;

import com.gremlinkitchen.backend.model.Unit;

/**
 * Ingredient as exposed by the API contract ({@code name}, {@code quantity}, {@code unit}); the
 * internal identifier is deliberately omitted.
 */
public record IngredientResponse(String name, BigDecimal quantity, Unit unit) {
}
