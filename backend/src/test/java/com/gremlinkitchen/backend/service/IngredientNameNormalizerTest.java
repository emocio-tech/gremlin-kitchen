package com.gremlinkitchen.backend.service;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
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
}
