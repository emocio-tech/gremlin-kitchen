package com.gremlinkitchen.backend.controller;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.BDDMockito.given;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.util.List;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.gremlinkitchen.backend.contract.ContractSchemas;
import com.gremlinkitchen.backend.service.IngredientSuggestionService;

@WebMvcTest(IngredientSuggestionController.class)
class IngredientSuggestionControllerTest {

    private static final String URL = "/api/pantry/ingredients/suggestions";
    private static final ObjectMapper JSON_MAPPER = new ObjectMapper();

    @Autowired
    private MockMvc mockMvc;

    @MockitoBean
    private IngredientSuggestionService service;

    @Test
    void returnsSuggestionsConformingToContract() throws Exception {
        given(service.suggest("tomate")).willReturn(List.of("tomate", "tomate cerise"));

        MvcResult result = mockMvc.perform(get(URL).param("query", "tomate"))
                .andExpect(status().isOk())
                .andExpect(content().json("{\"suggestions\":[\"tomate\",\"tomate cerise\"]}", true))
                .andReturn();

        assertValidates(result, "IngredientSuggestions");
    }

    @Test
    void returnsEmptyListWhenNothingMatches() throws Exception {
        given(service.suggest("zzz")).willReturn(List.of());

        MvcResult result = mockMvc.perform(get(URL).param("query", "zzz"))
                .andExpect(status().isOk())
                .andExpect(content().json("{\"suggestions\":[]}", true))
                .andReturn();

        assertValidates(result, "IngredientSuggestions");
    }

    @Test
    void acceptsQueryOfExactlySixtyCodePoints() throws Exception {
        String query = "a".repeat(60);
        given(service.suggest(query)).willReturn(List.of());

        mockMvc.perform(get(URL).param("query", query)).andExpect(status().isOk());
    }

    @Test
    void rejectsAbsentQuery() throws Exception {
        assertInvalidRequest(get(URL));
    }

    @Test
    void rejectsEmptyQuery() throws Exception {
        assertInvalidRequest(get(URL).param("query", ""));
    }

    @Test
    void rejectsBlankQuery() throws Exception {
        assertInvalidRequest(get(URL).param("query", "   "));
    }

    @Test
    void rejectsQueryLongerThanSixtyCodePoints() throws Exception {
        assertInvalidRequest(get(URL).param("query", "a".repeat(61)));
    }

    private void assertInvalidRequest(MockHttpServletRequestBuilder request) throws Exception {
        MvcResult result = mockMvc.perform(request)
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("INVALID_REQUEST"))
                .andExpect(jsonPath("$.message").isNotEmpty())
                .andReturn();

        assertValidates(result, "ApiError");
    }

    private static void assertValidates(MvcResult result, String schemaName) throws Exception {
        JsonNode body = JSON_MAPPER.readTree(result.getResponse().getContentAsString());
        JsonNode components = ContractSchemas.readOpenApiComponents();
        assertThat(ContractSchemas.schemaFor(schemaName, components).validate(body)).isEmpty();
    }
}
