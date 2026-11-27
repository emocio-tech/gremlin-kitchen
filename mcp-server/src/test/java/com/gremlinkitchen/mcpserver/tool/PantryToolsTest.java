package com.gremlinkitchen.mcpserver.tool;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import java.math.BigDecimal;
import java.util.List;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpStatus;
import org.springframework.web.client.HttpClientErrorException;

import com.gremlinkitchen.mcpserver.client.ApiErrorTranslator;
import com.gremlinkitchen.mcpserver.client.GremlinKitchenApiClient;
import com.gremlinkitchen.mcpserver.dto.IngredientRequest;
import com.gremlinkitchen.mcpserver.dto.Pantry;
import com.gremlinkitchen.mcpserver.dto.PantryIngredient;
import com.gremlinkitchen.mcpserver.dto.UnitValue;

class PantryToolsTest {

    private static final PantryIngredient FLOUR =
            new PantryIngredient("id-1", "Farine", new BigDecimal("500"), UnitValue.G);

    private GremlinKitchenApiClient client;
    private ApiErrorTranslator translator;
    private PantryTools tools;

    @BeforeEach
    void setUp() {
        client = mock(GremlinKitchenApiClient.class);
        translator = mock(ApiErrorTranslator.class);
        when(translator.translate(any(), any())).thenReturn("message traduit");
        tools = new PantryTools(client, translator);
    }

    private static HttpClientErrorException status(HttpStatus status) {
        return HttpClientErrorException.create(status, status.getReasonPhrase(), null, null, null);
    }

    @Test
    void listsIngredients() {
        when(client.getPantry()).thenReturn(new Pantry(List.of(FLOUR)));

        assertThat(tools.listPantryIngredients()).containsExactly(FLOUR);
    }

    @Test
    void listsEmptyPantry() {
        when(client.getPantry()).thenReturn(new Pantry(List.of()));

        assertThat(tools.listPantryIngredients()).isEmpty();
    }

    @Test
    void addsIngredient() {
        var request = new IngredientRequest("Farine", new BigDecimal("500"), UnitValue.G);
        when(client.addIngredient(request)).thenReturn(FLOUR);

        assertThat(tools.addPantryIngredient("Farine", new BigDecimal("500"), "g")).isEqualTo(FLOUR);
    }

    @Test
    void reportsDuplicateIngredientAsToolError() {
        when(client.addIngredient(any())).thenThrow(status(HttpStatus.CONFLICT));
        when(translator.translate(any(), any())).thenReturn("Cet ingrédient est déjà présent.");

        assertThatThrownBy(() -> tools.addPantryIngredient("Farine", BigDecimal.ONE, "g"))
                .isInstanceOf(McpToolException.class)
                .hasMessage("Cet ingrédient est déjà présent.");
    }

    @Test
    void reportsInvalidRequestAsToolError() {
        when(client.addIngredient(any())).thenThrow(status(HttpStatus.BAD_REQUEST));
        when(translator.translate(any(), any()))
                .thenReturn("Demande invalide. Unités valides : g, kg, ml, l, tsp, tbsp, unit.");

        assertThatThrownBy(() -> tools.addPantryIngredient("", BigDecimal.ZERO, "g"))
                .isInstanceOf(McpToolException.class)
                .hasMessageContaining("g, kg, ml, l, tsp, tbsp, unit");
    }

    @Test
    void updatesOnlyProvidedFieldsKeepingTheSameId() {
        when(client.getPantry()).thenReturn(new Pantry(List.of(FLOUR)));
        var expected = new PantryIngredient("id-1", "Farine", new BigDecimal("250"), UnitValue.G);
        when(client.updateIngredient("id-1", new IngredientRequest("Farine", new BigDecimal("250"), UnitValue.G)))
                .thenReturn(expected);

        var result = tools.updatePantryIngredient("id-1", null, new BigDecimal("250"), null);

        assertThat(result).isEqualTo(expected);
    }

