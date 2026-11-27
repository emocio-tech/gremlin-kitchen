package com.gremlinkitchen.mcpserver.dto;

import java.math.BigDecimal;

/** Body of {@code POST /api/pantry/ingredients} and {@code PUT /api/pantry/ingredients/{id}}. */
public record IngredientRequest(String name, BigDecimal quantity, UnitValue unit) {
}
