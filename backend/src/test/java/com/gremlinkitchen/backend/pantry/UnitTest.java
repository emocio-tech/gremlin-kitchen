package com.gremlinkitchen.backend.pantry;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

import tools.jackson.databind.exc.InvalidFormatException;
import tools.jackson.databind.json.JsonMapper;

class UnitTest {

    private final JsonMapper jsonMapper = JsonMapper.builder().build();

    @ParameterizedTest
    @CsvSource({
            "G, g",
            "KG, kg",
            "ML, ml",
            "L, l",
            "TSP, tsp",
            "TBSP, tbsp",
            "UNIT, unit"
    })
    void serializesToLowercaseContractValue(Unit unit, String contractValue) {
        String json = jsonMapper.writeValueAsString(unit);

        assertThat(json).isEqualTo("\"" + contractValue + "\"");
    }

    @ParameterizedTest
    @CsvSource({
            "g, G",
            "kg, KG",
            "ml, ML",
            "l, L",
            "tsp, TSP",
            "tbsp, TBSP",
            "unit, UNIT"
    })
    void deserializesFromLowercaseContractValue(String contractValue, Unit expected) {
        Unit unit = jsonMapper.readValue("\"" + contractValue + "\"", Unit.class);

        assertThat(unit).isEqualTo(expected);
    }

    @Test
    void rejectsUnknownValue() {
        assertThatThrownBy(() -> jsonMapper.readValue("\"cup\"", Unit.class))
                .isInstanceOf(InvalidFormatException.class);
    }
}
