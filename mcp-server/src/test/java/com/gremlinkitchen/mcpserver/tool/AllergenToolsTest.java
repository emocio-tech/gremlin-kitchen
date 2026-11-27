package com.gremlinkitchen.mcpserver.tool;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.util.List;
import java.util.stream.IntStream;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import com.gremlinkitchen.mcpserver.client.ApiErrorTranslator;
import com.gremlinkitchen.mcpserver.client.GremlinKitchenApiClient;
import com.gremlinkitchen.mcpserver.dto.Profile;

class AllergenToolsTest {

    private GremlinKitchenApiClient client;
    private ApiErrorTranslator translator;
    private AllergenTools tools;

    @BeforeEach
    void setUp() {
        client = mock(GremlinKitchenApiClient.class);
        translator = mock(ApiErrorTranslator.class);
        tools = new AllergenTools(client, translator);
    }

    @Test
    void listsNoAllergensWhenProfileIsEmpty() {
        when(client.getProfile()).thenReturn(new Profile(List.of()));

        assertThat(tools.listAllergens()).isEmpty();
    }

    @Test
    void listsDeclaredAllergens() {
        when(client.getProfile()).thenReturn(new Profile(List.of("arachide", "lait")));

        assertThat(tools.listAllergens()).containsExactly("arachide", "lait");
    }

    @Test
    void addKeepsExistingAllergens() {
        when(client.getProfile()).thenReturn(new Profile(List.of("lait")));
        when(client.updateProfile(new Profile(List.of("lait", "arachide"))))
                .thenReturn(new Profile(List.of("lait", "arachide")));

        assertThat(tools.addAllergen("arachide")).containsExactly("lait", "arachide");
        verify(client).updateProfile(new Profile(List.of("lait", "arachide")));
    }

    @Test
    void addOfAlreadyDeclaredAllergenIsNotAnErrorNorADuplicate() {
        when(client.getProfile()).thenReturn(new Profile(List.of("oeuf", "fruit a coque")));

        assertThat(tools.addAllergen("ŒUFS")).containsExactly("oeuf", "fruit a coque");
        assertThat(tools.addAllergen("Fruit à coque")).containsExactly("oeuf", "fruit a coque");
        verify(client, never()).updateProfile(any());
    }

    @Test
    void removeDropsOnlyTheMatchingAllergen() {
        when(client.getProfile()).thenReturn(new Profile(List.of("lait", "arachide", "oeuf")));
        when(client.updateProfile(new Profile(List.of("lait", "oeuf"))))
                .thenReturn(new Profile(List.of("lait", "oeuf")));

        assertThat(tools.removeAllergen("Arachides")).containsExactly("lait", "oeuf");
        verify(client).updateProfile(new Profile(List.of("lait", "oeuf")));
    }

    @Test
    void removeOfAbsentAllergenFailsClearlyWithoutPut() {
        when(client.getProfile()).thenReturn(new Profile(List.of("lait")));

        assertThatThrownBy(() -> tools.removeAllergen("arachide"))
                .isInstanceOf(McpToolException.class)
                .hasMessageContaining("arachide");
        verify(client, never()).updateProfile(any());
    }

    @Test
    void blankNameIsRefusedWithoutAnyCall() {
        assertThatThrownBy(() -> tools.addAllergen("   ")).isInstanceOf(McpToolException.class);
        assertThatThrownBy(() -> tools.addAllergen("")).isInstanceOf(McpToolException.class);
        assertThatThrownBy(() -> tools.addAllergen(null)).isInstanceOf(McpToolException.class);
        assertThatThrownBy(() -> tools.removeAllergen(" ")).isInstanceOf(McpToolException.class);
        verify(client, never()).updateProfile(any());
        verify(client, never()).getProfile();
    }

    @Test
    void backErrorOnUpdateBecomesReadableToolError() {
        List<String> twenty = IntStream.range(0, 20).mapToObj(i -> "allergen" + i).toList();
        RuntimeException failure = new RuntimeException("400");
        when(client.getProfile()).thenReturn(new Profile(twenty));
        when(client.updateProfile(any())).thenThrow(failure);
        when(translator.translate(eq(failure), any())).thenReturn("Au plus 20 allergènes sont acceptés.");

        assertThatThrownBy(() -> tools.addAllergen("sesame"))
                .isInstanceOf(McpToolException.class)
                .hasMessage("Au plus 20 allergènes sont acceptés.");
    }

    @Test
    void backErrorOnReadBecomesReadableToolError() {
        RuntimeException failure = new RuntimeException("connection refused");
        when(client.getProfile()).thenThrow(failure);
        when(translator.translate(eq(failure), any())).thenReturn("Le back est injoignable.");

        assertThatThrownBy(() -> tools.listAllergens())
                .isInstanceOf(McpToolException.class)
                .hasMessage("Le back est injoignable.");
    }
}
