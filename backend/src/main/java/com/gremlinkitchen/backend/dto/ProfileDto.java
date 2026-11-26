package com.gremlinkitchen.backend.dto;

import java.util.List;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;

/**
 * Corps de {@code GET/PUT /api/profile} (schéma {@code Profile} du contrat). La liste est typée
 * {@code Object} pour que le service voie le brut reçu (un élément non texte doit être refusé, pas
 * converti en texte par Jackson) ; en réponse elle ne contient que des textes normalisés. Les champs
 * JSON inconnus sont ignorés.
 */
@JsonIgnoreProperties(ignoreUnknown = true)
public record ProfileDto(List<Object> allergens) {
}
