package com.gremlinkitchen.backend.dto;

import java.util.List;

import com.fasterxml.jackson.annotation.JsonIgnore;
import com.fasterxml.jackson.annotation.JsonIgnoreProperties;

/**
 * Corps de {@code GET/PUT /api/profile} (schéma {@code Profile} du contrat). La liste est typée
 * {@code Object} pour que le service voie le brut reçu (un élément non texte doit être refusé, pas
 * converti en texte par Jackson) ; en réponse elle ne contient que des textes normalisés. Les champs
 * JSON inconnus sont ignorés.
 */
@JsonIgnoreProperties(ignoreUnknown = true)
public record ProfileDto(List<Object> allergens) {

    /** Construit une réponse à partir d'allergènes déjà normalisés. */
    public static ProfileDto ofNames(List<String> allergenNames) {
        return new ProfileDto(List.copyOf(allergenNames));
    }

    /**
     * Les allergènes sous forme de textes, pour les services qui n'ont pas à connaître le brut reçu.
     * Les éléments non texte (jamais présents dans une réponse du service) sont écartés.
     */
    @JsonIgnore
    public List<String> allergenNames() {
        return allergens.stream()
                .<String>mapMulti((element, sink) -> {
                    if (element instanceof String name) {
                        sink.accept(name);
                    }
                })
                .toList();
    }
}
