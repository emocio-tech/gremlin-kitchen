package com.gremlinkitchen.backend.repository;

import static org.assertj.core.api.Assertions.assertThat;

import java.math.BigDecimal;

import com.jayway.jsonpath.JsonPath;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.resttestclient.TestRestTemplate;
import org.springframework.boot.resttestclient.autoconfigure.AutoConfigureTestRestTemplate;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.server.LocalServerPort;

import com.gremlinkitchen.backend.model.PantryIngredient;
import com.gremlinkitchen.backend.model.Unit;

@SpringBootTest(
        webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT,
        properties = "spring.datasource.url=jdbc:h2:mem:pantry-storage-test;DB_CLOSE_DELAY=-1")
@AutoConfigureTestRestTemplate
class PantryReadsFromStorageTest {

    private static final String PROBE_NAME = "Probe ingredient (storage test)";

    @Autowired
    private TestRestTemplate restTemplate;

    @Autowired
    private PantryIngredientRepository repository;

    @LocalServerPort
    private int port;

    @AfterEach
    void removeProbeRow() {
        repository.findAll().stream()
                .filter(ingredient -> PROBE_NAME.equals(ingredient.getName()))
                .forEach(repository::delete);
    }

    @Test
    void starterPantryIsPresentAtStartup() {
        assertThat(readPantryBody()).contains("\"name\":\"Pâtes\"");
        assertThat(repository.count()).isPositive();
    }

    @Test
    void rowAddedDirectlyInStorageIsReturnedAsIs() {
        PantryIngredient saved = repository.save(new PantryIngredient(PROBE_NAME, new BigDecimal("42.5"), Unit.ML));

        String body = readPantryBody();

        assertThat(body).contains("{\"id\":\"" + saved.getId() + "\",\"name\":\"" + PROBE_NAME
                + "\",\"quantity\":42.5,\"unit\":\"ml\"}");
        assertThat(JsonPath.<java.util.List<String>>read(body, "$.ingredients[*].name")).contains("Pâtes");
    }

    private String readPantryBody() {
        return restTemplate.getForObject("http://localhost:" + port + "/api/pantry", String.class);
    }
}
