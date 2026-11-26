package com.gremlinkitchen.backend.service;

/**
 * Computes the comparison key of an ingredient name: two names are duplicates when their keys are
 * equal (case, accents, the "œ" ligature and surrounding whitespace are ignored).
 */
public final class IngredientNameNormalizer {

    private IngredientNameNormalizer() {
    }

    public static String key(String name) {
        String withoutLigature = name.replace("œ", "oe").replace("Œ", "OE");
        return TextNormalization.stripDiacriticsAndLowerCase(withoutLigature).trim();
    }
}
