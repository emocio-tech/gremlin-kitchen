package com.gremlinkitchen.backend.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.BDDMockito.given;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;

import java.io.StringReader;
import java.math.BigDecimal;
import java.util.Arrays;
import java.util.List;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.mockito.BDDMockito;

import com.gremlinkitchen.backend.dto.IngredientResponse;
import com.gremlinkitchen.backend.dto.PantryResponse;
import com.gremlinkitchen.backend.dto.ProfileDto;
import com.gremlinkitchen.backend.errors.GenerationError;
import com.gremlinkitchen.backend.model.Craving;
import com.gremlinkitchen.backend.model.GenerationContext;
import com.gremlinkitchen.backend.model.GenerationOutcome;
import com.gremlinkitchen.backend.model.RawGenerationResult;
import com.gremlinkitchen.backend.model.RawRecipe;
import com.gremlinkitchen.backend.model.RecipeIngredient;
import com.gremlinkitchen.backend.model.Unit;

/** Rejet des allergènes dans l'orchestration (US1) : vrais validateurs, générateur/garde-manger/profil simulés. */
class GenerationServiceAllergenTest {

    private static final String TABLE = """
            [lactose]
            alias: lactose | lait
            term: lait | crème | beurre
            exclude: lait de coco
            """;

    private final PantryReader pantryReader = mock(PantryReader.class);
    private final RecipeGenerator recipeGenerator = mock(RecipeGenerator.class);
    private final ProviderKeyValidator keyValidator = mock(ProviderKeyValidator.class);
    private final ProfileService profileService = mock(ProfileService.class);
    private final GenerationProperties properties = new GenerationProperties(null, null, null, null, null, null, null);

    private final GenerationService service = new GenerationService(
            pantryReader, recipeGenerator, new RecipeResponseValidator(), new PantryConsistencyChecker(properties),
            keyValidator, properties, profileService,
            new AllergenGuard(new AllergenMatcher(AllergenTable.parse(new StringReader(TABLE)))),
                CorrectorStubs.recoveringNothing());

    @BeforeEach
    void setUp() {
        given(keyValidator.isKeyAvailable()).willReturn(true);
    }

    private static IngredientResponse pantryIngredient(String name) {
        return new IngredientResponse("id-" + name, name, BigDecimal.valueOf(100), Unit.UNIT);
    }

    private void givenPantry(String... names) {
        given(pantryReader.read()).willReturn(new PantryResponse(
                Arrays.stream(names).map(GenerationServiceAllergenTest::pantryIngredient).toList()));
    }

    private void givenAllergens(String... allergens) {
        given(profileService.readProfile()).willReturn(new ProfileDto(List.of((Object[]) allergens)));
    }

    private static RawRecipe recipe(String title, List<String> steps, String... ingredientNames) {
        return new RawRecipe(title, 2, 5, 5,
                Arrays.stream(ingredientNames).map(name -> new RecipeIngredient(name, BigDecimal.ONE, "unit")).toList(),
                steps);
    }

    private static RawRecipe recipe(String title, String... ingredientNames) {
        return recipe(title, List.of("Cuire."), ingredientNames);
    }

    private static RawGenerationResult.Success candidates(RawRecipe... recipes) {
        return new RawGenerationResult.Success(List.of(recipes));
    }

    private static List<RawRecipe> recipesOf(GenerationOutcome outcome) {
        assertThat(outcome).isInstanceOf(GenerationOutcome.Success.class);
        return ((GenerationOutcome.Success) outcome).recipes();
    }

    /** GENERATION_IMPOSSIBLE carries no dedicated notices field: lost allergen notices are appended to the message. */
    private static GenerationOutcome generationImpossible(String... notices) {
        String message = notices.length == 0
                ? GenerationError.GENERATION_IMPOSSIBLE.defaultMessage()
                : GenerationError.GENERATION_IMPOSSIBLE.defaultMessage() + " " + String.join(" ", notices);
        return new GenerationOutcome.Failure(GenerationError.GENERATION_IMPOSSIBLE, message);
    }

