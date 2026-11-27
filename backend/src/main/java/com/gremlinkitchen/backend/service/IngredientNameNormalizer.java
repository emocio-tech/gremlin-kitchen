package com.gremlinkitchen.backend.service;

import java.text.Normalizer;
import java.util.Arrays;
import java.util.List;
import java.util.Locale;
import java.util.regex.Pattern;

/**
 * Normalise les noms d'ingrédients. {@link #key(String)} donne la clé de comparaison : deux noms sont
 * doublons lorsque leurs clés sont égales (casse, accents, ligature "œ" et espaces autour ignorés).
 * {@link #tokens(String)} découpe le nom en mots normalisés, pluriel retiré, pour la correspondance
 * d'allergènes.
 */
public final class IngredientNameNormalizer {

    private static final Pattern NON_ALPHANUMERIC = Pattern.compile("[^a-z0-9]+");

    /** Longueur minimale d'un jeton après retrait du pluriel (protège « pois », « noix », « riz »). */
    private static final int MIN_SINGULAR_LENGTH = 4;

    private IngredientNameNormalizer() {
    }

    public static String key(String name) {
        String withoutLigature = name.replace("œ", "oe").replace("Œ", "OE");
        return TextNormalization.stripDiacriticsAndLowerCase(withoutLigature).trim();
    }

    /**
     * {@link #key(String)}, puis retrait d'un {@code s} ou {@code x} final, seulement si le résultat garde au
     * moins {@value #MIN_SINGULAR_LENGTH} caractères (protège « pois », « noix », « riz »). Rend comparables
     * deux noms d'ingrédient au singulier/pluriel près avec la même règle que {@link #tokens(String)}, pour
     * que la correspondance d'allergènes et le contrôle de cohérence du garde-manger s'accordent sur ce qui
     * compte comme « le même ingrédient ».
     */
    public static String singularKey(String name) {
        return singular(key(name));
    }

    /**
     * Découpe le nom en jetons : {@link #key(String)}, puis coupure sur tout caractère non
     * alphanumérique, puis retrait d'un {@code s} ou {@code x} final par jeton, seulement si le jeton
     * garde au moins quatre caractères. L'opération est idempotente.
     *
     * @return liste immuable de jetons, vide si le nom ne contient aucun caractère alphanumérique
     */
    static List<String> tokens(String name) {
        return Arrays.stream(NON_ALPHANUMERIC.split(key(name)))
                .filter(token -> !token.isEmpty())
                .map(IngredientNameNormalizer::singular)
                .toList();
    }

    private static String singular(String token) {
        boolean plural = token.endsWith("s") || token.endsWith("x");
        if (plural && token.length() - 1 >= MIN_SINGULAR_LENGTH) {
            return token.substring(0, token.length() - 1);
        }
        return token;
    }
}
