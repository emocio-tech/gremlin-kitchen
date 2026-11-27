package com.gremlinkitchen.mcpserver.dto;

import java.util.Arrays;
import java.util.Locale;
import java.util.stream.Collectors;

import com.fasterxml.jackson.annotation.JsonCreator;
import com.fasterxml.jackson.annotation.JsonValue;

/** Measurement units of the API contract ({@code contract/openapi.yaml}), serialized in lowercase. */
public enum UnitValue {
    G, KG, ML, L, TSP, TBSP, UNIT;

    @JsonValue
    public String contractValue() {
        return name().toLowerCase(Locale.ROOT);
    }

    @JsonCreator
    public static UnitValue fromContractValue(String value) {
        return valueOf(value.toUpperCase(Locale.ROOT));
    }

    /** Valid units as shown to the agent, e.g. {@code g, kg, ml, l, tsp, tbsp, unit}. */
    public static String validValues() {
        return Arrays.stream(values()).map(UnitValue::contractValue).collect(Collectors.joining(", "));
    }
}
