package com.gremlinkitchen.mcpserver.dto;

import java.math.BigDecimal;

/** Ingredient as exposed by the back end ({@code Ingredient} schema); validation is left to the back end. */
public record PantryIngredient(String id, String name, BigDecimal quantity, UnitValue unit) {
}
