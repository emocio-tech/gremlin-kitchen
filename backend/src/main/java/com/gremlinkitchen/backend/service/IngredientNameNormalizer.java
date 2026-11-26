package com.gremlinkitchen.backend.service;

import java.text.Normalizer;
import java.util.Locale;
import java.util.regex.Pattern;

/**
 * Computes the comparison key of an ingredient name: two names are duplicates when their keys are
 * equal (case, accents, the "œ" ligature and surrounding whitespace are ignored).
 */
final class IngredientNameNormalizer {

    private static final Pattern DIACRITICS = Pattern.compile("\\p{M}+");

    private IngredientNameNormalizer() {
    }

    static String key(String name) {
        String withoutLigature = name.replace("œ", "oe").replace("Œ", "OE");
        String decomposed = Normalizer.normalize(withoutLigature, Normalizer.Form.NFD);
        return DIACRITICS.matcher(decomposed).replaceAll("").trim().toLowerCase(Locale.ROOT);
    }
}
