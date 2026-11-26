package com.gremlinkitchen.backend.controller;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.io.IOException;
import java.nio.file.Files;

import com.jayway.jsonpath.JsonPath;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.context.WebApplicationContext;

import com.gremlinkitchen.backend.contract.ContractSchemas;

/** Pantry write endpoints; each test rolls back, on an in-memory database isolated from ./data. */
@SpringBootTest(properties = "spring.datasource.url=jdbc:h2:mem:pantry-write-controller-test;DB_CLOSE_DELAY=-1")
@Transactional
class PantryIngredientWriteControllerTest {

    private static final String COLLECTION = "/api/pantry/ingredients";
    private static final String INVALID_REQUEST = "INVALID_REQUEST";

    @Autowired
    private WebApplicationContext context;

    private MockMvc mockMvc;

    @BeforeEach
    void setUp() {
        mockMvc = MockMvcBuilders.webAppContextSetup(context).build();
    }

    // --- POST ---

    @Test
    void postReturns200WithIdAndContractBody() throws Exception {
        mockMvc.perform(postJson(example("valid/ingredient-create-request-valid.json")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").isString())
                .andExpect(jsonPath("$.name").value("farine"))
                .andExpect(jsonPath("$.quantity").value(500))
                .andExpect(jsonPath("$.unit").value("g"));
    }

    @Test
    void postedIngredientAppearsInPantry() throws Exception {
        String id = createFlour();

        mockMvc.perform(get("/api/pantry"))
                .andExpect(jsonPath("$.ingredients[?(@.id == '" + id + "')].name").value("farine"));
    }

    @Test
    void postIgnoresUnknownFields() throws Exception {
        mockMvc.perform(postJson("{\"name\":\"poivre\",\"quantity\":1,\"unit\":\"g\",\"colour\":\"black\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.name").value("poivre"));
    }

    @Test
    void postRejectsContractInvalidExamplesWith400() throws Exception {
        for (String file : new String[] {"invalid/ingredient-create-empty-name.json",
                "invalid/ingredient-create-non-positive-quantity.json",
                "invalid/ingredient-create-unknown-unit.json"}) {
            mockMvc.perform(postJson(example(file)))
                    .andExpect(status().isBadRequest())
                    .andExpect(jsonPath("$.code").value(INVALID_REQUEST))
                    .andExpect(jsonPath("$.message").isNotEmpty());
        }
    }

    @Test
    void postRejectsMalformedMissingAndWronglyTypedBodiesWith400() throws Exception {
        for (String body : new String[] {"{not json", "", "{\"name\":\"x\",\"quantity\":\"lots\",\"unit\":\"g\"}",
                "{\"name\":\"x\",\"unit\":\"g\"}", "{\"name\":\"x\",\"quantity\":1}",
                "{\"name\":\"" + "a".repeat(101) + "\",\"quantity\":1,\"unit\":\"g\"}"}) {
            mockMvc.perform(postJson(body))
                    .andExpect(status().isBadRequest())
                    .andExpect(jsonPath("$.code").value(INVALID_REQUEST));
        }
    }

    @Test
    void postOfDuplicateNameReturns409() throws Exception {
        createFlour();

        mockMvc.perform(postJson("{\"name\":\" FARINE \",\"quantity\":1,\"unit\":\"kg\"}"))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.code").value("INGREDIENT_ALREADY_EXISTS"))
                .andExpect(jsonPath("$.message").isNotEmpty());
    }

    // --- PUT ---

    @Test
    void putReturns200WithUpdatedIngredient() throws Exception {
        String id = createFlour();

        mockMvc.perform(put(COLLECTION + "/" + id).contentType(MediaType.APPLICATION_JSON)
                        .content(example("valid/ingredient-update-request-valid.json")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(id))
                .andExpect(jsonPath("$.name").value("farine"))
                .andExpect(jsonPath("$.quantity").value(750));
    }

    @Test
    void putRejectsInvalidBodyWith400() throws Exception {
        String id = createFlour();

        mockMvc.perform(putJson(id, example("invalid/ingredient-create-empty-name.json")))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value(INVALID_REQUEST));
        mockMvc.perform(putJson(id, "{not json"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value(INVALID_REQUEST));
    }

    @Test
    void putOfUnknownOrNonNumericIdReturns404() throws Exception {
        for (String id : new String[] {"999999999", "abc"}) {
            mockMvc.perform(putJson(id, example("valid/ingredient-update-request-valid.json")))
                    .andExpect(status().isNotFound())
                    .andExpect(jsonPath("$.code").value("INGREDIENT_NOT_FOUND"))
                    .andExpect(jsonPath("$.message").isNotEmpty());
        }
    }

    @Test
    void putOfUnknownIdIsNotFoundEvenWithInvalidBody() throws Exception {
        mockMvc.perform(putJson("999999999", example("invalid/ingredient-create-empty-name.json")))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.code").value("INGREDIENT_NOT_FOUND"));
    }

    @Test
    void putWithNameCarriedByAnotherIngredientReturns409() throws Exception {
        createFlour();
        String otherId = JsonPath.read(mockMvc.perform(postJson("{\"name\":\"zeste de yuzu\",\"quantity\":1,\"unit\":\"kg\"}"))
                .andReturn().getResponse().getContentAsString(), "$.id");

        mockMvc.perform(putJson(otherId, "{\"name\":\"Farine\",\"quantity\":1,\"unit\":\"kg\"}"))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.code").value("INGREDIENT_ALREADY_EXISTS"));
    }

    // --- DELETE ---

    @Test
    void deleteReturns204WithoutBodyAndRemovesIngredientFromPantry() throws Exception {
        String id = createFlour();

        mockMvc.perform(delete(COLLECTION + "/" + id))
                .andExpect(status().isNoContent())
                .andExpect(content().string(""));

        mockMvc.perform(get("/api/pantry"))
                .andExpect(jsonPath("$.ingredients[?(@.id == '" + id + "')]").isEmpty());
    }

    @Test
    void deleteOfUnknownAlreadyDeletedOrNonNumericIdReturns404() throws Exception {
        String id = createFlour();
        mockMvc.perform(delete(COLLECTION + "/" + id)).andExpect(status().isNoContent());

        for (String missing : new String[] {id, "999999999", "abc"}) {
            mockMvc.perform(delete(COLLECTION + "/" + missing))
                    .andExpect(status().isNotFound())
                    .andExpect(jsonPath("$.code").value("INGREDIENT_NOT_FOUND"));
        }
    }

    // --- helpers ---

    private String createFlour() throws Exception {
        String body = mockMvc.perform(postJson(example("valid/ingredient-create-request-valid.json")))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString();
        return JsonPath.read(body, "$.id");
    }

    private static org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder postJson(String body) {
        return post(COLLECTION).contentType(MediaType.APPLICATION_JSON).content(body);
    }

    private static org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder putJson(String id,
            String body) {
        return put(COLLECTION + "/" + id).contentType(MediaType.APPLICATION_JSON).content(body);
    }

    private static String example(String relativePath) throws IOException {
        return Files.readString(ContractSchemas.EXAMPLES_DIR.resolve(relativePath));
    }
}
