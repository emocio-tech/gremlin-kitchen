package com.gremlinkitchen.backend.generation;

import static org.assertj.core.api.Assertions.assertThat;

import java.io.IOException;
import java.util.List;
import java.util.stream.Stream;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.MethodSource;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.gremlinkitchen.backend.contract.ContractSchemas;
import com.gremlinkitchen.backend.generation.model.RawRecipe;
import com.gremlinkitchen.backend.generation.model.RecipeValidationResult;

/**
 * Verifies that recipe generation stays conformant to the frozen contract (contract/openapi.yaml
 * v1.0.0), reusing contract/examples/manifest.json in place (never copied, FR-011 of the contract)
 * and the schema helpers already used by {@link com.gremlinkitchen.backend.contract.ContractExamplesTest}
 * (DRY): T022b.
 */
class ContractConformanceTest {

    private static final ObjectMapper JSON_MAPPER = new ObjectMapper();
    private static final RecipeResponseValidator VALIDATOR = new RecipeResponseValidator();

    // (a) a schema-valid GenerateRecipesResponse example's recipes are all structurally accepted.
    @Test
    void validGenerateResponseExampleRecipesAreAllAcceptedByTheStructuralValidator() throws IOException {
        List<RawRecipe> recipes = readRecipes("valid/generate-response-multiple-recipes.json");

        List<RecipeValidationResult> results = recipes.stream().map(VALIDATOR::validateStructure).toList();

        assertThat(results).allMatch(RecipeValidationResult::isAccepted);
        assertThat(VALIDATOR.isResponseGloballyInvalid(results)).isFalse();
    }

    // (b) every invalid GenerateRecipesResponse example is rejected by the structural validator too,
    // for the same kind of reason as its manifest violatedRule. "not-json.txt" cannot even be parsed
    // (not a deserialization target), and "recipe-wrong-type.json" exercises a JSON-level type
    // distinction (servings: 2.5) that Jackson coerces to an int by default once deserialized into a
    // Java object (DeserializationFeature.ACCEPT_FLOAT_AS_INT) — that distinction is only meaningful
    // at the JSON-schema level, already covered by ContractExamplesTest; both are intentionally
    // excluded here rather than silently mis-tested.
    private static final List<String> INVALID_GENERATE_RESPONSE_EXAMPLES = List.of(
            "invalid/recipe-missing-required-field.json",
            "invalid/recipe-empty-steps.json",
            "invalid/ingredient-quantity-negative.json",
            "invalid/ingredient-quantity-zero.json",
            "invalid/ingredient-unknown-unit.json");

    static Stream<String> invalidGenerateResponseExamples() {
        return INVALID_GENERATE_RESPONSE_EXAMPLES.stream();
    }

    @ParameterizedTest
    @MethodSource("invalidGenerateResponseExamples")
    void invalidGenerateResponseExampleIsRejectedByTheStructuralValidator(String file) throws IOException {
        List<RawRecipe> recipes = readRecipes(file);

        List<RecipeValidationResult> results = recipes.stream().map(VALIDATOR::validateStructure).toList();

        assertThat(VALIDATOR.isResponseGloballyInvalid(results))
                .as("%s should be rejected by RecipeResponseValidator", file)
                .isTrue();
    }

    private static List<RawRecipe> readRecipes(String exampleFile) throws IOException {
        JsonNode root = JSON_MAPPER.readTree(ContractSchemas.EXAMPLES_DIR.resolve(exampleFile).toFile());
        GenerateRecipesResponseExample response = JSON_MAPPER.treeToValue(root, GenerateRecipesResponseExample.class);
        return response.recipes();
    }

    private record GenerateRecipesResponseExample(List<RawRecipe> recipes) {
    }
}
