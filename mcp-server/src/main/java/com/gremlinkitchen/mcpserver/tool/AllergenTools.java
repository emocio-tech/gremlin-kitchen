package com.gremlinkitchen.mcpserver.tool;

import java.text.Normalizer;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.function.Supplier;
import java.util.regex.Pattern;

import org.springframework.ai.mcp.annotation.McpTool;
import org.springframework.ai.mcp.annotation.McpToolParam;

import com.gremlinkitchen.mcpserver.client.ApiErrorTranslator;
import com.gremlinkitchen.mcpserver.client.GremlinKitchenApiClient;
import com.gremlinkitchen.mcpserver.dto.Profile;

/** Outils MCP de gestion des allergènes ; le back reste maître de la normalisation et des limites. */
public class AllergenTools {

    private final GremlinKitchenApiClient client;
    private final ApiErrorTranslator translator;

    public AllergenTools(GremlinKitchenApiClient client, ApiErrorTranslator translator) {
        this.client = client;
        this.translator = translator;
    }

    @McpTool(name = "list_allergens",
            description = "Liste les allergènes déclarés dans le profil de l'utilisateur (liste vide si aucun).")
    public List<String> listAllergens() {
        return callBack(() -> client.getProfile().allergens());
    }

    @McpTool(name = "add_allergen",
            description = "Ajoute un allergène au profil en conservant ceux déjà déclarés. "
                    + "Aucune erreur si l'allergène est déjà déclaré. Renvoie la liste complète après ajout.")
    public List<String> addAllergen(
            @McpToolParam(description = "Nom de l'allergène à ajouter (texte non vide, ex. « arachide »)",
                    required = true) String allergen) {
        requireNotBlank(allergen);
        return callBack(() -> {
            List<String> current = client.getProfile().allergens();
            String wanted = AllergenComparison.key(allergen);
            if (current.stream().anyMatch(existing -> AllergenComparison.key(existing).equals(wanted))) {
                return current;
            }
            List<String> updated = new ArrayList<>(current);
            updated.add(allergen.strip());
            return client.updateProfile(new Profile(updated)).allergens();
        });
    }

    @McpTool(name = "remove_allergen",
            description = "Retire un allergène du profil sans toucher aux autres. "
                    + "Erreur si l'allergène n'est pas déclaré. Renvoie la liste complète après retrait.")
    public List<String> removeAllergen(
            @McpToolParam(description = "Nom de l'allergène à retirer (texte non vide, ex. « arachide »)",
                    required = true) String allergen) {
        requireNotBlank(allergen);
        return callBack(() -> {
            List<String> current = client.getProfile().allergens();
            String wanted = AllergenComparison.key(allergen);
            List<String> remaining = current.stream()
                    .filter(existing -> !AllergenComparison.key(existing).equals(wanted))
                    .toList();
            if (remaining.size() == current.size()) {
                throw new McpToolException("L'allergène « " + allergen.strip() + " » n'est pas déclaré dans le profil. "
                        + "Allergènes déclarés : " + (current.isEmpty() ? "aucun" : String.join(", ", current)) + ".");
            }
            return client.updateProfile(new Profile(remaining)).allergens();
        });
    }

    private static void requireNotBlank(String allergen) {
        if (allergen == null || allergen.isBlank()) {
            throw new McpToolException(
                    "Le nom de l'allergène est vide : indiquez un texte non vide, par exemple « arachide ».");
        }
    }

    private <T> T callBack(Supplier<T> call) {
        try {
            return call.get();
        } catch (McpToolException exception) {
            throw exception;
        } catch (RuntimeException exception) {
            throw new McpToolException(translator.translate(exception));
        }
    }

    /**
     * Copie minimale de la normalisation du back (casse, accents, pluriel, espaces), utilisée uniquement
     * pour comparer un nom saisi à la liste déjà normalisée par le back ; ce n'est pas une règle de validation.
     */
    private static final class AllergenComparison {

        private static final Pattern DIACRITICS = Pattern.compile("\\p{M}+");
        private static final Pattern NON_ALPHANUMERIC = Pattern.compile("[^a-z0-9]+");
        private static final int MIN_SINGULAR_LENGTH = 4;

        private AllergenComparison() {
        }

        static String key(String name) {
            String base = name.replace("œ", "oe").replace("Œ", "OE");
            String stripped = DIACRITICS.matcher(Normalizer.normalize(base, Normalizer.Form.NFD)).replaceAll("");
            String lower = stripped.toLowerCase(Locale.ROOT);
            List<String> tokens = new ArrayList<>();
            for (String token : NON_ALPHANUMERIC.split(lower)) {
                if (!token.isEmpty()) {
                    tokens.add(singular(token));
                }
            }
            return String.join(" ", tokens);
        }

        private static String singular(String token) {
            boolean plural = token.endsWith("s") || token.endsWith("x");
            return plural && token.length() - 1 >= MIN_SINGULAR_LENGTH
                    ? token.substring(0, token.length() - 1) : token;
        }
    }
}
