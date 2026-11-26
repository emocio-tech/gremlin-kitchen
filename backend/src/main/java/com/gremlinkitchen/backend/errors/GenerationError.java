package com.gremlinkitchen.backend.errors;

import org.springframework.http.HttpStatus;

/**
 * Generation errors of the contract ({@code ApiError.code} in contract/openapi.yaml): the three
 * failures of a generation attempt plus {@link #INVALID_REQUEST} for a malformed request body.
 */
public enum GenerationError {

    INVALID_REQUEST(
            HttpStatus.BAD_REQUEST,
            "La demande est invalide."),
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
