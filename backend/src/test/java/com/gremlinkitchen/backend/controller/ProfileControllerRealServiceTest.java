package com.gremlinkitchen.backend.controller;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.BDDMockito.given;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.dao.DataAccessResourceFailureException;
import org.springframework.http.MediaType;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;

import java.util.Optional;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.gremlinkitchen.backend.contract.ContractSchemas;
import com.gremlinkitchen.backend.repository.ProfileRepository;
import com.gremlinkitchen.backend.service.ProfileService;

/**
 * {@code PUT /api/profile} through the real {@link ProfileService} (only the repository is faked):
 * the 400 and 503 answers come from the real service paths, not from a mocked exception.
 */
@WebMvcTest(ProfileController.class)
@Import(ProfileService.class)
class ProfileControllerRealServiceTest {

    private static final ObjectMapper JSON_MAPPER = new ObjectMapper();

    @Autowired
    private MockMvc mockMvc;

    @MockitoBean
    private ProfileRepository repository;

    @Test
    void putReturns503ServiceUnavailableConformingToApiErrorWhenTheDatabaseFails() throws Exception {
        given(repository.findById(1L)).willReturn(Optional.empty());
        given(repository.saveAndFlush(any())).willThrow(new DataAccessResourceFailureException("database down"));

        MvcResult result = mockMvc.perform(jsonPut("{\"allergens\":[\"lait\"]}"))
                .andExpect(status().isServiceUnavailable())
                .andExpect(jsonPath("$.code").value("SERVICE_UNAVAILABLE"))
                .andReturn();

        assertValidatesAgainstApiError(result);
    }

    @Test
    void putReturns400InvalidRequestAndStoresNothingWhenAnAllergenReducesToZeroTokens() throws Exception {
        MvcResult result = mockMvc.perform(jsonPut("{\"allergens\":[\"花生\"]}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("INVALID_REQUEST"))
                .andReturn();

        assertValidatesAgainstApiError(result);
        verify(repository, never()).saveAndFlush(any());
    }

    private static MockHttpServletRequestBuilder jsonPut(String body) {
        return put("/api/profile").contentType(MediaType.APPLICATION_JSON).content(body);
    }

    private static void assertValidatesAgainstApiError(MvcResult result) throws Exception {
        JsonNode body = JSON_MAPPER.readTree(result.getResponse().getContentAsString());
        assertThat(ContractSchemas.schemaFor("ApiError", ContractSchemas.readOpenApiComponents()).validate(body))
                .isEmpty();
    }
}
