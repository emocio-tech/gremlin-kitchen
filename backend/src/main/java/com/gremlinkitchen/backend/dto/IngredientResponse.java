package com.gremlinkitchen.backend.dto;

import java.math.BigDecimal;

import com.gremlinkitchen.backend.model.Unit;

/**
 * Ingredient as exposed by the API contract: server-generated {@code id} (string), {@code name},
 * {@code quantity} and {@code unit}.
 */
public record IngredientResponse(String id, String name, BigDecimal quantity, Unit unit) {
}
