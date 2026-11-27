package com.gremlinkitchen.backend.controller;

import static com.gremlinkitchen.backend.contract.ContractSchemas.EXAMPLES_DIR;
import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.BDDMockito.given;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.math.BigDecimal;
import java.util.List;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;
import org.springframework.test.web.servlet.ResultMatcher;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.node.ObjectNode;
import com.gremlinkitchen.backend.contract.ContractSchemas;
import com.gremlinkitchen.backend.errors.GenerationError;
import com.gremlinkitchen.backend.model.GenerationOutcome;
import com.gremlinkitchen.backend.model.RawRecipe;
import com.gremlinkitchen.backend.model.RecipeIngredient;
import com.gremlinkitchen.backend.service.GenerationService;

/**
 * Verifies that {@link GenerationController}'s real HTTP bodies validate against the frozen
 * contract's schemas (contract/openapi.yaml v1.0.0, {@code GenerateRecipesResponse}/{@code
 * ApiError}), reusing the same schema helpers as {@link
 * com.gremlinkitchen.backend.contract.ContractExamplesTest} (DRY): T022b, part (c).
 */
@WebMvcTest(GenerationController.class)
class GenerationControllerContractTest {

    private static final ObjectMapper JSON_MAPPER = new ObjectMapper();

    @Autowired
    private MockMvc mockMvc;

    @MockitoBean
    private GenerationService generationService;

    @Test
    void successBodyValidatesAgainstGenerateRecipesResponseSchema() throws Exception {
        RawRecipe recipe = new RawRecipe(
                "Omelette", 2, 5, 5,
                List.of(new RecipeIngredient("œuf", BigDecimal.TEN, "unit")),
                List.of("Battre les œufs.", "Cuire."));
        given(generationService.generate(any())).willReturn(new GenerationOutcome.Success(List.of(recipe)));

        assertBodyValidatesAgainstSchema(status().isOk(), "GenerateRecipesResponse");
    }

    @Test
    void successBodyWithNoticesValidatesAgainstGenerateRecipesResponseSchema() throws Exception {
        List<String> notices = List.of(
                "Ingrédient du garde-manger ignoré car il correspond à l'allergène déclaré « lactose » : crème.",
                "Les synonymes de l'allergène « kiwi » ne sont pas couverts : seul son nom exact est contrôlé.");
        given(generationService.generate(any())).willReturn(new GenerationOutcome.Success(List.of(omelette()), notices));

        JsonNode body = assertBodyValidatesAgainstSchema(status().isOk(), "GenerateRecipesResponse");

        assertThat(body.get("notices")).hasSize(2);
        assertThat(body.get("notices").get(0).asText()).isEqualTo(notices.get(0));
        assertThat(body.get("notices").get(1).asText()).isEqualTo(notices.get(1));
    }

    @Test
    void successBodyWithoutNoticeOmitsTheNoticesFieldLikeVersion100() throws Exception {
        given(generationService.generate(any())).willReturn(new GenerationOutcome.Success(List.of(omelette()), List.of()));

        JsonNode body = assertBodyValidatesAgainstSchema(status().isOk(), "GenerateRecipesResponse");

        assertThat(body.has("notices")).isFalse();
        assertThat(body.size()).isEqualTo(1);
    }

    /**
     * Feature 016 (CT10, D10): a request whose rejected recipes were repaired by the corrector yields a plain
     * success outcome (recipes only, no notice): the body keeps the 1.1.0 shape, with no correction field.
     */
    @Test
    void successBodyAfterACorrectionHasNoNoticeNorCorrectionFieldAndValidatesAgainstTheSchema() throws Exception {
        RawRecipe correctedRecipe = new RawRecipe(
                "Riz sans crème", 2, 5, 5,
                List.of(new RecipeIngredient("riz", BigDecimal.TEN, "unit")),
                List.of("Cuire le riz."));
        given(generationService.generate(any())).willReturn(new GenerationOutcome.Success(List.of(omelette(), correctedRecipe)));

        JsonNode body = assertBodyValidatesAgainstSchema(status().isOk(), "GenerateRecipesResponse");

        assertThat(body.fieldNames()).toIterable().containsExactly("recipes");
        assertThat(body.get("recipes")).hasSize(2);
        body.get("recipes").forEach(recipe -> assertThat(recipe.fieldNames()).toIterable()
                .containsExactlyInAnyOrder("title", "servings", "prepTimeMinutes", "cookTimeMinutes", "ingredients", "steps"));
    }

