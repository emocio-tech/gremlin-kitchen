package com.gremlinkitchen.backend.model;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.util.ArrayList;
import java.util.List;

import org.junit.jupiter.api.Test;

class GenerationContextTest {

    @Test
    void keepsTheDeclaredAllergens() {
        assertThat(new GenerationContext(List.of("lactose", "arachide")).allergens())
                .containsExactly("lactose", "arachide");
    }

    @Test
    void allergensMayBeEmpty() {
        assertThat(new GenerationContext(List.of()).allergens()).isEmpty();
    }

    @Test
    void copiesTheListDefensively() {
        List<String> source = new ArrayList<>(List.of("lactose"));
        GenerationContext context = new GenerationContext(source);

        source.add("arachide");

        assertThat(context.allergens()).containsExactly("lactose");
    }

    @Test
    void exposesAnImmutableList() {
        GenerationContext context = new GenerationContext(List.of("lactose"));

        assertThatThrownBy(() -> context.allergens().add("arachide"))
                .isInstanceOf(UnsupportedOperationException.class);
    }

    @Test
    void rejectsANullList() {
        assertThatThrownBy(() -> new GenerationContext(null)).isInstanceOf(NullPointerException.class);
    }

    @Test
    void rejectsANullElement() {
        assertThatThrownBy(() -> new GenerationContext(java.util.Arrays.asList("lactose", null)))
                .isInstanceOf(NullPointerException.class);
    }
}
