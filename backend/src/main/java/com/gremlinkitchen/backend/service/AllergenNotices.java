package com.gremlinkitchen.backend.service;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Compose les avis de génération liés aux allergènes (research.md R9). Au plus un avis par cause :
 * (a) un avis par allergène ayant exclu des ingrédients du garde-manger, (b) un avis unique pour tous les
 * allergènes hors table. Au-delà de {@value #MAX_NOTICES} avis, (b) est prioritaire puis (a) dans l'ordre de
 * déclaration ; les avis (a) en excès sont fusionnés dans un dernier avis. Chaque avis tient en
 * {@value #MAX_CODE_POINTS} points de code au plus.
 */
final class AllergenNotices {

    static final int MAX_NOTICES = 5;
    static final int MAX_CODE_POINTS = 200;

    private static final String ELLIPSIS = "…";
    private static final String SEPARATOR = ", ";

    private AllergenNotices() {
    }

    /**
     * Compose les avis.
     *
     * @param discarded          ingrédients écartés du garde-manger, ordre d'origine
     * @param declaredAllergens  allergènes déclarés, ordre de déclaration
     * @param uncoveredAllergens allergènes déclarés absents de la table, ordre de déclaration (doublons tolérés)
     * @return avis dans l'ordre d'affichage : (b), puis (a), puis l'éventuel avis de fusion en dernier
     */
    static List<String> compose(List<AllergenGuard.DiscardedIngredient> discarded, List<String> declaredAllergens,
            List<String> uncoveredAllergens) {
        List<String> pantryNotices = pantryNotices(discarded, declaredAllergens);
        List<String> uncoveredNotice = uncoveredNotice(uncoveredAllergens);

        List<String> notices = new ArrayList<>(uncoveredNotice);
        int pantrySlots = MAX_NOTICES - uncoveredNotice.size();
        if (pantryNotices.size() <= pantrySlots) {
            notices.addAll(pantryNotices);
        } else {
            int kept = pantrySlots - 1;
            notices.addAll(pantryNotices.subList(0, kept));
            notices.add("Et " + (pantryNotices.size() - kept)
                    + " autres allergènes ont exclu des ingrédients du garde-manger.");
        }
        return List.copyOf(notices);
    }

    private static List<String> pantryNotices(List<AllergenGuard.DiscardedIngredient> discarded,
            List<String> declaredAllergens) {
        Map<String, List<String>> ingredientsByAllergen = new LinkedHashMap<>();
        for (String allergen : declaredAllergens) {
            ingredientsByAllergen.putIfAbsent(allergen, new ArrayList<>());
        }
        for (AllergenGuard.DiscardedIngredient ingredient : discarded) {
            ingredientsByAllergen.computeIfAbsent(ingredient.allergen(), key -> new ArrayList<>())
                    .add(ingredient.ingredientName());
        }
        return ingredientsByAllergen.entrySet().stream()
                .filter(entry -> !entry.getValue().isEmpty())
                .map(entry -> pantryNotice(entry.getKey(), entry.getValue()))
                .toList();
    }

    private static String pantryNotice(String allergen, List<String> ingredients) {
        String prefix = ingredients.size() == 1
                ? "Ingrédient du garde-manger ignoré car il correspond à l'allergène déclaré « " + allergen + " » : "
                : "Ingrédients du garde-manger ignorés car ils correspondent à l'allergène déclaré « " + allergen
                        + " » : ";
        return fit(prefix, ingredients, ".");
    }

    private static List<String> uncoveredNotice(List<String> uncoveredAllergens) {
        List<String> quoted = uncoveredAllergens.stream().distinct().map(name -> "« " + name + " »").toList();
        if (quoted.isEmpty()) {
            return List.of();
        }
        String notice = quoted.size() == 1
                ? fit("Les synonymes de l'allergène ", quoted, " ne sont pas couverts : seul son nom exact est contrôlé.")
                : fit("Les synonymes des allergènes ", quoted,
                        " ne sont pas couverts : seul leur nom exact est contrôlé.");
        return List.of(notice);
    }

    /**
     * Assemble {@code prefix + éléments séparés par « , » + suffix} en {@value #MAX_CODE_POINTS} points de code
     * au plus : la liste est tronquée à la frontière d'un élément et terminée par « … » ; si le premier élément
     * ne tient pas seul, il est lui-même coupé sur une frontière de point de code.
     */
    private static String fit(String prefix, List<String> items, String suffix) {
        String all = String.join(SEPARATOR, items);
        int budget = MAX_CODE_POINTS - codePoints(prefix) - codePoints(suffix);
        if (codePoints(all) <= budget) {
            return prefix + all + suffix;
        }
        String kept = "";
        for (String item : items) {
            String candidate = kept.isEmpty() ? item : kept + SEPARATOR + item;
            if (codePoints(candidate) + codePoints(SEPARATOR + ELLIPSIS) > budget) {
                break;
            }
            kept = candidate;
        }
        if (kept.isEmpty()) {
            String first = items.getFirst();
            int end = first.offsetByCodePoints(0, Math.min(codePoints(first), budget - codePoints(ELLIPSIS)));
            return prefix + first.substring(0, end) + ELLIPSIS + suffix;
        }
        return prefix + kept + SEPARATOR + ELLIPSIS + suffix;
    }

    private static int codePoints(String text) {
        return text.codePointCount(0, text.length());
    }
}
