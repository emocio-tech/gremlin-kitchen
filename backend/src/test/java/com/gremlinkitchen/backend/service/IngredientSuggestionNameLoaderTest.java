package com.gremlinkitchen.backend.service;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.List;

import org.junit.jupiter.api.Test;

class IngredientSuggestionNameLoaderTest {

    private final IngredientSuggestionNameLoader loader = new IngredientSuggestionNameLoader();

    @Test
    void loadsTheCuratedNamesFromTheClasspathFile() {
        List<String> names = loader.load();

        assertThat(names).isNotEmpty();
        assertThat(names).contains("Œufs", "Crème fraîche");
    }
}
