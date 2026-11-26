package com.gremlinkitchen.backend.controller;

import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.http.converter.HttpMessageNotReadableException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;

import com.gremlinkitchen.backend.dto.ApiErrorResponse;
import com.gremlinkitchen.backend.service.DuplicateIngredientException;
import com.gremlinkitchen.backend.service.IngredientNotFoundException;
import com.gremlinkitchen.backend.service.InvalidIngredientException;
import com.gremlinkitchen.backend.service.InvalidProfileException;
import com.gremlinkitchen.backend.service.ProfileUnreadableException;
import com.gremlinkitchen.backend.errors.GenerationError;

/**
 * Maps pantry write errors to the {@code ApiError} body of the API contract. Scoped by exception
 * type only: {@code GenerationController} never throws these exceptions and reads no request body,
 * so its behaviour is unchanged.
 */
@RestControllerAdvice
class PantryExceptionHandler {

    private static final String INVALID_REQUEST = "INVALID_REQUEST";
    private static final String INVALID_REQUEST_MESSAGE = "La requête est invalide : vérifiez les champs saisis.";

    @ExceptionHandler(InvalidIngredientException.class)
    ResponseEntity<ApiErrorResponse> handleInvalidIngredient(InvalidIngredientException exception) {
        return error(HttpStatus.BAD_REQUEST, INVALID_REQUEST, INVALID_REQUEST_MESSAGE);
    }

    @ExceptionHandler(InvalidProfileException.class)
    ResponseEntity<ApiErrorResponse> handleInvalidProfile(InvalidProfileException exception) {
        return error(HttpStatus.BAD_REQUEST, INVALID_REQUEST, INVALID_REQUEST_MESSAGE);
    }

    @ExceptionHandler(ProfileUnreadableException.class)
    ResponseEntity<ApiErrorResponse> handleUnreadableProfile() {
        GenerationError unavailable = GenerationError.SERVICE_UNAVAILABLE;
        return error(unavailable.httpStatus(), unavailable.name(), unavailable.defaultMessage());
    }

    @ExceptionHandler(HttpMessageNotReadableException.class)
    ResponseEntity<ApiErrorResponse> handleUnreadableBody() {
        return error(HttpStatus.BAD_REQUEST, INVALID_REQUEST, INVALID_REQUEST_MESSAGE);
    }

    @ExceptionHandler(IngredientNotFoundException.class)
    ResponseEntity<ApiErrorResponse> handleIngredientNotFound() {
        return error(HttpStatus.NOT_FOUND, "INGREDIENT_NOT_FOUND", "Cet ingrédient n'existe plus.");
    }

    @ExceptionHandler(DuplicateIngredientException.class)
    ResponseEntity<ApiErrorResponse> handleDuplicateIngredient() {
        return error(HttpStatus.CONFLICT, "INGREDIENT_ALREADY_EXISTS",
                "Cet ingrédient existe déjà dans votre garde-manger.");
    }

    private static ResponseEntity<ApiErrorResponse> error(HttpStatus status, String code, String message) {
        return ResponseEntity.status(status).body(new ApiErrorResponse(code, message));
    }
}
