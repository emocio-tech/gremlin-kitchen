package com.gremlinkitchen.mcpserver.dto;

import java.util.List;

/** Body of {@code GET/PUT /api/profile}; normalization and limits are applied by the back end. */
public record Profile(List<String> allergens) {

    public Profile {
        allergens = List.copyOf(allergens);
    }
}
