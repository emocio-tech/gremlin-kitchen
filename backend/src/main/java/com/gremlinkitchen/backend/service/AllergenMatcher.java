package com.gremlinkitchen.backend.service;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Optional;

import com.gremlinkitchen.backend.model.AllergenGroup;

/**
 * Détermine si un ingrédient contient un allergène déclaré. La correspondance se fait par suite
 * contiguë de jetons normalisés (jamais par sous-chaîne : « laitue » ne correspond pas à « lait »).
 * Une exclusion du groupe qui couvre l'occurrence du terme l'annule, pour ce groupe seulement.
 * Les alias du groupe comptent comme des termes implicites. Un allergène absent de la table devient son propre unique terme, sans exclusion.
 */
final class AllergenMatcher {

    /** Termes et exclusions effectifs d'un allergène déclaré. */
    private record Rules(List<List<String>> terms, List<List<String>> exclusions) {
    }

    private record Span(int start, int end) {
        boolean covers(Span other) {
            return start <= other.start && other.end <= end;
        }
    }

    private final AllergenTable table;

    AllergenMatcher(AllergenTable table) {
        this.table = table;
    }

    /**
     * Cherche le premier allergène déclaré (dans l'ordre de déclaration) dont l'ingrédient contient un
     * terme hors exclusion.
     *
     * @param ingredientName     nom de l'ingrédient, tel que saisi ou généré
     * @param declaredAllergens  allergènes déclarés, ordre de déclaration
     * @return l'allergène déclaré qui correspond, tel que fourni, ou vide si aucun
     */
    Optional<String> firstMatchingAllergen(String ingredientName, List<String> declaredAllergens) {
        List<String> ingredientTokens = IngredientNameNormalizer.tokens(ingredientName);
        for (String allergen : declaredAllergens) {
            List<String> allergenTokens = IngredientNameNormalizer.tokens(allergen);
            if (!allergenTokens.isEmpty() && matches(ingredientTokens, rulesFor(allergenTokens))) {
                return Optional.of(allergen);
            }
        }
        return Optional.empty();
    }

    /** Indique si l'allergène déclaré active un groupe de la table (sinon : seul son nom exact est contrôlé). */
    boolean isCoveredByTable(String allergen) {
        return findGroup(IngredientNameNormalizer.tokens(allergen)).isPresent();
    }

    private Rules rulesFor(List<String> allergenTokens) {
        return findGroup(allergenTokens)
                .map(group -> new Rules(termsWithAliases(group), group.exclusions()))
                .orElseGet(() -> new Rules(List.of(allergenTokens), List.of()));
    }

    /** Chaque alias du groupe est aussi un terme implicite (« gluten » comme ingrédient), soumis aux exclusions. */
    private static List<List<String>> termsWithAliases(AllergenGroup group) {
        List<List<String>> terms = new ArrayList<>(group.terms());
        terms.addAll(group.declarationAliases());
        return Collections.unmodifiableList(terms);
    }

    private Optional<AllergenGroup> findGroup(List<String> allergenTokens) {
        return table.groups().stream()
                .filter(group -> group.declarationAliases().contains(allergenTokens))
                .findFirst();
    }

    private static boolean matches(List<String> ingredientTokens, Rules rules) {
        List<Span> exclusionSpans = occurrences(ingredientTokens, rules.exclusions());
        return occurrences(ingredientTokens, rules.terms()).stream()
                .anyMatch(term -> exclusionSpans.stream().noneMatch(exclusion -> exclusion.covers(term)));
    }

    private static List<Span> occurrences(List<String> tokens, List<List<String>> sequences) {
        List<Span> spans = new ArrayList<>();
        for (List<String> sequence : sequences) {
            for (int start = 0; start + sequence.size() <= tokens.size(); start++) {
                if (tokens.subList(start, start + sequence.size()).equals(sequence)) {
                    spans.add(new Span(start, start + sequence.size()));
                }
            }
        }
        return Collections.unmodifiableList(spans);
    }
}
