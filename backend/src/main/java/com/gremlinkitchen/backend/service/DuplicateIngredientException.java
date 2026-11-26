package com.gremlinkitchen.backend.service;

/** Raised when another pantry ingredient already carries the same normalized name. */
public class DuplicateIngredientException extends RuntimeException {

    public DuplicateIngredientException(String message) {
        super(message);
    }
}
