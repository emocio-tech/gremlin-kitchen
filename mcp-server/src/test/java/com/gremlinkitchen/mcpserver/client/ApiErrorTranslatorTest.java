package com.gremlinkitchen.mcpserver.client;

import static org.assertj.core.api.Assertions.assertThat;

import java.net.ConnectException;
import java.nio.charset.StandardCharsets;

import org.junit.jupiter.api.Test;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.web.client.ResourceAccessException;
import org.springframework.web.client.RestClientResponseException;

import com.gremlinkitchen.mcpserver.dto.UnitValue;

class ApiErrorTranslatorTest {

    private final ApiErrorTranslator translator = new ApiErrorTranslator();

    @Test
    void invalidRequestListsValidUnits() {
        String message = translator.translate(response(HttpStatus.BAD_REQUEST,
                "{\"code\":\"INVALID_REQUEST\",\"message\":\"La demande est invalide.\"}"));

        assertThat(message).contains("invalide").contains(UnitValue.validValues());
    }

    @Test
    void invalidRequestUsesTheCallerSuppliedMessageForTheirOwnDomain() {
        String message = translator.translate(response(HttpStatus.BAD_REQUEST,
                "{\"code\":\"INVALID_REQUEST\",\"message\":\"La demande est invalide.\"}"),
                "Au plus 20 allergènes sont acceptés.");

        assertThat(message).contains("invalide").contains("Au plus 20 allergènes sont acceptés.")
                .doesNotContain(UnitValue.validValues());
    }

    @Test
    void notFoundSuggestsListingAgain() {
        String message = translator.translate(response(HttpStatus.NOT_FOUND,
                "{\"code\":\"INGREDIENT_NOT_FOUND\",\"message\":\"Cet ingrédient n'existe pas.\"}"));

        assertThat(message).contains("introuvable").contains("list_pantry_ingredients");
    }

    @Test
    void conflictSaysIngredientAlreadyExists() {
        String message = translator.translate(response(HttpStatus.CONFLICT,
                "{\"code\":\"INGREDIENT_ALREADY_EXISTS\",\"message\":\"Déjà présent.\"}"));

        assertThat(message).contains("déjà");
    }

    @Test
    void connectionFailureSaysApplicationUnreachable() {
        String message = translator.translate(new ResourceAccessException("I/O error",
                new ConnectException("Connection refused: localhost:8080")));

        assertThat(message).contains("injoignable").contains("démarrée")
                .doesNotContain("localhost", "Connection refused");
    }

    @Test
    void serverErrorHidesInternalDetails() {
        String message = translator.translate(response(HttpStatus.INTERNAL_SERVER_ERROR,
                "{\"code\":\"X\",\"message\":\"NullPointerException at com.foo.Bar\"}"));

        assertThat(message).contains("Erreur inattendue").doesNotContain("NullPointerException", "com.foo");
    }

    @Test
    void unparsableBodyStillTranslatedFromStatus() {
        String message = translator.translate(response(HttpStatus.SERVICE_UNAVAILABLE, "<html>boom</html>"));

        assertThat(message).contains("Erreur inattendue").doesNotContain("html");
    }

    @Test
    void unknownExceptionGetsGenericMessage() {
        String message = translator.translate(new IllegalStateException("secret internal"));

        assertThat(message).contains("Erreur inattendue").doesNotContain("secret");
    }

    private static RestClientResponseException response(HttpStatus status, String body) {
        HttpHeaders headers = new HttpHeaders();
        headers.setContentType(MediaType.APPLICATION_JSON);
        return new RestClientResponseException(status.getReasonPhrase(), status.value(),
                status.getReasonPhrase(), headers, body.getBytes(StandardCharsets.UTF_8), StandardCharsets.UTF_8);
    }
}
