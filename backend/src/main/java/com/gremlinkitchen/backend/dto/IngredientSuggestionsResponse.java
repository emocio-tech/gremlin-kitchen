package com.gremlinkitchen.backend.dto;

import java.util.List;

/** Body of {@code GET /api/pantry/ingredients/suggestions} (at most 10 names). */
public record IngredientSuggestionsResponse(List<String> suggestions) {
}
