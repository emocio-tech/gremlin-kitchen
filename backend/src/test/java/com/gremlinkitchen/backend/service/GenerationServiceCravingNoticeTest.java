package com.gremlinkitchen.backend.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.BDDMockito.given;
import static org.mockito.Mockito.lenient;

import java.math.BigDecimal;
import java.util.List;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import com.gremlinkitchen.backend.dto.IngredientResponse;
import com.gremlinkitchen.backend.dto.PantryResponse;
import com.gremlinkitchen.backend.dto.ProfileDto;
import com.gremlinkitchen.backend.model.GenerationOutcome;
import com.gremlinkitchen.backend.model.RawGenerationResult;
import com.gremlinkitchen.backend.model.RawRecipe;
import com.gremlinkitchen.backend.model.RecipeIngredient;
import com.gremlinkitchen.backend.model.Unit;

/**
 * Tests of {@link GenerationService}'s craving-missing-ingredient notice (feature 015, User Story 1):
 * a confirmed-absent ingredient name reported by the model through
 * {@link RawGenerationResult.Success#unavailableCravingIngredients()} becomes a user-facing notice,
 * only after re-verification against the real pantry (never trusting the model's raw claim).
 * {@link RecipeGenerator} and {@link PantryReader} are mocks: no real LLM is ever called.
 */
@ExtendWith(MockitoExtension.class)
class GenerationServiceCravingNoticeTest {

    @Mock
    private PantryReader pantryReader;

    @Mock
    private RecipeGenerator recipeGenerator;

    @Mock
    private ProviderKeyValidator keyValidator;

    @Mock
    private ProfileService profileService;

    private final RecipeResponseValidator responseValidator = new RecipeResponseValidator();
    private final GenerationProperties properties = new GenerationProperties(null, null, null, null, null, null, null);
    private final PantryConsistencyChecker consistencyChecker = new PantryConsistencyChecker(properties);
    private final AllergenGuard allergenGuard = new AllergenGuard(new AllergenMatcher(AllergenTable.fromClasspath("allergen-table.txt")));

    @BeforeEach
    void declareNoAllergen() {
        lenient().when(profileService.readProfile()).thenReturn(new ProfileDto(List.of()));
    }

    private GenerationService newService() {
        return new GenerationService(pantryReader, recipeGenerator, responseValidator, consistencyChecker, keyValidator, properties,
                profileService, allergenGuard, CorrectorStubs.recoveringNothing());
    }

    private static PantryResponse pantryWithEgg() {
        return new PantryResponse(List.of(new IngredientResponse("1", "œuf", BigDecimal.TEN, Unit.UNIT)));
    }

    private static PantryResponse pantryWithEggSpelledWithoutTheLigature() {
        return new PantryResponse(List.of(new IngredientResponse("1", "Oeuf", BigDecimal.TEN, Unit.UNIT)));
    }

    private static RawRecipe recipeUsingEggs(int quantity) {
        return new RawRecipe(
                "Omelette", 2, 5, 5,
                List.of(new RecipeIngredient("œuf", BigDecimal.valueOf(quantity), "unit")),
                List.of("Battre les œufs.", "Cuire."));
    }

    private static PantryResponse pantryWithSpinach() {
        return new PantryResponse(List.of(new IngredientResponse("1", "Épinard", BigDecimal.TEN, Unit.UNIT)));
    }

    private static RawRecipe recipeUsingSpinach(int quantity) {
        return new RawRecipe(
                "Quiche aux épinards", 2, 5, 5,
                List.of(new RecipeIngredient("Épinard", BigDecimal.valueOf(quantity), "unit")),
                List.of("Laver les épinards.", "Cuire."));
    }

    private void givenReadyPantryAndKey() {
        given(pantryReader.read()).willReturn(pantryWithEgg());
        given(keyValidator.isKeyAvailable()).willReturn(true);
    }

    private void givenGeneratorReports(List<String> unavailableCravingIngredients) {
        given(recipeGenerator.generate(any(), any()))
                .willReturn(new RawGenerationResult.Success(List.of(recipeUsingEggs(2)), unavailableCravingIngredients));
    }

    @Test
    void aConfirmedAbsentIngredientProducesTheExactNotice() {
        givenReadyPantryAndKey();
        givenGeneratorReports(List.of("poulet"));

        GenerationOutcome outcome = newService().generate("un gâteau au poulet");

        assertThat(((GenerationOutcome.Success) outcome).notices()).containsExactly(
                "L'ingrédient « poulet » mentionné dans votre envie n'est pas disponible dans votre garde-manger.");
    }

    @Test
    void twoNamesDifferingOnlyByCaseAccentsOrPluralProduceOneNotice() {
        givenReadyPantryAndKey();
        givenGeneratorReports(List.of("Épinards", "epinard"));

        GenerationOutcome outcome = newService().generate("un gâteau aux épinards");

        assertThat(((GenerationOutcome.Success) outcome).notices()).hasSize(1);
    }