    @Test
    void updatesAllFields() {
        when(client.getPantry()).thenReturn(new Pantry(List.of(FLOUR)));
        var request = new IngredientRequest("Sucre", BigDecimal.ONE, UnitValue.KG);
        var expected = new PantryIngredient("id-1", "Sucre", BigDecimal.ONE, UnitValue.KG);
        when(client.updateIngredient("id-1", request)).thenReturn(expected);

        assertThat(tools.updatePantryIngredient("id-1", "Sucre", BigDecimal.ONE, "kg")).isEqualTo(expected);
    }

    @Test
    void rejectsUpdateWithoutAnyField() {
        assertThatThrownBy(() -> tools.updatePantryIngredient("id-1", null, null, null))
                .isInstanceOf(McpToolException.class)
                .hasMessageContaining("au moins un");

        verify(client, never()).updateIngredient(any(), any());
    }

    @Test
    void reportsUnknownIdOnUpdateWithoutCallingPut() {
        when(client.getPantry()).thenReturn(new Pantry(List.of(FLOUR)));

        assertThatThrownBy(() -> tools.updatePantryIngredient("unknown", "X", null, null))
                .isInstanceOf(McpToolException.class)
                .hasMessageContaining("introuvable")
                .hasMessageContaining("list_pantry_ingredients");

        verify(client, never()).updateIngredient(any(), any());
    }

    @Test
    void reportsBackNotFoundOnUpdateAsToolError() {
        when(client.getPantry()).thenReturn(new Pantry(List.of(FLOUR)));
        when(client.updateIngredient(any(), any())).thenThrow(status(HttpStatus.NOT_FOUND));
        when(translator.translate(any(), any())).thenReturn("Ingrédient introuvable, relistez le garde-manger.");

        assertThatThrownBy(() -> tools.updatePantryIngredient("id-1", "X", null, null))
                .isInstanceOf(McpToolException.class)
                .hasMessage("Ingrédient introuvable, relistez le garde-manger.");
    }

    @Test
    void reportsUnreachableBackOnUpdateAsToolError() {
        when(client.getPantry()).thenThrow(new IllegalStateException("connection refused"));
        when(translator.translate(any(), any())).thenReturn("Application injoignable.");

        assertThatThrownBy(() -> tools.updatePantryIngredient("id-1", "X", null, null))
                .isInstanceOf(McpToolException.class)
                .hasMessage("Application injoignable.");
    }

    @Test
    void deletesIngredient() {
        var confirmation = tools.deletePantryIngredient("id-1");

        verify(client).deleteIngredient("id-1");
        assertThat(confirmation).isNotBlank();
    }

    @Test
    void reportsUnknownIdOnDeleteAsToolError() {
        doThrow(status(HttpStatus.NOT_FOUND)).when(client).deleteIngredient("unknown");
        when(translator.translate(any(), any())).thenReturn("Ingrédient introuvable, relistez le garde-manger.");

        assertThatThrownBy(() -> tools.deletePantryIngredient("unknown"))
                .isInstanceOf(McpToolException.class)
                .hasMessage("Ingrédient introuvable, relistez le garde-manger.");
    }

    @Test
    void rejectsUnknownUnitWithValidUnitsAndWithoutCallingBackEnd() {
        assertThatThrownBy(() -> tools.addPantryIngredient("Farine", BigDecimal.ONE, "pinch"))
                .isInstanceOf(McpToolException.class)
                .hasMessageContaining("g, kg, ml, l, tsp, tbsp, unit");
        verifyNoInteractions(client);
    }

    @Test
    void rejectsMissingUnitAsToolErrorWithoutCallingBackEnd() {
        assertThatThrownBy(() -> tools.addPantryIngredient("Farine", BigDecimal.ONE, null))
                .isInstanceOf(McpToolException.class)
                .hasMessageContaining("g, kg, ml, l, tsp, tbsp, unit");
        verifyNoInteractions(client);
    }
}
