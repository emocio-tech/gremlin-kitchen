package com.gremlinkitchen.mcpserver.client;

import org.springframework.stereotype.Component;
import org.springframework.web.client.ResourceAccessException;
import org.springframework.web.client.RestClientResponseException;

import com.gremlinkitchen.mcpserver.dto.UnitValue;

/** Turns back-end and network failures into French messages for the agent, without internal details. */
@Component
public class ApiErrorTranslator {

    private static final String UNEXPECTED_ERROR =
            "Erreur inattendue du serveur Gremlin Kitchen. Réessayez plus tard.";

    public String translate(Throwable cause) {
        if (cause instanceof RestClientResponseException response) {
            return translateStatus(response.getStatusCode().value());
        }
        if (cause instanceof ResourceAccessException) {
            return "L'application Gremlin Kitchen est injoignable. "
                    + "Vérifiez qu'elle est démarrée, puis réessayez.";
        }
        return UNEXPECTED_ERROR;
    }

    private static String translateStatus(int status) {
        return switch (status) {
            case 400 -> "Demande invalide. Le nom doit être renseigné, la quantité strictement positive "
                    + "et l'unité parmi : " + UnitValue.validValues() + ".";
            case 404 -> "Ingrédient introuvable. Listez le garde-manger avec list_pantry_ingredients "
                    + "pour obtenir les identifiants valides.";
            case 409 -> "Cet ingrédient est déjà présent dans le garde-manger. "
                    + "Modifiez-le plutôt que de l'ajouter à nouveau.";
            default -> UNEXPECTED_ERROR;
        };
    }
}
