package com.gremlinkitchen.backend.service;

import static org.assertj.core.api.Assertions.assertThat;

import java.io.StringReader;
import java.math.BigDecimal;
import java.util.Arrays;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.stream.IntStream;

import org.junit.jupiter.api.Test;

import com.gremlinkitchen.backend.dto.IngredientResponse;
import com.gremlinkitchen.backend.dto.PantryResponse;
import com.gremlinkitchen.backend.model.ForbiddenIngredient;
import com.gremlinkitchen.backend.model.RawRecipe;
import com.gremlinkitchen.backend.model.RecipeIngredient;
import com.gremlinkitchen.backend.model.Unit;

class AllergenGuardTest {

    private static final String TABLE = """
            [arachide]
            alias: arachide | cacahuète
            term: arachide | cacahuète

            [lactose]
            alias: lactose | lait
            term: lait | crème | beurre
            exclude: lait de coco

            [poisson]
            alias: poisson
            term: thon | bar
            """;

    private final AllergenGuard guard = new AllergenGuard(new AllergenMatcher(AllergenTable.parse(new StringReader(TABLE))));

    private static IngredientResponse pantryIngredient(String name) {
        return new IngredientResponse("id-" + name, name, BigDecimal.TEN, Unit.UNIT);
    }

    private static RawRecipe recipeWith(String... ingredientNames) {
        List<RecipeIngredient> ingredients = Arrays.stream(ingredientNames)
                .map(name -> new RecipeIngredient(name, BigDecimal.ONE, "unit"))
                .toList();
        return new RawRecipe("Recette", 2, 5, 5, ingredients, List.of("Étape"));
    }

    @Test
    void filterPantryRemovesMatchingIngredientsAndKeepsTheOthers() {
        PantryResponse pantry = new PantryResponse(List.of(
                pantryIngredient("crème fraîche"), pantryIngredient("tomate"), pantryIngredient("lait de coco")));

        AllergenGuard.FilteredPantry filtered = guard.filterPantry(pantry, List.of("lactose"));

        assertThat(filtered.pantry().ingredients()).extracting(IngredientResponse::name)
                .containsExactly("tomate", "lait de coco");
    }

    @Test
    void filterPantryRemembersWhichIngredientsWereDiscardedAndForWhichAllergen() {
        PantryResponse pantry = new PantryResponse(List.of(
                pantryIngredient("crème fraîche"), pantryIngredient("thon"), pantryIngredient("tomate")));

        AllergenGuard.FilteredPantry filtered = guard.filterPantry(pantry, List.of("poisson", "lactose"));

        assertThat(filtered.discarded()).containsExactly(
                new AllergenGuard.DiscardedIngredient("crème fraîche", "lactose"),
                new AllergenGuard.DiscardedIngredient("thon", "poisson"));
    }

    @Test
    void filterPantryHasNoEffectWithoutDeclaredAllergen() {
        PantryResponse pantry = new PantryResponse(List.of(pantryIngredient("crème"), pantryIngredient("tomate")));

        AllergenGuard.FilteredPantry filtered = guard.filterPantry(pantry, List.of());

        assertThat(filtered.pantry()).isEqualTo(pantry);
        assertThat(filtered.discarded()).isEmpty();
    }

    @Test
    void filterPantryChecksEveryDeclaredAllergen() {
        PantryResponse pantry = new PantryResponse(List.of(
                pantryIngredient("cacahuète"), pantryIngredient("thon"), pantryIngredient("beurre"), pantryIngredient("riz")));

        AllergenGuard.FilteredPantry filtered = guard.filterPantry(pantry, List.of("arachide", "poisson", "lactose"));

        assertThat(filtered.pantry().ingredients()).extracting(IngredientResponse::name).containsExactly("riz");
        assertThat(filtered.discarded()).hasSize(3);
    }

    @Test
    void rejectsRecipeWhenOneIngredientMatchesADeclaredAllergen() {
        assertThat(guard.rejectsRecipe(recipeWith("riz", "crème fraîche"), List.of("lactose"))).isTrue();
    }

    @Test
    void rejectsRecipeWhenAnyOfSeveralAllergensMatches() {
        assertThat(guard.rejectsRecipe(recipeWith("riz", "thon"), List.of("lactose", "poisson"))).isTrue();
    }

    @Test
    void keepsARecipeWithoutAnyMatchingIngredient() {
        assertThat(guard.rejectsRecipe(recipeWith("riz", "lait de coco"), List.of("lactose", "poisson"))).isFalse();
    }

    @Test
    void doesNotRejectAnyRecipeWithoutDeclaredAllergen() {
        assertThat(guard.rejectsRecipe(recipeWith("crème", "thon"), List.of())).isFalse();
    }

    @Test
    void exposesTheDeclaredAllergenThatRejectsTheRecipe() {
        assertThat(guard.firstRejectingAllergen(recipeWith("riz", "thon"), List.of("lactose", "poisson")))
                .contains("poisson");
    }

