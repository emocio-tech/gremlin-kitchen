package com.gremlinkitchen.backend.service;

/** Raised when an ingredient write request does not satisfy the contract rules. */
public class InvalidIngredientException extends RuntimeException {

    public InvalidIngredientException(String message) {
        super(message);
    }
}
