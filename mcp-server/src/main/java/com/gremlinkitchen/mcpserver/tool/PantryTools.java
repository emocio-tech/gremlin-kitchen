package com.gremlinkitchen.mcpserver.tool;

import java.math.BigDecimal;
import java.util.List;
import java.util.function.Supplier;

import org.springframework.ai.mcp.annotation.McpTool;
import org.springframework.ai.mcp.annotation.McpToolParam;

import com.gremlinkitchen.mcpserver.client.ApiErrorTranslator;
import com.gremlinkitchen.mcpserver.client.GremlinKitchenApiClient;
import com.gremlinkitchen.mcpserver.dto.IngredientRequest;
import com.gremlinkitchen.mcpserver.dto.PantryIngredient;
import com.gremlinkitchen.mcpserver.dto.UnitValue;

/** MCP tools managing the pantry; all business rules are enforced by the back end. */
public class PantryTools {

    private static final String UNITS_HELP = "Unités valides : g, kg, ml, l, tsp, tbsp, unit.";

    private final GremlinKitchenApiClient client;
    private final ApiErrorTranslator translator;

    public PantryTools(GremlinKitchenApiClient client, ApiErrorTranslator translator) {
        this.client = client;
        this.translator = translator;
    }

    @McpTool(name = "list_pantry_ingredients",
            description = "Liste les ingrédients du garde-manger de l'utilisateur (id, nom, quantité, unité). "
                    + "La liste peut être vide.")
    public List<PantryIngredient> listPantryIngredients() {
        return call(() -> client.getPantry().ingredients());
    }

    @McpTool(name = "add_pantry_ingredient",
            description = "Ajoute un ingrédient au garde-manger. Renvoie l'ingrédient créé avec son id. "
                    + "La quantité doit être strictement positive. " + UNITS_HELP)
    public PantryIngredient addPantryIngredient(
            @McpToolParam(description = "Nom de l'ingrédient", required = true) String name,
            @McpToolParam(description = "Quantité, strictement positive", required = true) BigDecimal quantity,
            @McpToolParam(description = UNITS_HELP, required = true) String unit) {
        return call(() -> client.addIngredient(new IngredientRequest(name, quantity, parseUnit(unit))));
    }

    @McpTool(name = "update_pantry_ingredient",
            description = "Modifie un ingrédient du garde-manger désigné par son id (voir list_pantry_ingredients). "
                    + "Fournir au moins un champ parmi name, quantity, unit ; les champs omis restent inchangés. "
                    + UNITS_HELP)
    public PantryIngredient updatePantryIngredient(
            @McpToolParam(description = "Id de l'ingrédient à modifier", required = true) String id,
            @McpToolParam(description = "Nouveau nom (optionnel)", required = false) String name,
            @McpToolParam(description = "Nouvelle quantité, strictement positive (optionnelle)", required = false)
            BigDecimal quantity,
            @McpToolParam(description = "Nouvelle unité (optionnelle). " + UNITS_HELP, required = false)
            String unit) {
        if (name == null && quantity == null && unit == null) {
            throw new McpToolException("Précisez au moins un champ à modifier parmi name, quantity et unit.");
        }
        return call(() -> {
            PantryIngredient current = client.getPantry().ingredients().stream()
                    .filter(ingredient -> ingredient.id().equals(id))
                    .findFirst()
                    .orElseThrow(() -> new McpToolException("Ingrédient introuvable (id " + id
                            + "). Relistez le garde-manger avec list_pantry_ingredients pour obtenir les ids à jour."));
            return client.updateIngredient(id, new IngredientRequest(
                    name != null ? name : current.name(),
                    quantity != null ? quantity : current.quantity(),
                    unit != null ? parseUnit(unit) : current.unit()));
        });
    }

    @McpTool(name = "delete_pantry_ingredient",
            description = "Supprime un ingrédient du garde-manger désigné par son id (voir list_pantry_ingredients).")
    public String deletePantryIngredient(
            @McpToolParam(description = "Id de l'ingrédient à supprimer", required = true) String id) {
        call(() -> {
            client.deleteIngredient(id);
            return null;
        });
        return "Ingrédient supprimé du garde-manger (id " + id + ").";
    }

    /** The tool schema exposes the unit as plain text so that the lowercase contract values are accepted. */
    private static UnitValue parseUnit(String unit) {
        try {
            return UnitValue.fromContractValue(unit.strip());
        } catch (IllegalArgumentException e) {
            throw new McpToolException("Unité « " + unit + " » invalide. " + UNITS_HELP);
        }
    }

    private <T> T call(Supplier<T> backCall) {
        try {
            return backCall.get();
        } catch (McpToolException e) {
            throw e;
        } catch (RuntimeException e) {
            throw new McpToolException(translator.translate(e));
        }
    }
}