    @Test
    void exposesTheFirstDeclaredAllergenWhenSeveralMatch() {
        assertThat(guard.firstRejectingAllergen(recipeWith("crème", "thon"), List.of("lactose", "poisson")))
                .contains("lactose");
    }

    @Test
    void exposesNoAllergenWhenNothingMatches() {
        assertThat(guard.firstRejectingAllergen(recipeWith("riz", "lait de coco"), List.of("lactose", "poisson")))
                .isEmpty();
    }

    @Test
    void exposesNoAllergenWithoutDeclaredAllergen() {
        assertThat(guard.firstRejectingAllergen(recipeWith("crème", "thon"), List.of())).isEmpty();
    }

    @Test
    void matchingIngredientsReturnsTheSingleIngredientMatchingADeclaredAllergen() {
        assertThat(guard.matchingIngredients(recipeWith("riz", "crème fraîche"), List.of("lactose")))
                .containsExactly(new ForbiddenIngredient("crème fraîche", "lactose"));
    }

    @Test
    void matchingIngredientsAttachesEachIngredientToItsOwnAllergen() {
        assertThat(guard.matchingIngredients(recipeWith("thon", "riz", "beurre"), List.of("lactose", "poisson")))
                .containsExactly(
                        new ForbiddenIngredient("thon", "poisson"),
                        new ForbiddenIngredient("beurre", "lactose"));
    }

    @Test
    void matchingIngredientsIsEmptyWhenNoIngredientMatches() {
        assertThat(guard.matchingIngredients(recipeWith("riz", "lait de coco"), List.of("lactose", "poisson"))).isEmpty();
    }

    @Test
    void matchingIngredientsIgnoresAnIngredientExcludedByTheTable() {
        assertThat(guard.matchingIngredients(recipeWith("lait de coco"), List.of("lactose"))).isEmpty();
    }

    // ---- Ingrédient caché du garde-manger (spec 014, FR-012) ----

    private static final AllergenGuard REAL_TABLE_GUARD =
            new AllergenGuard(new AllergenMatcher(AllergenTable.fromClasspath("allergen-table.txt")));

    @Test
    void filterPantryDiscardsAHiddenGlutenIngredientAndNoticesIt() {
        PantryResponse pantry = pantryOf("sauce soja", "riz");
        List<String> declared = List.of("gluten");

        AllergenGuard.FilteredPantry filtered = REAL_TABLE_GUARD.filterPantry(pantry, declared);

        assertThat(filtered.pantry().ingredients()).extracting(IngredientResponse::name).containsExactly("riz");
        assertThat(filtered.discarded()).containsExactly(new AllergenGuard.DiscardedIngredient("sauce soja", "gluten"));
        assertThat(REAL_TABLE_GUARD.noticesFor(filtered, declared)).containsExactly(
                "Ingrédient du garde-manger ignoré car il correspond à l'allergène déclaré « gluten » : sauce soja.");
    }

    // ---- Avis de génération (US5, research.md R9) ----

    private static final int MAX_NOTICE_CODE_POINTS = 200;

    private static AllergenGuard guardWithSixGroups() {
        StringBuilder table = new StringBuilder();
        for (int i = 1; i <= 6; i++) {
            table.append("[groupe").append(i).append("]\nalias: a").append(i).append("\nterm: t").append(i).append("\n\n");
        }
        return new AllergenGuard(new AllergenMatcher(AllergenTable.parse(new StringReader(table.toString()))));
    }

    private static PantryResponse pantryOf(String... names) {
        return new PantryResponse(Arrays.stream(names).map(AllergenGuardTest::pantryIngredient).toList());
    }

    private static List<String> noticesFor(AllergenGuard guard, PantryResponse pantry, List<String> declared) {
        return guard.noticesFor(guard.filterPantry(pantry, declared), declared);
    }

    @Test
    void producesNoNoticeWhenNothingWasDiscardedAndEveryAllergenIsCovered() {
        assertThat(noticesFor(guard, pantryOf("tomate"), List.of("lactose", "poisson"))).isEmpty();
        assertThat(noticesFor(guard, pantryOf("tomate"), List.of())).isEmpty();
    }

    @Test
    void producesOneNoticePerAllergenThatExcludedPantryIngredients() {
        List<String> declared = List.of("lactose", "poisson");

        List<String> notices = noticesFor(guard, pantryOf("crème fraîche", "thon", "beurre", "tomate"), declared);

        assertThat(notices).containsExactly(
                "Ingrédients du garde-manger ignorés car ils correspondent à l'allergène déclaré « lactose » : crème fraîche, beurre.",
                "Ingrédient du garde-manger ignoré car il correspond à l'allergène déclaré « poisson » : thon.");
    }

    @Test
    void producesOneNoticeNamingAllUncoveredAllergensOnce() {
        List<String> declared = List.of("kiwi", "lactose", "mangue", "kiwi");

        List<String> notices = noticesFor(guard, pantryOf("tomate"), declared);

        assertThat(notices).containsExactly(
                "Les synonymes des allergènes « kiwi », « mangue » ne sont pas couverts : seul leur nom exact est contrôlé.");
    }

