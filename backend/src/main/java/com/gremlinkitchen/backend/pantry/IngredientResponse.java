package com.gremlinkitchen.backend.pantry;

import java.math.BigDecimal;

/**
 * Ingredient as exposed by the API contract ({@code name}, {@code quantity}, {@code unit}); the
 * internal identifier is deliberately omitted.
 */
public record IngredientResponse(String name, BigDecimal quantity, Unit unit) {
}
