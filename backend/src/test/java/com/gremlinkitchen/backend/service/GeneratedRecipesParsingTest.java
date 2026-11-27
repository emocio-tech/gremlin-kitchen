package com.gremlinkitchen.backend.service;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;
import org.springframework.ai.converter.BeanOutputConverter;

import com.gremlinkitchen.backend.service.LlmProxyRecipeGenerator.GeneratedRecipes;

/** Parsing of the model's structured output with the same converter Spring AI uses for {@code entity(...)}. */
class GeneratedRecipesParsingTest {

    private final BeanOutputConverter<GeneratedRecipes> converter = new BeanOutputConverter<>(GeneratedRecipes.class);

    @Test
    void aSingleStringUnavailableCravingIngredientIsParsedAsAOneElementList() {
        GeneratedRecipes parsed = converter.convert("{\"recipes\": [], \"unavailableCravingIngredients\": \"basilic\"}");

        assertThat(parsed.unavailableCravingIngredients()).containsExactly("basilic");
    }

    @Test
    void anArrayOfUnavailableCravingIngredientsIsStillParsedAsIs() {
        GeneratedRecipes parsed = converter.convert(
                "{\"recipes\": [], \"unavailableCravingIngredients\": [\"basilic\", \"safran\"]}");

        assertThat(parsed.unavailableCravingIngredients()).containsExactly("basilic", "safran");
    }
}
