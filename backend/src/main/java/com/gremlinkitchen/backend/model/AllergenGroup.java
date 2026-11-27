package com.gremlinkitchen.backend.model;

import java.util.List;

/**
 * Groupe de la table de correspondances des allergènes (ressource {@code allergen-table.txt}).
 * Toutes les valeurs sont des suites de jetons normalisés (casse, accents et pluriel ignorés).
 *
 * @param name               identifiant normalisé du groupe (ex. {@code lactose})
 * @param declarationAliases noms déclarables qui activent le groupe
 * @param terms              termes qui provoquent le rejet d'un ingrédient
 * @param exclusions         suites de jetons qui annulent un terme, pour ce groupe seulement
 */
public record AllergenGroup(
        String name,
        List<List<String>> declarationAliases,
        List<List<String>> terms,
        List<List<String>> exclusions) {

    public AllergenGroup {
        declarationAliases = deepCopy(declarationAliases);
        terms = deepCopy(terms);
        exclusions = deepCopy(exclusions);
    }

    private static List<List<String>> deepCopy(List<List<String>> sequences) {
        return sequences.stream().map(List::copyOf).toList();
    }
}
