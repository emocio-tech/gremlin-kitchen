package com.gremlinkitchen.backend.model;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.util.ArrayList;
import java.util.List;

import org.junit.jupiter.api.Test;

class GenerationContextTest {

    @Test
    void keepsTheDeclaredAllergens() {
        assertThat(new GenerationContext(List.of("lactose", "arachide"), Craving.none()).allergens())
                .containsExactly("lactose", "arachide");
    }

    @Test
    void keepsTheCraving() {
        assertThat(new GenerationContext(List.of(), Craving.of("un gâteau")).craving()).isEqualTo(Craving.of("un gâteau"));
    }

    @Test
    void allergensMayBeEmpty() {
        assertThat(new GenerationContext(List.of(), Craving.none()).allergens()).isEmpty();
    }

    @Test
    void isEqualToAContextWithTheSameValues() {
        GenerationContext context = new GenerationContext(List.of("lactose"), Craving.of("un gâteau"));

        assertThat(context).isEqualTo(new GenerationContext(List.of("lactose"), Craving.of("un gâteau")))
                .hasSameHashCodeAs(new GenerationContext(List.of("lactose"), Craving.of("un gâteau")))
                .isNotEqualTo(new GenerationContext(List.of("lactose"), Craving.none()))
                .isNotEqualTo(new GenerationContext(List.of(), Craving.of("un gâteau")));
    }

    @Test
    void copiesTheListDefensively() {
        List<String> source = new ArrayList<>(List.of("lactose"));
        GenerationContext context = new GenerationContext(source, Craving.none());

        source.add("arachide");

        assertThat(context.allergens()).containsExactly("lactose");
    }

    @Test
    void exposesAnImmutableList() {
        GenerationContext context = new GenerationContext(List.of("lactose"), Craving.none());

        assertThatThrownBy(() -> context.allergens().add("arachide"))
                .isInstanceOf(UnsupportedOperationException.class);
    }

    @Test
    void rejectsANullList() {
        assertThatThrownBy(() -> new GenerationContext(null, Craving.none())).isInstanceOf(NullPointerException.class);
    }

    @Test
    void rejectsANullElement() {
        assertThatThrownBy(() -> new GenerationContext(java.util.Arrays.asList("lactose", null), Craving.none()))
                .isInstanceOf(NullPointerException.class);
    }

    @Test
    void rejectsANullCraving() {
        assertThatThrownBy(() -> new GenerationContext(List.of(), null)).isInstanceOf(NullPointerException.class);
    }

    @Test
    void compatibilityConstructorHasNoForbiddenIngredients() {
        assertThat(new GenerationContext(List.of("lactose"), Craving.none()).forbiddenIngredients()).isEmpty();
    }

    @Test
    void keepsTheForbiddenIngredients() {
        ForbiddenIngredient forbidden = new ForbiddenIngredient("beurre", "lactose");

        GenerationContext context = new GenerationContext(List.of("lactose"), Craving.none(), List.of(forbidden));

        assertThat(context.forbiddenIngredients()).containsExactly(forbidden);
    }

    @Test
    void copiesTheForbiddenIngredientsListDefensively() {
        List<ForbiddenIngredient> source = new ArrayList<>(List.of(new ForbiddenIngredient("beurre", "lactose")));
        GenerationContext context = new GenerationContext(List.of("lactose"), Craving.none(), source);

        source.add(new ForbiddenIngredient("farine", "gluten"));

        assertThat(context.forbiddenIngredients()).hasSize(1);
    }

    @Test
    void exposesAnImmutableForbiddenIngredientsList() {
        GenerationContext context = new GenerationContext(
                List.of("lactose"), Craving.none(), new ArrayList<>(List.of(new ForbiddenIngredient("beurre", "lactose"))));

        assertThatThrownBy(() -> context.forbiddenIngredients().add(new ForbiddenIngredient("farine", "gluten")))
                .isInstanceOf(UnsupportedOperationException.class);
    }

    @Test
    void withForbiddenIngredientsReturnsANewContextWithTheSameAllergensAndCravingButTheGivenForbiddenIngredients() {
        GenerationContext original = new GenerationContext(
                List.of("lactose"), Craving.of("un gâteau"), List.of(new ForbiddenIngredient("beurre", "lactose")));
        List<ForbiddenIngredient> replacement = List.of(
                new ForbiddenIngredient("beurre", "lactose"), new ForbiddenIngredient("farine", "gluten"));

        GenerationContext updated = original.withForbiddenIngredients(replacement);

        assertThat(updated.allergens()).containsExactly("lactose");
        assertThat(updated.craving()).isEqualTo(Craving.of("un gâteau"));
        assertThat(updated.forbiddenIngredients()).containsExactlyElementsOf(replacement);
        // The original is unchanged (records are immutable).
        assertThat(original.forbiddenIngredients()).containsExactly(new ForbiddenIngredient("beurre", "lactose"));
    }

    @Test
    void forbiddenIngredientIsAStructurallyEqualRecord() {
        ForbiddenIngredient forbidden = new ForbiddenIngredient("beurre", "lactose");

        assertThat(forbidden).isEqualTo(new ForbiddenIngredient("beurre", "lactose"))
                .hasSameHashCodeAs(new ForbiddenIngredient("beurre", "lactose"))
                .isNotEqualTo(new ForbiddenIngredient("beurre", "gluten"));
    }
}
