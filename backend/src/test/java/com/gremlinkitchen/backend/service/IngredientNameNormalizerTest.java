package com.gremlinkitchen.backend.service;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.List;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.ValueSource;

class IngredientNameNormalizerTest {

    @ParameterizedTest
    @ValueSource(strings = {"Œufs", "Oeufs", "oeufs", " oeufs ", "ŒUFS", "œufs"})
    void eggSpellingsShareTheSameKey(String name) {
        assertThat(IngredientNameNormalizer.key(name)).isEqualTo("oeufs");
    }

    @Test
    void stripsDiacritics() {
        assertThat(IngredientNameNormalizer.key("Crème fraîche")).isEqualTo("creme fraiche");
    }

    @Test
    void ignoresCaseAndSurroundingWhitespace() {
        assertThat(IngredientNameNormalizer.key("  TOMATES \t")).isEqualTo("tomates");
    }

    @Test
    void keepsInnerSpacesAndDistinguishesDifferentNames() {
        assertThat(IngredientNameNormalizer.key("Pommes de terre")).isEqualTo("pommes de terre");
        assertThat(IngredientNameNormalizer.key("Pommes")).isNotEqualTo(IngredientNameNormalizer.key("Pommes de terre"));
    }

    @Test
    void tokensIgnoreCaseAccentsAndLigature() {
        assertThat(IngredientNameNormalizer.tokens("Crème Fraîche")).containsExactly("creme", "fraiche");
        assertThat(IngredientNameNormalizer.tokens("ŒUF")).containsExactly("oeuf");
    }

    @Test
    void tokensSplitOnAnyNonAlphanumericCharacter() {
        assertThat(IngredientNameNormalizer.tokens("beurre,  de-cacahuète (salé)"))
                .containsExactly("beurre", "de", "cacahuete", "sale");
        assertThat(IngredientNameNormalizer.tokens("d'amande")).containsExactly("d", "amande");
    }

    @Test
    void tokensOfBlankNameAreEmpty() {
        assertThat(IngredientNameNormalizer.tokens("  ,; ")).isEmpty();
    }

    @ParameterizedTest
    @CsvSource({"noisettes,noisette", "noix,noix", "pois,pois", "riz,riz", "lait,lait", "gaz,gaz",
            "oeufs,oeuf", "choux,chou", "pates,pate", "bras,bras", "mais,mais", "amandes,amande"})
    void tokensStripTrailingPluralOnlyWhenResultKeepsAtLeastFourCharacters(String input, String expected) {
        assertThat(IngredientNameNormalizer.tokens(input)).containsExactly(expected);
    }

    @Test
    void tokensAreIdempotent() {
        List<String> once = IngredientNameNormalizer.tokens("Noix de Cajous, Œufs frais");
        assertThat(IngredientNameNormalizer.tokens(String.join(" ", once))).isEqualTo(once);
    }

    @Test
    void tokensAreImmutable() {
        List<String> tokens = IngredientNameNormalizer.tokens("lait");
        org.junit.jupiter.api.Assertions.assertThrows(UnsupportedOperationException.class, () -> tokens.add("x"));
    }

    @Test
    void keyStillKeepsPluralAndPunctuation() {
        assertThat(IngredientNameNormalizer.key("Noisettes, d'amande")).isEqualTo("noisettes, d'amande");
    }
}
