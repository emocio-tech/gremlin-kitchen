package com.gremlinkitchen.backend.dto;

import com.fasterxml.jackson.annotation.JsonCreator;
import com.fasterxml.jackson.annotation.JsonProperty;

/**
 * Body of {@code POST /api/recipes/generate} ({@code GenerateRecipesRequest} schema of the contract).
 * Every field is optional; {@code craving} is the free-text craving of the moment, absent, empty or
 * blank meaning "no craving". Unknown properties are ignored. A non-textual {@code craving} (number,
 * object...) is refused instead of being silently coerced to text, so that it ends in a 400.
 */
public record GenerateRecipesRequest(String craving) {

    @JsonCreator
    static GenerateRecipesRequest fromJson(@JsonProperty("craving") Object craving) {
        if (craving != null && !(craving instanceof String)) {
            throw new IllegalArgumentException("craving must be a string");
        }
        return new GenerateRecipesRequest((String) craving);
    }
}
