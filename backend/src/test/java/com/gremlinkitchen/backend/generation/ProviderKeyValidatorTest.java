package com.gremlinkitchen.backend.generation;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;

class ProviderKeyValidatorTest {

    @Test
    void reportsKeyUnavailableWhenValueIsTheUnsetPlaceholder() {
        ProviderKeyValidator validator = new ProviderKeyValidator("unset");

        assertThat(validator.isKeyAvailable()).isFalse();
    }

    @Test
    void reportsKeyUnavailableWhenValueIsBlank() {
        ProviderKeyValidator validator = new ProviderKeyValidator("");

        assertThat(validator.isKeyAvailable()).isFalse();
    }

    @Test
    void reportsKeyUnavailableWhenValueIsNull() {
        ProviderKeyValidator validator = new ProviderKeyValidator(null);

        assertThat(validator.isKeyAvailable()).isFalse();
    }

    @Test
    void reportsKeyAvailableWhenValueIsAnyNonBlankSecret() {
        ProviderKeyValidator validator = new ProviderKeyValidator("sk-some-real-value");

        assertThat(validator.isKeyAvailable()).isTrue();
    }
}