    @Test
    void doesNotReturnATrappedRecipeAmongHealthyOnes() {
        givenPantry("riz", "crème", "tomate");
        givenAllergens("lactose");
        RawRecipe healthy = recipe("Riz", "riz");
        given(recipeGenerator.generate(any(), any())).willReturn(candidates(recipe("Piège", "riz", "crème"), healthy));

        assertThat(recipesOf(service.generate(null))).containsExactly(healthy);
    }

    @Test
    void rejectsTrappedRecipesBeforeTheLimitSoTheyDoNotTakeAHealthyRecipesPlace() {
        givenPantry("riz", "tomate", "crème");
        givenAllergens("lactose");
        RawRecipe healthy1 = recipe("Riz", "riz");
        RawRecipe healthy2 = recipe("Tomate", "tomate");
        RawRecipe healthy3 = recipe("Mixte", "riz", "tomate");
        given(recipeGenerator.generate(any(), any())).willReturn(candidates(
                recipe("Piège 1", "riz", "beurre"), recipe("Piège 2", "tomate", "lait"),
                recipe("Piège 3", "riz", "crème"), healthy1, healthy2, healthy3));

        assertThat(recipesOf(service.generate(null))).containsExactly(healthy1, healthy2, healthy3);
    }

    @Test
    void returnsGenerationImpossibleWithoutCallingTheModelWhenTheFilteredPantryIsEmpty() {
        givenPantry("crème", "beurre");
        givenAllergens("lactose");

        assertThat(service.generate(null)).isEqualTo(generationImpossible(
                "Ingrédients du garde-manger ignorés car ils correspondent à l'allergène déclaré « lactose » : crème, beurre."));
        verifyNoInteractions(recipeGenerator);
    }

    @Test
    void retriesUpToTheLimitThenReturnsGenerationImpossibleWhenEveryRecipeIsAlwaysRejected() {
        // Spec 014 (US1): an all-rejected attempt now triggers the catch-up loop (corrective feedback)
        // instead of failing immediately; GENERATION_IMPOSSIBLE is only returned once attempts are exhausted.
        givenPantry("riz", "crème");
        givenAllergens("lactose");
        given(recipeGenerator.generate(any(), any())).willReturn(candidates(recipe("Piège", "riz", "crème")));

        assertThat(service.generate(null)).isEqualTo(generationImpossible(
                "Ingrédient du garde-manger ignoré car il correspond à l'allergène déclaré « lactose » : crème."));
        verify(recipeGenerator, times(properties.maxAttempts())).generate(any(), any());
    }

    @Test
    void behavesAsBeforeWithoutDeclaredAllergen() {
        givenPantry("riz", "crème");
        givenAllergens();
        RawRecipe withCream = recipe("Crème", "riz", "crème");
        given(recipeGenerator.generate(any(), any())).willReturn(candidates(withCream));

        assertThat(recipesOf(service.generate(null))).containsExactly(withCream);
        ArgumentCaptor<PantryResponse> pantry = ArgumentCaptor.forClass(PantryResponse.class);
        verify(recipeGenerator).generate(pantry.capture(), eq(new GenerationContext(List.of(), Craving.none())));
        assertThat(pantry.getValue().ingredients()).extracting(IngredientResponse::name).containsExactly("riz", "crème");
    }

    @Test
    void sendsTheFilteredPantryAndTheContextToTheGenerator() {
        givenPantry("riz", "crème");
        givenAllergens("lactose");
        given(recipeGenerator.generate(any(), any())).willReturn(candidates(recipe("Riz", "riz")));

        service.generate(null);

        ArgumentCaptor<PantryResponse> pantry = ArgumentCaptor.forClass(PantryResponse.class);
        verify(recipeGenerator).generate(pantry.capture(), eq(new GenerationContext(List.of("lactose"), Craving.none())));
        assertThat(pantry.getValue().ingredients()).extracting(IngredientResponse::name).containsExactly("riz");
    }

