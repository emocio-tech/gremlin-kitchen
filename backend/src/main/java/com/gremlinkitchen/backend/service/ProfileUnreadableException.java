package com.gremlinkitchen.backend.service;

/** Levée quand le profil mémorisé ne peut pas être lu (échec d'accès aux données) : la génération échoue alors par prudence. */
public class ProfileUnreadableException extends RuntimeException {

    public ProfileUnreadableException(String message, Throwable cause) {
        super(message, cause);
    }
}
