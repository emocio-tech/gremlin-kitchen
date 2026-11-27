package com.gremlinkitchen.backend.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.BDDMockito.given;
import static org.mockito.Mockito.mock;

import java.io.StringReader;
import java.math.BigDecimal;
import java.util.Arrays;
import java.util.List;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.springframework.boot.test.system.CapturedOutput;
import org.springframework.boot.test.system.OutputCaptureExtension;

import com.gremlinkitchen.backend.dto.IngredientResponse;
import com.gremlinkitchen.backend.dto.PantryResponse;
import com.gremlinkitchen.backend.dto.ProfileDto;
import com.gremlinkitchen.backend.errors.ProviderErrorCause;
import com.gremlinkitchen.backend.model.RawCorrectionResult;
import com.gremlinkitchen.backend.model.RawGenerationResult;
import com.gremlinkitchen.backend.model.RawRecipe;
import com.gremlinkitchen.backend.model.RecipeIngredient;
import com.gremlinkitchen.backend.model.Unit;

/**
 * What {@link GenerationService} logs about the corrector (feature 016, CT11, D14): one line per request where
 * the corrector is called, never any recipe content or craving.
 */
@ExtendWith(OutputCaptureExtension.class)
class GenerationServiceCorrectorLoggingTest {

    private static final String TABLE = """
            [lactose]
            alias: lactose
            term: crème
            """;
    private static final String CORRECTOR_MODEL = "test-corrector-model-x1";
    private static final String CRAVING = "zorglub-craving-4711";
    private static final String VALID_TITLE = "zorglub-title-valide";
    private static final String MISSING_INGREDIENT = "zorglub-ingredient-absent";
    private static final String STEP = "zorglub-step-cuire";
    private static final String TECHNICAL_DETAIL = "connection refused by proxy";

    private final PantryReader pantryReader = mock(PantryReader.class);
    private final RecipeGenerator recipeGenerator = mock(RecipeGenerator.class);
    private final RecipeCorrector recipeCorrector = mock(RecipeCorrector.class);
    private final ProviderKeyValidator keyValidator = mock(ProviderKeyValidator.class);
    private final ProfileService profileService = mock(ProfileService.class);
    private final GenerationProperties properties = new GenerationProperties(null, null, null, null, null, null, CORRECTOR_MODEL);

    private final GenerationService service = new GenerationService(
            pantryReader, recipeGenerator, new RecipeResponseValidator(), new PantryConsistencyChecker(properties),
            keyValidator, properties, profileService,
            new AllergenGuard(new AllergenMatcher(AllergenTable.parse(new StringReader(TABLE)))), recipeCorrector);

    private static RawRecipe recipe(String title, String... ingredientNames) {
        return new RawRecipe(title, 2, 5, 5,
                Arrays.stream(ingredientNames).map(name -> new RecipeIngredient(name, BigDecimal.ONE, "unit")).toList(),
                List.of(STEP));
    }

    /** Pantry "riz", "crème"; allergen lactose; generator returns 1 valid recipe, 1 missing-ingredient and 1 allergen rejection. */
    private void givenOneValidAndTwoRejectedRecipes() {
        given(keyValidator.isKeyAvailable()).willReturn(true);
        given(profileService.readProfile()).willReturn(new ProfileDto(List.of("lactose")));
        given(pantryReader.read()).willReturn(new PantryResponse(List.of(
                new IngredientResponse("id-riz", "riz", BigDecimal.valueOf(100), Unit.UNIT),
                new IngredientResponse("id-creme", "crème", BigDecimal.valueOf(100), Unit.UNIT))));
        given(recipeGenerator.generate(any(), any())).willReturn(new RawGenerationResult.Success(List.of(
                recipe(VALID_TITLE, "riz"),
                recipe("zorglub-title-absent", "riz", MISSING_INGREDIENT),
                recipe("zorglub-title-piege", "riz", "crème"))));
    }

    private static List<String> correctorLines(CapturedOutput output) {
        return output.getAll().lines().filter(line -> line.toLowerCase().contains("corrector")).toList();
    }

    private static void assertNoRecipeContentNorCraving(CapturedOutput output) {
        assertThat(output.getAll())
                .doesNotContain("zorglub")
                .doesNotContain(CRAVING);
    }

    @Test
    void logsOneInfoLineWithModelCountsAndReasonsWhenTheCorrectorSucceeds(CapturedOutput output) {
        givenOneValidAndTwoRejectedRecipes();
        given(recipeCorrector.correct(any(), any(), any())).willReturn(new RawCorrectionResult.Success(List.of(recipe("fixed", "riz"))));

        service.generate(CRAVING);

        assertThat(correctorLines(output)).singleElement().satisfies(line -> assertThat(line)
                .contains("INFO")
                .contains(CORRECTOR_MODEL)
                .contains("2 recipe(s) sent")
                .contains("MISSING_INGREDIENT")
                .contains("ALLERGEN")
                .contains("1 recipe(s) recovered"));
        assertNoRecipeContentNorCraving(output);
    }

    @Test
    void logsOneWarnLineWithTheTechnicalCauseWhenTheCorrectorFails(CapturedOutput output) {
        givenOneValidAndTwoRejectedRecipes();
        given(recipeCorrector.correct(any(), any(), any()))
                .willReturn(new RawCorrectionResult.Failure(ProviderErrorCause.TIMEOUT, TECHNICAL_DETAIL));

        service.generate(CRAVING);

        assertThat(correctorLines(output)).singleElement().satisfies(line -> assertThat(line)
                .contains("WARN")
                .contains(CORRECTOR_MODEL)
                .contains("2 recipe(s) sent")
                .contains("MISSING_INGREDIENT")
                .contains("ALLERGEN")
                .contains("TIMEOUT")
                .contains(TECHNICAL_DETAIL));
        assertNoRecipeContentNorCraving(output);
    }

    @Test
    void logsNothingAboutTheCorrectorWhenItIsNotCalled(CapturedOutput output) {
        given(keyValidator.isKeyAvailable()).willReturn(true);
        given(profileService.readProfile()).willReturn(new ProfileDto(List.of()));
        given(pantryReader.read()).willReturn(new PantryResponse(List.of(
                new IngredientResponse("id-riz", "riz", BigDecimal.valueOf(100), Unit.UNIT))));
        given(recipeGenerator.generate(any(), any())).willReturn(new RawGenerationResult.Success(List.of(recipe(VALID_TITLE, "riz"))));

        service.generate(CRAVING);

        assertThat(correctorLines(output)).isEmpty();
        assertNoRecipeContentNorCraving(output);
    }
}
