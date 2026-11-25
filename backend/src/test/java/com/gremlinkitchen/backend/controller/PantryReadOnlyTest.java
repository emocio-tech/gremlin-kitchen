package com.gremlinkitchen.backend.controller;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.resttestclient.TestRestTemplate;
import org.springframework.boot.resttestclient.autoconfigure.AutoConfigureTestRestTemplate;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.http.HttpEntity;
import org.springframework.http.HttpMethod;
import org.springframework.http.ResponseEntity;

@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
@AutoConfigureTestRestTemplate
class PantryReadOnlyTest {

    enum WriteMethod {
        POST, PUT, PATCH, DELETE
    }

    @Autowired
    private TestRestTemplate restTemplate;

    @LocalServerPort
    private int port;

    @ParameterizedTest
    @EnumSource(WriteMethod.class)
    void writeMethodsOnPantryAreNotAllowed(WriteMethod method) {
        ResponseEntity<String> response = restTemplate.exchange(
                "http://localhost:" + port + "/api/pantry",
                HttpMethod.valueOf(method.name()),
                new HttpEntity<>("{}", jsonHeaders()),
                String.class);

        assertThat(response.getStatusCode().value()).isEqualTo(405);
    }

    private static org.springframework.http.HttpHeaders jsonHeaders() {
        org.springframework.http.HttpHeaders headers = new org.springframework.http.HttpHeaders();
        headers.setContentType(org.springframework.http.MediaType.APPLICATION_JSON);
        return headers;
    }
}
