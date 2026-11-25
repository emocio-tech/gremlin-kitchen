package com.gremlinkitchen.backend.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import org.junit.jupiter.api.Test;

class GenerationPropertiesTest {

    @Test
    void appliesDefaultsWhenNothingIsConfigured() {
        GenerationProperties properties = new GenerationProperties(null, null, null, null, null, null);

        assertThat(properties.maxAttempts()).isEqualTo(3);
        assertThat(properties.timeoutSeconds()).isEqualTo(60);
        assertThat(properties.maxGenerationsPerPeriod()).isEqualTo(10);
        assertThat(properties.recipesPerRequest()).isEqualTo(3);
        assertThat(properties.candidateRecipesRequested()).isEqualTo(6);
    }

    @Test
    void capsRecipesPerRequestAtTheContractMaximum() {
        GenerationProperties properties = new GenerationProperties(null, null, null, 10, null, null);

        assertThat(properties.recipesPerRequest()).isEqualTo(3);
    }

    @Test
    void rejectsAMaxAttemptsBelowOne() {
        assertThatThrownBy(() -> new GenerationProperties(0, null, null, null, null, null))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("generation.max-attempts");
    }

    @Test
    void rejectsATimeoutBelowOne() {
        assertThatThrownBy(() -> new GenerationProperties(null, 0, null, null, null, null))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("generation.timeout-seconds");
    }

    @Test
    void rejectsAGenerationLimitBelowOne() {
        assertThatThrownBy(() -> new GenerationProperties(null, null, -1, null, null, null))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("generation.max-generations-per-period");
    }

    @Test
    void rejectsARecipesPerRequestBelowOne() {
        assertThatThrownBy(() -> new GenerationProperties(null, null, null, 0, null, null))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("generation.recipes-per-request");
    }

    @Test
    void rejectsACandidateCountBelowOne() {
        assertThatThrownBy(() -> new GenerationProperties(null, null, null, null, 0, null))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("generation.candidate-recipes-requested");
    }
}
