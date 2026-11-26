package com.gremlinkitchen.backend.service;

/** Levée quand une demande de remplacement du profil ne respecte pas les règles du contrat. */
public class InvalidProfileException extends RuntimeException {

    public InvalidProfileException(String message) {
        super(message);
    }
}
