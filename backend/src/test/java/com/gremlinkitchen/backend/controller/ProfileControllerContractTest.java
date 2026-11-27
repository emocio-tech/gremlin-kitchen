package com.gremlinkitchen.backend.controller;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.isNull;
import static org.mockito.BDDMockito.given;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.util.List;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.http.MediaType;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;
import org.springframework.test.web.servlet.ResultMatcher;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.gremlinkitchen.backend.contract.ContractSchemas;
import com.gremlinkitchen.backend.dto.ProfileDto;
import com.gremlinkitchen.backend.service.InvalidProfileException;
import com.gremlinkitchen.backend.service.ProfileService;
import com.gremlinkitchen.backend.service.ProfileUnreadableException;

/** The real HTTP bodies of {@link ProfileController} validate against the contract's {@code Profile}/{@code ApiError}. */
@WebMvcTest(ProfileController.class)
class ProfileControllerContractTest {

    private static final ObjectMapper JSON_MAPPER = new ObjectMapper();

    @Autowired
    private MockMvc mockMvc;

    @MockitoBean
    private ProfileService profileService;

    @Test
    void getReturns200ConformingToProfileSchema() throws Exception {
        given(profileService.readProfile()).willReturn(new ProfileDto(List.of("lait", "gluten")));

        assertBodyValidates(get("/api/profile"), status().isOk(), "Profile");
    }

    @Test
    void getWithEmptyProfileReturnsEmptyList() throws Exception {
        given(profileService.readProfile()).willReturn(new ProfileDto(List.of()));

        assertBodyValidates(get("/api/profile"), status().isOk(), "Profile");
        mockMvc.perform(get("/api/profile")).andExpect(jsonPath("$.allergens").isEmpty());
    }

    @Test
    void putReturns200WithStoredListConformingToProfileSchema() throws Exception {
        given(profileService.replaceProfile(any())).willReturn(new ProfileDto(List.of("fruit a coque")));

        assertBodyValidates(jsonPut("{\"allergens\":[\"Fruits à coque\"]}"), status().isOk(), "Profile");
        mockMvc.perform(jsonPut("{\"allergens\":[\"Fruits à coque\"]}"))
                .andExpect(jsonPath("$.allergens[0]").value("fruit a coque"));
    }

    @Test
    void putInvalidProfileReturns400InvalidRequestConformingToApiError() throws Exception {
        given(profileService.replaceProfile(any())).willThrow(new InvalidProfileException("too many"));

        assertBodyValidates(jsonPut("{\"allergens\":[1]}"), status().isBadRequest(), "ApiError");
        mockMvc.perform(jsonPut("{\"allergens\":[1]}")).andExpect(jsonPath("$.code").value("INVALID_REQUEST"));
    }

    @Test
    void putMalformedBodyReturns400InvalidRequest() throws Exception {
        assertBodyValidates(jsonPut("{not json"), status().isBadRequest(), "ApiError");
        mockMvc.perform(jsonPut("{\"allergens\":\"lait\"}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("INVALID_REQUEST"));
    }

    @Test
    void putWithoutBodyReturns400InvalidRequest() throws Exception {
        given(profileService.replaceProfile(isNull())).willThrow(new InvalidProfileException("body missing"));

        assertBodyValidates(put("/api/profile"), status().isBadRequest(), "ApiError");
    }

    @Test
    void getReturns503ServiceUnavailableConformingToApiErrorWhenTheProfileIsUnreadable() throws Exception {
        given(profileService.readProfile()).willThrow(new ProfileUnreadableException("unreadable", new RuntimeException()));

        assertBodyValidates(get("/api/profile"), status().isServiceUnavailable(), "ApiError");
        mockMvc.perform(get("/api/profile")).andExpect(jsonPath("$.code").value("SERVICE_UNAVAILABLE"));
    }

    @Test
    void putReturns503ServiceUnavailableConformingToApiErrorWhenTheProfileIsUnreadable() throws Exception {
        given(profileService.replaceProfile(any())).willThrow(new ProfileUnreadableException("unreadable", new RuntimeException()));

        assertBodyValidates(jsonPut("{\"allergens\":[\"lait\"]}"), status().isServiceUnavailable(), "ApiError");
        mockMvc.perform(jsonPut("{\"allergens\":[\"lait\"]}")).andExpect(jsonPath("$.code").value("SERVICE_UNAVAILABLE"));
    }

    private static MockHttpServletRequestBuilder jsonPut(String body) {
        return put("/api/profile").contentType(MediaType.APPLICATION_JSON).content(body);
    }

    private void assertBodyValidates(MockHttpServletRequestBuilder request, ResultMatcher expectedStatus,
            String schemaName) throws Exception {
        MvcResult result = mockMvc.perform(request).andExpect(expectedStatus).andReturn();

        JsonNode body = JSON_MAPPER.readTree(result.getResponse().getContentAsString());
        JsonNode components = ContractSchemas.readOpenApiComponents();
        assertThat(ContractSchemas.schemaFor(schemaName, components).validate(body))
                .as("response body must validate against %s", schemaName)
                .isEmpty();
    }
}
