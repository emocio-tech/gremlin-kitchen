package com.gremlinkitchen.backend.service;

/** Raised when no pantry ingredient matches the requested identifier. */
public class IngredientNotFoundException extends RuntimeException {

    public IngredientNotFoundException(String message) {
        super(message);
    }
}