    @Test
    void allergenGenerationImpossibleBodyValidatesAgainstApiErrorSchema() throws Exception {
        given(generationService.generate(any())).willReturn(new GenerationOutcome.Failure(
                GenerationError.GENERATION_IMPOSSIBLE, GenerationError.GENERATION_IMPOSSIBLE.defaultMessage()));

        JsonNode body = assertBodyValidatesAgainstSchema(status().isUnprocessableEntity(), "ApiError");

        assertThat(body.get("code").asText()).isEqualTo("GENERATION_IMPOSSIBLE");
        assertThat(body.has("notices")).isFalse();
    }

    @Test
    void generationImpossibleBodyValidatesAgainstApiErrorSchema() throws Exception {
        given(generationService.generate(any())).willReturn(new GenerationOutcome.Failure(
                GenerationError.GENERATION_IMPOSSIBLE, GenerationError.GENERATION_IMPOSSIBLE.defaultMessage()));

        assertBodyValidatesAgainstSchema(status().isUnprocessableEntity(), "ApiError");
    }

    @Test
    void modelResponseInvalidBodyValidatesAgainstApiErrorSchema() throws Exception {
        given(generationService.generate(any())).willReturn(new GenerationOutcome.Failure(
                GenerationError.MODEL_RESPONSE_INVALID, GenerationError.MODEL_RESPONSE_INVALID.defaultMessage()));

        assertBodyValidatesAgainstSchema(status().isBadGateway(), "ApiError");
    }

    @Test
    void serviceUnavailableBodyValidatesAgainstApiErrorSchema() throws Exception {
        given(generationService.generate(any())).willReturn(new GenerationOutcome.Failure(
                GenerationError.SERVICE_UNAVAILABLE, GenerationError.SERVICE_UNAVAILABLE.defaultMessage()));

        assertBodyValidatesAgainstSchema(status().isServiceUnavailable(), "ApiError");
    }

    /**
     * Same recipes as {@code contract/examples/valid/generate-response-multiple-recipes.json}
     * (reused in place, never copied): a success response without any craving notice must still
     * serialize exactly as before this field existed, with no {@code notices} key at all. The
     * example's {@code difficulty} field is dropped before comparison: {@link RawRecipe} never
     * modeled it (a pre-existing fact, out of this phase's scope).
     */
    @Test
    void successBodyWithoutNoticesMatchesTheMultipleRecipesExampleByteForByte() throws Exception {
        JsonNode exampleBody = JSON_MAPPER.readTree(EXAMPLES_DIR.resolve("valid/generate-response-multiple-recipes.json").toFile());
        List<RawRecipe> recipes = JSON_MAPPER.convertValue(
                exampleBody.get("recipes"),
                JSON_MAPPER.getTypeFactory().constructCollectionType(List.class, RawRecipe.class));
        JsonNode expectedBody = withoutUnmodeledDifficultyField(exampleBody);
        given(generationService.generate(any())).willReturn(new GenerationOutcome.Success(recipes));

        MvcResult result = mockMvc.perform(post("/api/recipes/generate"))
                .andExpect(status().isOk())
                .andReturn();
        JsonNode actualBody = JSON_MAPPER.readTree(result.getResponse().getContentAsString());

        assertThat(actualBody).isEqualTo(expectedBody);
        assertThat(actualBody.has("notices")).isFalse();
    }

    private JsonNode withoutUnmodeledDifficultyField(JsonNode exampleBody) {
        JsonNode copy = exampleBody.deepCopy();
        copy.get("recipes").forEach(recipe -> ((ObjectNode) recipe).remove("difficulty"));
        return copy;
    }

    private static RawRecipe omelette() {
        return new RawRecipe(
                "Omelette", 2, 5, 5,
                List.of(new RecipeIngredient("œuf", BigDecimal.TEN, "unit")),
                List.of("Battre les œufs.", "Cuire."));
    }

    private JsonNode assertBodyValidatesAgainstSchema(ResultMatcher expectedStatus, String schemaName) throws Exception {
        MvcResult result = mockMvc.perform(post("/api/recipes/generate"))
                .andExpect(expectedStatus)
                .andReturn();

        JsonNode body = JSON_MAPPER.readTree(result.getResponse().getContentAsString());
        JsonNode components = ContractSchemas.readOpenApiComponents();
        assertThat(ContractSchemas.schemaFor(schemaName, components).validate(body))
                .as("response body must validate against %s", schemaName)
                .isEmpty();
        return body;
    }
}
