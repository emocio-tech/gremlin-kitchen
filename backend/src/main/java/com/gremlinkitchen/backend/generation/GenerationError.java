package com.gremlinkitchen.backend.generation;

import org.springframework.http.HttpStatus;

/**
 * The three frozen contract errors (contract/openapi.yaml v1.0.0, {@code ApiError.code}).
 */
public enum GenerationError {

    GENERATION_IMPOSSIBLE(
            HttpStatus.UNPROCESSABLE_ENTITY,
            "Aucune recette réalisable avec le contenu du garde-manger."),
    MODEL_RESPONSE_INVALID(
            HttpStatus.BAD_GATEWAY,
            "Le modèle n'a pas renvoyé de réponse exploitable."),
    SERVICE_UNAVAILABLE(
            HttpStatus.SERVICE_UNAVAILABLE,
            "Le service est momentanément indisponible. Veuillez réessayer plus tard.");

    private final HttpStatus httpStatus;
    private final String defaultMessage;

    GenerationError(HttpStatus httpStatus, String defaultMessage) {
        this.httpStatus = httpStatus;
        this.defaultMessage = defaultMessage;
    }

    public HttpStatus httpStatus() {
        return httpStatus;
    }

    public String defaultMessage() {
        return defaultMessage;
    }
}
