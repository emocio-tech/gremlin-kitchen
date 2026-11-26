package com.gremlinkitchen.backend.controller;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RestController;

import com.gremlinkitchen.backend.dto.IngredientRequest;
import com.gremlinkitchen.backend.service.DuplicateIngredientException;
import com.gremlinkitchen.backend.service.IngredientNotFoundException;
import com.gremlinkitchen.backend.service.InvalidIngredientException;

class PantryExceptionHandlerTest {

    private MockMvc mockMvc;

    @BeforeEach
    void setUp() {
        mockMvc = MockMvcBuilders.standaloneSetup(new ThrowingController())
                .setControllerAdvice(new PantryExceptionHandler())
                .build();
    }

    @Test
    void invalidIngredientIsMappedTo400InvalidRequest() throws Exception {
        mockMvc.perform(get("/invalid"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("INVALID_REQUEST"))
                .andExpect(jsonPath("$.message").isNotEmpty());
    }

    @Test
    void unknownIngredientIsMappedTo404IngredientNotFound() throws Exception {
        mockMvc.perform(get("/not-found"))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.code").value("INGREDIENT_NOT_FOUND"))
                .andExpect(jsonPath("$.message").isNotEmpty());
    }

    @Test
    void duplicateIngredientIsMappedTo409IngredientAlreadyExists() throws Exception {
        mockMvc.perform(get("/duplicate"))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.code").value("INGREDIENT_ALREADY_EXISTS"))
                .andExpect(jsonPath("$.message").isNotEmpty());
    }

    @Test
    void malformedJsonIsMappedTo400InvalidRequestWithoutTechnicalDetail() throws Exception {
        mockMvc.perform(post("/body").contentType(MediaType.APPLICATION_JSON).content("{not json"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("INVALID_REQUEST"))
                .andExpect(jsonPath("$.message").value(org.hamcrest.Matchers.not(
                        org.hamcrest.Matchers.containsString("Json"))));
    }

    @Test
    void unknownUnitIsMappedTo400InvalidRequest() throws Exception {
        mockMvc.perform(post("/body").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"name\":\"Riz\",\"quantity\":1,\"unit\":\"bucket\"}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("INVALID_REQUEST"));
    }

    @Test
    void wrongFieldTypeIsMappedTo400InvalidRequest() throws Exception {
        mockMvc.perform(post("/body").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"name\":\"Riz\",\"quantity\":\"abc\",\"unit\":\"g\"}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("INVALID_REQUEST"));
    }

    @RestController
    static class ThrowingController {

        @GetMapping("/invalid")
        void invalid() {
            throw new InvalidIngredientException("technical detail");
        }

        @GetMapping("/not-found")
        void notFound() {
            throw new IngredientNotFoundException("technical detail");
        }

        @GetMapping("/duplicate")
        void duplicate() {
            throw new DuplicateIngredientException("technical detail");
        }

        @PostMapping("/body")
        void body(@RequestBody IngredientRequest request) {
        }
    }
}
