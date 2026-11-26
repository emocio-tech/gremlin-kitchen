package com.gremlinkitchen.backend.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.BDDMockito.given;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verifyNoInteractions;

import java.io.StringReader;
import java.math.BigDecimal;
import java.util.List;

import org.junit.jupiter.api.Test;

import com.gremlinkitchen.backend.dto.IngredientResponse;
import com.gremlinkitchen.backend.dto.PantryResponse;
import com.gremlinkitchen.backend.errors.GenerationError;
import com.gremlinkitchen.backend.model.GenerationOutcome;
import com.gremlinkitchen.backend.model.Unit;

/** FR-018 / SC-008 : un profil illisible bloque la génération (fail-closed) avant tout appel au modèle. */
class GenerationServiceProfileUnreadableTest {

    private static final String TABLE = """
            [lactose]
            alias: lactose | lait
            term: lait
            """;

    private final PantryReader pantryReader = mock(PantryReader.class);
    private final RecipeGenerator recipeGenerator = mock(RecipeGenerator.class);
    private final ProviderKeyValidator keyValidator = mock(ProviderKeyValidator.class);
    private final ProfileService profileService = mock(ProfileService.class);
    private final GenerationProperties properties = new GenerationProperties(null, null, null, null, null, null);

    @Test
    void returnsServiceUnavailableWithoutCallingTheGeneratorWhenTheProfileIsUnreadable() {
        given(pantryReader.read()).willReturn(new PantryResponse(
                List.of(new IngredientResponse("id", "œuf", BigDecimal.TEN, Unit.UNIT))));
        given(profileService.readProfile())
                .willThrow(new ProfileUnreadableException("illisible", new RuntimeException()));
        GenerationService service = new GenerationService(
                pantryReader, recipeGenerator, new RecipeResponseValidator(),
                new PantryConsistencyChecker(properties), keyValidator, properties, profileService,
                new AllergenGuard(new AllergenMatcher(AllergenTable.parse(new StringReader(TABLE)))));

        GenerationOutcome outcome = service.generate(null);

        assertThat(outcome).isEqualTo(new GenerationOutcome.Failure(
                GenerationError.SERVICE_UNAVAILABLE, GenerationError.SERVICE_UNAVAILABLE.defaultMessage()));
        verifyNoInteractions(recipeGenerator);
    }
}
