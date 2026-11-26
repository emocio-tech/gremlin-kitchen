package com.gremlinkitchen.backend.controller;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.List;
import java.util.Map;

import com.jayway.jsonpath.JsonPath;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.resttestclient.TestRestTemplate;
import org.springframework.boot.resttestclient.autoconfigure.AutoConfigureTestRestTemplate;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.http.ResponseEntity;

@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
@AutoConfigureTestRestTemplate
class PantryControllerTest {

    private static final List<String> CONTRACT_UNITS = List.of("g", "kg", "ml", "l", "tsp", "tbsp", "unit");

    @Autowired
    private TestRestTemplate restTemplate;

    @LocalServerPort
    private int port;

    @Test
    void returnsIngredientsWrappedInIngredientsProperty() {
        ResponseEntity<String> response = readPantry();

        assertThat(response.getStatusCode().value()).isEqualTo(200);
        List<Map<String, Object>> ingredients = JsonPath.read(response.getBody(), "$.ingredients");
        assertThat(ingredients).isNotEmpty();
        assertThat(JsonPath.<Map<String, Object>>read(response.getBody(), "$")).containsOnlyKeys("ingredients");
    }

    @Test
    void eachIngredientExposesOnlyIdNameQuantityAndUnit() {
        List<Map<String, Object>> ingredients = JsonPath.read(readPantry().getBody(), "$.ingredients");

        assertThat(ingredients).allSatisfy(ingredient -> {
            assertThat(ingredient).containsOnlyKeys("id", "name", "quantity", "unit");
            assertThat(ingredient.get("id")).isInstanceOf(String.class);
            assertThat(ingredient.get("name")).isInstanceOf(String.class);
            assertThat(((Number) ingredient.get("quantity")).doubleValue()).isPositive();
        });
    }

    @Test
    void unitsAreLowercaseContractValues() {
        List<String> units = JsonPath.read(readPantry().getBody(), "$.ingredients[*].unit");

        assertThat(units).isNotEmpty().allSatisfy(unit -> assertThat(CONTRACT_UNITS).contains(unit));
    }

    @Test
    void quantitiesAreSerializedAsCleanNumbers() {
        assertThat(readPantry().getBody())
                .contains("\"name\":\"Farine de blé\",\"quantity\":1,\"unit\":\"kg\"}")
                .contains("\"name\":\"Pommes de terre\",\"quantity\":1.5,\"unit\":\"kg\"}")
                .contains("\"name\":\"Pâtes\",\"quantity\":500,\"unit\":\"g\"}");
    }

    @Test
    void twoSuccessiveReadsAreIdentical() {
        assertThat(readPantry().getBody()).isEqualTo(readPantry().getBody());
    }

    private ResponseEntity<String> readPantry() {
        return restTemplate.getForEntity("http://localhost:" + port + "/api/pantry", String.class);
    }
}