    @Test
    void producesASingularNoticeForOneUncoveredAllergen() {
        assertThat(noticesFor(guard, pantryOf("tomate"), List.of("kiwi"))).containsExactly(
                "Les synonymes de l'allergène « kiwi » ne sont pas couverts : seul son nom exact est contrôlé.");
    }

    @Test
    void groupsTwentyUncoveredAllergensInASingleNoticeWithinTheLimit() {
        List<String> declared = IntStream.rangeClosed(1, 20).mapToObj(i -> "allergene-inconnu-numero-" + i).toList();

        List<String> notices = noticesFor(guard, pantryOf("tomate"), declared);

        assertThat(notices).hasSize(1);
        String notice = notices.getFirst();
        assertThat(notice.codePointCount(0, notice.length())).isLessThanOrEqualTo(MAX_NOTICE_CODE_POINTS);
        assertThat(notice).contains(", …").endsWith("ne sont pas couverts : seul leur nom exact est contrôlé.");
    }

    @Test
    void mergesTheSurplusOfPantryNoticesIntoTheLastOneBeyondFiveNotices() {
        List<String> declared = List.of("a1", "a2", "a3", "a4", "a5", "a6");

        List<String> notices = noticesFor(guardWithSixGroups(), pantryOf("t1", "t2", "t3", "t4", "t5", "t6"), declared);

        assertThat(notices).containsExactly(
                "Ingrédient du garde-manger ignoré car il correspond à l'allergène déclaré « a1 » : t1.",
                "Ingrédient du garde-manger ignoré car il correspond à l'allergène déclaré « a2 » : t2.",
                "Ingrédient du garde-manger ignoré car il correspond à l'allergène déclaré « a3 » : t3.",
                "Ingrédient du garde-manger ignoré car il correspond à l'allergène déclaré « a4 » : t4.",
                "Et 2 autres allergènes ont exclu des ingrédients du garde-manger.");
    }

    @Test
    void keepsTheUncoveredAllergensNoticeFirstAndMergesTheSurplusWhenBothCausesOverflow() {
        List<String> declared = List.of("a1", "a2", "a3", "a4", "a5", "a6", "kiwi");

        List<String> notices = noticesFor(guardWithSixGroups(), pantryOf("t1", "t2", "t3", "t4", "t5", "t6"), declared);

        assertThat(notices).hasSize(5);
        assertThat(notices.getFirst()).startsWith("Les synonymes de l'allergène « kiwi »");
        assertThat(notices.subList(1, 4)).allMatch(notice -> notice.startsWith("Ingrédient du garde-manger ignoré"));
        assertThat(notices.getLast()).isEqualTo("Et 3 autres allergènes ont exclu des ingrédients du garde-manger.");
    }

    @Test
    void doesNotMergeWhenTheNoticesFitInFive() {
        List<String> declared = List.of("a1", "a2", "a3", "a4", "a5");

        List<String> notices = noticesFor(guardWithSixGroups(), pantryOf("t1", "t2", "t3", "t4", "t5"), declared);

        assertThat(notices).hasSize(5).noneMatch(notice -> notice.startsWith("Et "));
    }

    @Test
    void truncatesALongIngredientListToTwoHundredCodePointsWithoutBreakingACodePoint() {
        String longName = "🥕".repeat(150);
        PantryResponse pantry = pantryOf("crème 1 " + longName, "crème 2 " + longName, "beurre");

        List<String> notices = noticesFor(guard, pantry, List.of("lactose"));

        assertThat(notices).hasSize(1);
        String notice = notices.getFirst();
        assertThat(notice.codePointCount(0, notice.length())).isLessThanOrEqualTo(MAX_NOTICE_CODE_POINTS);
        assertThat(notice).endsWith("….");
        assertThat(new String(notice.getBytes(StandardCharsets.UTF_8), StandardCharsets.UTF_8)).isEqualTo(notice);
    }

    @Test
    void truncatesAnIngredientListAtAnItemBoundaryWhenSeveralItemsDoNotAllFit() {
        String[] names = IntStream.rangeClosed(1, 30).mapToObj(i -> "crème numéro " + i).toArray(String[]::new);

        String notice = noticesFor(guard, pantryOf(names), List.of("lactose")).getFirst();

        assertThat(notice.codePointCount(0, notice.length())).isLessThanOrEqualTo(MAX_NOTICE_CODE_POINTS);
        assertThat(notice).startsWith(
                "Ingrédients du garde-manger ignorés car ils correspondent à l'allergène déclaré « lactose » : crème numéro 1, crème numéro 2,");
        assertThat(notice).endsWith(", ….");
    }

    @Test
    void doesNotInspectTheStepsOfARecipe() {
        RawRecipe recipe = new RawRecipe("Recette", 2, 5, 5,
                List.of(new RecipeIngredient("riz", BigDecimal.ONE, "unit")), List.of("Servir avec de la crème."));

        assertThat(guard.rejectsRecipe(recipe, List.of("lactose"))).isFalse();
    }
}