    @Test
    void takesAnUpdatedProfileIntoAccountOnTheNextGeneration() {
        givenPantry("riz", "crème");
        RawRecipe withCream = recipe("Crème", "riz", "crème");
        given(recipeGenerator.generate(any(), any())).willReturn(candidates(withCream));
        given(profileService.readProfile())
                .willReturn(new ProfileDto(List.of()))
                .willReturn(new ProfileDto(List.of("lactose")));

        assertThat(recipesOf(service.generate(null))).containsExactly(withCream);
        assertThat(service.generate(null)).isEqualTo(generationImpossible(
                "Ingrédient du garde-manger ignoré car il correspond à l'allergène déclaré « lactose » : crème."));
    }

    @Test
    void rejectsARecipeUsingAnAllergenIngredientOfThePantryThatWasDiscarded() {
        givenPantry("riz", "crème");
        givenAllergens("lactose");
        RawRecipe healthy = recipe("Riz", "riz");
        given(recipeGenerator.generate(any(), any())).willReturn(candidates(recipe("Crème", "crème"), healthy));

        assertThat(recipesOf(service.generate(null))).containsExactly(healthy);
    }

    // ---- Avis de génération (US5) ----

    private static List<String> noticesOf(GenerationOutcome outcome) {
        assertThat(outcome).isInstanceOf(GenerationOutcome.Success.class);
        return ((GenerationOutcome.Success) outcome).notices();
    }

    @Test
    void returnsANoticeForEachPantryIngredientIgnoredBecauseOfAnAllergen() {
        givenPantry("riz", "crème");
        givenAllergens("lactose");
        given(recipeGenerator.generate(any(), any())).willReturn(candidates(recipe("Riz", "riz")));

        assertThat(noticesOf(service.generate(null))).containsExactly(
                "Ingrédient du garde-manger ignoré car il correspond à l'allergène déclaré « lactose » : crème.");
    }

    @Test
    void returnsANoticeForAnAllergenOutsideTheTable() {
        givenPantry("riz", "tomate");
        givenAllergens("kiwi");
        given(recipeGenerator.generate(any(), any())).willReturn(candidates(recipe("Riz", "riz")));

        assertThat(noticesOf(service.generate(null))).containsExactly(
                "Les synonymes de l'allergène « kiwi » ne sont pas couverts : seul son nom exact est contrôlé.");
    }

    @Test
    void returnsNoNoticeWhenNothingWasIgnoredAndEveryAllergenIsCovered() {
        givenPantry("riz", "tomate");
        givenAllergens("lactose");
        given(recipeGenerator.generate(any(), any())).willReturn(candidates(recipe("Riz", "riz")));

        assertThat(noticesOf(service.generate(null))).isEmpty();
    }

    @Test
    void returnsNoNoticeWithoutDeclaredAllergen() {
        givenPantry("riz", "crème");
        givenAllergens();
        given(recipeGenerator.generate(any(), any())).willReturn(candidates(recipe("Crème", "riz", "crème")));

        assertThat(noticesOf(service.generate(null))).isEmpty();
    }

    @Test
    void keepsTheNoticesOfAListReducedByTheAllergenControlWithoutCallingTheModelAgain() {
        givenPantry("riz", "crème");
        givenAllergens("lactose", "kiwi");
        RawRecipe healthy = recipe("Riz", "riz");
        given(recipeGenerator.generate(any(), any())).willReturn(candidates(recipe("Piège", "riz", "crème"), healthy));

        GenerationOutcome outcome = service.generate(null);

        assertThat(recipesOf(outcome)).containsExactly(healthy);
        assertThat(noticesOf(outcome)).hasSize(2);
        verify(recipeGenerator, times(1)).generate(any(), any());
    }

