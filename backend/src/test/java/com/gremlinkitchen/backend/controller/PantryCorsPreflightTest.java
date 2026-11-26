package com.gremlinkitchen.backend.controller;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.options;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.HttpHeaders;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.web.context.WebApplicationContext;

/** CORS pre-flight of the Angular dev server (http://localhost:4200) on the pantry endpoints. */
@SpringBootTest(properties = "spring.datasource.url=jdbc:h2:mem:pantry-cors-test;DB_CLOSE_DELAY=-1")
class PantryCorsPreflightTest {

    private static final String ANGULAR_ORIGIN = "http://localhost:4200";

    @Autowired
    private WebApplicationContext context;

    private MockMvc mockMvc;

    @BeforeEach
    void setUp() {
        mockMvc = MockMvcBuilders.webAppContextSetup(context).build();
    }

    @ParameterizedTest
    @CsvSource({
            "/api/pantry/ingredients, POST",
            "/api/pantry/ingredients/1, PUT",
            "/api/pantry/ingredients/1, DELETE",
            "/api/pantry/ingredients/suggestions, GET"
    })
    void preflightFromAngularOriginIsAllowed(String path, String method) throws Exception {
        mockMvc.perform(options(path)
                        .header(HttpHeaders.ORIGIN, ANGULAR_ORIGIN)
                        .header(HttpHeaders.ACCESS_CONTROL_REQUEST_METHOD, method)
                        .header(HttpHeaders.ACCESS_CONTROL_REQUEST_HEADERS, "content-type"))
                .andExpect(status().isOk())
                .andExpect(header().string(HttpHeaders.ACCESS_CONTROL_ALLOW_ORIGIN, ANGULAR_ORIGIN))
                .andExpect(result -> assertThat(result.getResponse().getHeader(HttpHeaders.ACCESS_CONTROL_ALLOW_METHODS))
                        .contains(method));
    }
}
