package com.gremlinkitchen.backend.service;

import java.text.Normalizer;
import java.util.Locale;
import java.util.regex.Pattern;

/**
 * Strictly the common part of name normalization shared by {@link IngredientNameNormalizer} (exact
 * duplicate detection) and {@link PantryConsistencyChecker} (approximate recipe/pantry matching):
 * NFD decomposition, diacritics removal and lower-casing. Each caller then applies its own
 * additional rules (ligature handling, plural stripping...).
 */
final class TextNormalization {

    private static final Pattern DIACRITICS = Pattern.compile("\\p{M}+");

    private TextNormalization() {
    }

    static String stripDiacriticsAndLowerCase(String text) {
        String decomposed = Normalizer.normalize(text, Normalizer.Form.NFD);
        return DIACRITICS.matcher(decomposed).replaceAll("").toLowerCase(Locale.ROOT);
    }
}
