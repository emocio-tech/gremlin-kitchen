package com.gremlinkitchen.backend.model;

import java.util.Locale;

import com.fasterxml.jackson.annotation.JsonValue;

/**
 * Measurement units of the API contract, serialized in lowercase.
 */
public enum Unit {
    G, KG, ML, L, TSP, TBSP, UNIT;

    @JsonValue
    String contractValue() {
        return name().toLowerCase(Locale.ROOT);
    }
}
