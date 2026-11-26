package com.gremlinkitchen.backend.service;

/**
 * Levée quand le profil mémorisé ne peut pas être lu ou écrit (échec d'accès aux données) ou que son contenu est
 * incohérent : la génération échoue alors par prudence.
 */
public class ProfileUnreadableException extends RuntimeException {

    public ProfileUnreadableException(String message) {
        super(message);
    }

    public ProfileUnreadableException(String message, Throwable cause) {
        super(message, cause);
    }
}