    @Test
    void aNameOverOneHundredCodePointsIsIgnored() {
        givenReadyPantryAndKey();
        givenGeneratorReports(List.of("a".repeat(101)));

        GenerationOutcome outcome = newService().generate("un gâteau");

        assertThat(((GenerationOutcome.Success) outcome).notices()).isEmpty();
    }

    @Test
    void moreThanFiveDistinctAbsentNamesAreTruncatedToFive() {
        givenReadyPantryAndKey();
        givenGeneratorReports(List.of("poulet", "boeuf", "porc", "canard", "lapin", "chevreuil"));

        GenerationOutcome outcome = newService().generate("un plat de viande");

        assertThat(((GenerationOutcome.Success) outcome).notices()).hasSize(5);
    }

    @Test
    void aNameReallyPresentInThePantryNeverBecomesANotice() {
        givenReadyPantryAndKey();
        givenGeneratorReports(List.of("œuf"));

        GenerationOutcome outcome = newService().generate("une omelette aux œufs");

        assertThat(((GenerationOutcome.Success) outcome).notices()).isEmpty();
    }

    @Test
    void aNameReallyPresentInThePantryUnderAnUnligaturedSpellingNeverBecomesANotice() {
        given(pantryReader.read()).willReturn(pantryWithEggSpelledWithoutTheLigature());
        given(keyValidator.isKeyAvailable()).willReturn(true);
        givenGeneratorReports(List.of("œufs"));

        GenerationOutcome outcome = newService().generate("une omelette aux œufs");

        assertThat(((GenerationOutcome.Success) outcome).notices()).isEmpty();
    }

    @Test
    void withoutACravingReportedNamesAreIgnoredEvenIfTheModelSendsSome() {
        givenReadyPantryAndKey();
        givenGeneratorReports(List.of("poulet"));

        GenerationOutcome outcome = newService().generate(null);

        assertThat(((GenerationOutcome.Success) outcome).notices()).isEmpty();
    }

    @Test
    void aVagueCravingWithNoReportedNameProducesNoNotice() {
        givenReadyPantryAndKey();
        givenGeneratorReports(List.of());

        GenerationOutcome outcome = newService().generate("quelque chose de réconfortant");

        assertThat(((GenerationOutcome.Success) outcome).notices()).isEmpty();
    }

    @Test
    void aNameMatchingAPantryIngredientUnderAnotherCaseAccentOrPluralNeverBecomesANotice() {
        given(pantryReader.read()).willReturn(pantryWithSpinach());
        given(keyValidator.isKeyAvailable()).willReturn(true);
        given(recipeGenerator.generate(any(), any()))
                .willReturn(new RawGenerationResult.Success(List.of(recipeUsingSpinach(2)), List.of("epinards")));

        GenerationOutcome outcome = newService().generate("un plat aux épinards");

        assertThat(((GenerationOutcome.Success) outcome).notices()).isEmpty();
    }

    @Test
    void aGenerationImpossibleOutcomeNeverCarriesAnyNotice() {
        givenReadyPantryAndKey();
        given(recipeGenerator.generate(any(), any()))
                .willReturn(new RawGenerationResult.Success(List.of(recipeUsingEggs(999)), List.of("poulet")));

        GenerationOutcome outcome = newService().generate("un gâteau au poulet");

        assertThat(outcome).isInstanceOf(GenerationOutcome.Failure.class);
        assertThat(((GenerationOutcome.Failure) outcome).error())
                .isEqualTo(com.gremlinkitchen.backend.errors.GenerationError.GENERATION_IMPOSSIBLE);
    }

    @Test
    void aToleratedBaseIngredientReportedAbsentNeverBecomesANotice() {
        givenReadyPantryAndKey();
        givenGeneratorReports(List.of("sel", "Eau"));

        GenerationOutcome outcome = newService().generate("une omelette salée");

        assertThat(((GenerationOutcome.Success) outcome).notices()).isEmpty();
    }

    @Test
    void blankReportedNamesAreDropped() {
        givenReadyPantryAndKey();
        givenGeneratorReports(List.of("", "   ", "	"));

        GenerationOutcome outcome = newService().generate("un gâteau");

        assertThat(((GenerationOutcome.Success) outcome).notices()).isEmpty();
    }

    @Test
    void theNoticeUsesTheStrippedName() {
        givenReadyPantryAndKey();
        givenGeneratorReports(List.of("  poulet  "));

        GenerationOutcome outcome = newService().generate("un gâteau au poulet");

        assertThat(((GenerationOutcome.Success) outcome).notices()).containsExactly(
                "L'ingrédient « poulet » mentionné dans votre envie n'est pas disponible dans votre garde-manger.");
    }
}