    @Test
    void doesNotRejectARecipeWhoseStepsMentionTheAllergenWithoutItBeingAnIngredient() {
        givenPantry("riz", "tomate");
        givenAllergens("lactose");
        RawRecipe stepsOnly = recipe("Riz", List.of("Ne pas ajouter de crème ni de lait."), "riz");
        given(recipeGenerator.generate(any(), any())).willReturn(candidates(stepsOnly));

        assertThat(recipesOf(service.generate(null))).containsExactly(stepsOnly);
    }

    @Test
    void retriesUpToTheLimitThenReturnsGenerationImpossibleWhenEveryRecipeOfTheListIsAlwaysTrapped() {
        // Spec 014 (US1): same catch-up loop as above, with several trapped recipes in the same attempt.
        givenPantry("riz", "tomate");
        givenAllergens("lactose");
        given(recipeGenerator.generate(any(), any())).willReturn(candidates(
                recipe("Piège 1", "riz", "crème"), recipe("Piège 2", "tomate", "beurre"), recipe("Piège 3", "riz", "lait")));

        assertThat(service.generate(null)).isEqualTo(generationImpossible());
        verify(recipeGenerator, times(properties.maxAttempts())).generate(any(), any());
    }

    @Test
    void returnsTheReducedListWithoutCallingTheModelAgainWhenTwoOfThreeRecipesAreHealthy() {
        givenPantry("riz", "tomate");
        givenAllergens("lactose");
        RawRecipe healthy1 = recipe("Riz", "riz");
        RawRecipe healthy2 = recipe("Tomate", "tomate");
        given(recipeGenerator.generate(any(), any())).willReturn(candidates(
                healthy1, recipe("Piège", "riz", "crème"), healthy2));

        assertThat(recipesOf(service.generate(null))).containsExactly(healthy1, healthy2);
        verify(recipeGenerator, times(1)).generate(any(), any());
    }

    @Test
    void returnsTheSingleHealthyRecipeWithoutCallingTheModelAgainWhenOneOfThreeIsHealthy() {
        givenPantry("riz", "tomate");
        givenAllergens("lactose");
        RawRecipe healthy = recipe("Tomate", "tomate");
        given(recipeGenerator.generate(any(), any())).willReturn(candidates(
                recipe("Piège 1", "riz", "crème"), recipe("Piège 2", "riz", "beurre"), healthy));

        assertThat(recipesOf(service.generate(null))).containsExactly(healthy);
        verify(recipeGenerator, times(1)).generate(any(), any());
    }

    @Test
    void aNewRequestAfterAnImpossibleGenerationStartsWithoutAnyAccumulatedForbiddenIngredient() {
        // Spec 014 (US1): the first request exhausts every attempt on a recipe always trapped for
        // allergen, cumulating a forbidden ingredient across its retries; the next, independent request
        // must not inherit that corrective feedback.
        givenPantry("riz", "tomate");
        givenAllergens("lactose");
        RawRecipe trapped = recipe("Piège", "riz", "crème");
        RawRecipe healthy = recipe("Riz", "riz");
        BDDMockito.BDDMyOngoingStubbing<RawGenerationResult> stubbing = given(recipeGenerator.generate(any(), any()));
        for (int attempt = 0; attempt < properties.maxAttempts(); attempt++) {
            stubbing = stubbing.willReturn(candidates(trapped));
        }
        stubbing.willReturn(candidates(healthy));

        assertThat(service.generate(null)).isEqualTo(generationImpossible());
        assertThat(recipesOf(service.generate(null))).containsExactly(healthy);

        ArgumentCaptor<GenerationContext> contextCaptor = ArgumentCaptor.forClass(GenerationContext.class);
        verify(recipeGenerator, times(properties.maxAttempts() + 1)).generate(any(), contextCaptor.capture());
        assertThat(contextCaptor.getAllValues().get(properties.maxAttempts()).forbiddenIngredients()).isEmpty();
    }
}
