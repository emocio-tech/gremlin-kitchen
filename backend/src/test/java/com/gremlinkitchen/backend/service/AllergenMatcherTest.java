package com.gremlinkitchen.backend.service;

import static org.assertj.core.api.Assertions.assertThat;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.io.StringReader;
import java.nio.charset.StandardCharsets;
import java.text.Normalizer;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Locale;
import java.util.Optional;
import java.util.stream.Stream;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.MethodSource;

class AllergenMatcherTest {

    private static final String TABLE = """
            [arachide]
            alias: arachide | cacahuète
            term: arachide | cacahuète | beurre de cacahuète

            [lactose]
            alias: lactose | lait | produits laitiers
            term: lait | beurre | crème | crème fraîche
            exclude: beurre de cacahuète | lait de coco | crème de coco

            [poisson]
            alias: poisson
            term: bar | thon | fumet de homard
            """;

    private final AllergenMatcher matcher = new AllergenMatcher(AllergenTable.parse(new StringReader(TABLE)));

    private Optional<String> match(String ingredient, String... declared) {
        return matcher.firstMatchingAllergen(ingredient, List.of(declared));
    }

    @Test
    void matchesAWholeTermIgnoringCaseAndAccents() {
        assertThat(match("Crème fraîche épaisse", "lactose")).contains("lactose");
        assertThat(match("CREME", "lactose")).contains("lactose");
    }

    @Test
    void matchesAPluralIngredient() {
        assertThat(match("Cacahuètes grillées", "arachide")).contains("arachide");
    }

    @Test
    void matchesAMultiWordTermOnlyAsAContiguousSequence() {
        assertThat(match("fumet de homard", "poisson")).contains("poisson");
        assertThat(match("fumet au homard", "poisson")).isEmpty();
    }

    @Test
    void doesNotMatchAFragmentOfAWord() {
        assertThat(match("laitue", "lactose")).isEmpty();
        assertThat(match("barre de céréales", "poisson")).isEmpty();
        assertThat(match("bar", "poisson")).contains("poisson");
    }

    @Test
    void anExclusionCancelsTheTermForItsOwnGroup() {
        assertThat(match("lait de coco", "lactose")).isEmpty();
        assertThat(match("Beurre de cacahuète", "lactose")).isEmpty();
    }

    @Test
    void anExclusionNeverCancelsAnotherGroup() {
        assertThat(match("beurre de cacahuète", "arachide")).contains("arachide");
        assertThat(match("beurre de cacahuète", "lactose", "arachide")).contains("arachide");
    }

    @Test
    void aTermOutsideTheExclusionStillMatches() {
        assertThat(match("lait de coco et beurre", "lactose")).contains("lactose");
    }

    @Test
    void aDeclaredAliasActivatesTheWholeGroup() {
        assertThat(match("beurre", "lait")).contains("lait");
        assertThat(match("beurre", "produits laitiers")).contains("produits laitiers");
        assertThat(match("beurre", "Produits Laitiers")).contains("Produits Laitiers");
    }

    @Test
    void anIngredientNamedLikeAnAliasOfTheDeclaredGroupIsRejected() {
        assertThat(match("Lactose", "lactose")).contains("lactose");
        assertThat(match("produits laitiers", "lactose")).contains("lactose");
        assertThat(match("produit laitier", "produits laitiers")).contains("produits laitiers");
        assertThat(match("lactose", "lait")).contains("lait");
    }

    @Test
    void anAliasOfAnotherGroupIsNotATermOfTheDeclaredGroup() {
        assertThat(match("lactose", "poisson")).isEmpty();
        assertThat(match("poisson", "lactose")).isEmpty();
    }

    @Test
    void returnsTheFirstMatchingDeclaredAllergenInDeclarationOrder() {
        assertThat(match("crème de cacahuète", "arachide", "lactose")).contains("arachide");
        assertThat(match("crème de cacahuète", "lactose", "arachide")).contains("lactose");
    }

    @Test
    void anAllergenAbsentFromTheTableMatchesItsExactNameOnly() {
        assertThat(match("Mangue fraîche", "mangue")).contains("mangue");
        assertThat(match("mangues", "mangue")).contains("mangue");
        assertThat(match("purée de mangue", "mangue")).contains("mangue");
        assertThat(match("mangoustan", "mangue")).isEmpty();
        assertThat(match("kiwi", "mangue")).isEmpty();
    }

    @Test
    void anUnknownMultiWordAllergenMatchesAsAContiguousSequence() {
        assertThat(match("graines de lin", "graine de lin")).contains("graine de lin");
        assertThat(match("graines", "graine de lin")).isEmpty();
    }

    @Test
    void noDeclaredAllergenMatchesNothing() {
        assertThat(matcher.firstMatchingAllergen("beurre", List.of())).isEmpty();
    }

    @Test
    void aBlankDeclaredAllergenIsIgnored() {
        assertThat(match("beurre", " ", "")).isEmpty();
    }

    @Test
    void tellsWhetherADeclaredAllergenIsCoveredByTheTable() {
        assertThat(matcher.isCoveredByTable("lait")).isTrue();
        assertThat(matcher.isCoveredByTable("Cacahuètes")).isTrue();
        assertThat(matcher.isCoveredByTable("mangue")).isFalse();
    }

    // ---- Table réelle (allergen-table.txt) : SC-002, SC-005, US2 ----

    /** Une valeur de la table réelle (orthographe d'origine) rattachée au premier alias de son groupe. */
    private record TableEntry(String group, String declaredAllergen, String value) {
        @Override
        public String toString() {
            return group + " / " + value;
        }
    }

    private static final AllergenMatcher REAL_MATCHER =
            new AllergenMatcher(AllergenTable.fromClasspath("allergen-table.txt"));

    private static Optional<String> matchReal(String ingredient, String... declared) {
        return REAL_MATCHER.firstMatchingAllergen(ingredient, List.of(declared));
    }

    /** Relit le fichier brut pour conserver l'orthographe d'origine (accents, casse) des valeurs. */
    private static List<TableEntry> realTableEntries(String directive) {
        List<TableEntry> entries = new ArrayList<>();
        try (InputStream in = AllergenMatcherTest.class.getResourceAsStream("/allergen-table.txt");
                BufferedReader reader = new BufferedReader(new InputStreamReader(in, StandardCharsets.UTF_8))) {
            String group = null;
            String declared = null;
            String line;
            while ((line = reader.readLine()) != null) {
                String trimmed = line.strip();
                if (trimmed.isEmpty() || trimmed.startsWith("#")) {
                    continue;
                }
                if (trimmed.startsWith("[")) {
                    group = trimmed.substring(1, trimmed.length() - 1);
                    declared = null;
                    continue;
                }
                if (trimmed.startsWith("alias:") && declared == null) {
                    declared = Arrays.stream(trimmed.substring("alias:".length()).split("\\|"))
                            .map(String::strip).findFirst().orElseThrow();
                }
                if (trimmed.startsWith(directive + ":")) {
                    for (String value : trimmed.substring(directive.length() + 1).split("\\|")) {
                        entries.add(new TableEntry(group, declared, value.strip()));
                    }
                }
            }
        } catch (IOException e) {
            throw new IllegalStateException(e);
        }
        return entries;
    }

    static Stream<TableEntry> realTerms() {
        return realTableEntries("term").stream();
    }

    static Stream<TableEntry> realExclusions() {
        return realTableEntries("exclude").stream();
    }

    private static String upperCaseWithoutAccents(String value) {
        String withoutLigature = value.replace("œ", "oe");
        return Normalizer.normalize(withoutLigature, Normalizer.Form.NFD).replaceAll("\\p{M}+", "")
                .toUpperCase(Locale.ROOT);
    }

    @ParameterizedTest(name = "{0}")
    @MethodSource("realTerms")
    void everyRealTermIsRejectedForItsGroupByItsExactName(TableEntry entry) {
        assertThat(matchReal(entry.value(), entry.declaredAllergen())).contains(entry.declaredAllergen());
    }

    @ParameterizedTest(name = "{0}")
    @MethodSource("realTerms")
    void everyRealTermIsRejectedForItsGroupWhateverTheCaseAndTheAccents(TableEntry entry) {
        assertThat(matchReal(entry.value().toUpperCase(Locale.ROOT), entry.declaredAllergen()))
                .contains(entry.declaredAllergen());
        assertThat(matchReal(upperCaseWithoutAccents(entry.value()), entry.declaredAllergen()))
                .contains(entry.declaredAllergen());
    }

    @ParameterizedTest(name = "{0}")
    @MethodSource("realTerms")
    void everyRealTermIsRejectedForItsGroupInThePlural(TableEntry entry) {
        assertThat(matchReal(pluralOf(entry.value()), entry.declaredAllergen())).contains(entry.declaredAllergen());
    }

    /** Pluriel du dernier mot ; un mot déjà terminé par « s » ou « x » (couscous, anchois, gambas) est invariable. */
    private static String pluralOf(String value) {
        return value.endsWith("s") || value.endsWith("x") ? value : value + "s";
    }

    static Stream<TableEntry> realAliases() {
        return realTableEntries("alias").stream();
    }

    /** Premier terme (orthographe d'origine) du groupe : sert de preuve que l'alias active bien CE groupe. */
    private static String firstRealTermOf(String group) {
        return realTableEntries("term").stream()
                .filter(entry -> entry.group().equals(group))
                .map(TableEntry::value)
                .findFirst()
                .orElseThrow();
    }

    @ParameterizedTest(name = "{0}")
    @MethodSource("realAliases")
    void everyRealAliasActivatesItsGroup(TableEntry entry) {
        String term = firstRealTermOf(entry.group());

        assertThat(REAL_MATCHER.isCoveredByTable(entry.value())).isTrue();
        assertThat(matchReal(term, entry.value())).contains(entry.value());
    }

    @ParameterizedTest(name = "{0}")
    @MethodSource("realAliases")
    void everyRealAliasInThePluralActivatesItsGroup(TableEntry entry) {
        String plural = pluralOf(entry.value());
        String term = firstRealTermOf(entry.group());

        assertThat(REAL_MATCHER.isCoveredByTable(plural)).as("%s covered by the table", plural).isTrue();
        assertThat(matchReal(term, plural)).contains(plural);
    }

    @ParameterizedTest(name = "{0}")
    @MethodSource("realExclusions")
    void everyRealExclusionIsNotRejectedForItsOwnGroup(TableEntry entry) {
        assertThat(matchReal(entry.value(), entry.declaredAllergen())).isEmpty();
    }

    /** T060 : explicit list of the common derivatives the table must reject (the parameterized tests only check what is in the file). */
    @ParameterizedTest(name = "{0} for {1}")
    @MethodSource("commonDerivatives")
    void commonDerivativesAreRejectedForTheirGroup(String ingredient, String declaredAllergen) {
        assertThat(matchReal(ingredient, declaredAllergen)).contains(declaredAllergen);
        assertThat(matchReal(pluralOf(ingredient), declaredAllergen)).contains(declaredAllergen);
    }

    static Stream<org.junit.jupiter.params.provider.Arguments> commonDerivatives() {
        return Stream.of(
                        derivatives("gluten", "spaghetti", "tagliatelle", "nouilles", "macaroni", "lasagne",
                                "baguette", "brioche", "biscuit", "bière"),
                        derivatives("lactose", "cheddar", "comté", "camembert", "brie", "feta", "roquefort", "ghee",
                                "chantilly", "crème glacée"),
                        derivatives("arachide", "cacahouète"),
                        derivatives("gluten", "avoine", "pizza", "croissant", "tortilla", "gnocchi", "biscotte"),
                        derivatives("lactose", "gouda", "mimolette", "reblochon", "kéfir", "skyr", "babeurre",
                                "caséine", "burrata"),
                        derivatives("fruits à coque", "pralin"),
                        derivatives("soja", "tamari"),
                        derivatives("poisson", "surimi", "espadon", "turbot", "lotte", "raie"))
                .flatMap(stream -> stream);
    }

    private static Stream<org.junit.jupiter.params.provider.Arguments> derivatives(String allergen,
            String... ingredients) {
        return Arrays.stream(ingredients).map(ingredient -> org.junit.jupiter.params.provider.Arguments.of(ingredient, allergen));
    }

    @ParameterizedTest(name = "{0} for {0}")
    @org.junit.jupiter.params.provider.ValueSource(strings = {"gluten", "lactose", "produits laitiers", "crustacés",
            "fruits à coque", "arachide", "œuf", "poisson", "soja", "sésame"})
    void anIngredientNamedLikeTheDeclaredRealGroupIsRejected(String name) {
        assertThat(matchReal(name, name)).contains(name);
        assertThat(matchReal(name.toUpperCase(Locale.ROOT), name)).contains(name);
    }

    @Test
    void usScenarioIngredientsAreRejected() {
        assertThat(matchReal("crème fraîche", "lactose")).contains("lactose");
        assertThat(matchReal("Cacahuete", "arachide")).contains("arachide");
        assertThat(matchReal("farine de blé", "gluten")).contains("gluten");
    }

    @Test
    void peanutButterIsNotRejectedForLactoseButIsRejectedForPeanut() {
        assertThat(matchReal("beurre de cacahuète", "lactose")).isEmpty();
        assertThat(matchReal("beurre de cacahuète", "arachide")).contains("arachide");
    }

    @Test
    void coconutNutIsNotRejectedForTreeNuts() {
        assertThat(matchReal("noix de coco", "fruits à coque")).isEmpty();
        assertThat(matchReal("noix de coco", "noix")).isEmpty();
    }

    @Test
    void wordFragmentsOfTheRealTableAreNotRejected() {
        assertThat(matchReal("laitue", "lactose")).isEmpty();
        assertThat(matchReal("barre de céréales", "poisson")).isEmpty();
        assertThat(matchReal("bar", "poisson")).contains("poisson");
    }

    @Test
    void anExclusionOfOneGroupNeverCancelsAnotherGroupOfTheRealTable() {
        assertThat(matchReal("lait de soja", "lactose")).isEmpty();
        assertThat(matchReal("lait de soja", "soja")).contains("soja");
    }

    @Test
    void milkLactoseAndDairyProductsActivateTheSameGroup() {
        for (String alias : List.of("lait", "lactose", "produits laitiers")) {
            for (String ingredient : List.of("crème", "beurre", "fromage", "yaourt", "lait")) {
                assertThat(matchReal(ingredient, alias)).as("%s for %s", ingredient, alias).contains(alias);
            }
            assertThat(matchReal("lait de coco", alias)).as("coconut milk for %s", alias).isEmpty();
            assertThat(matchReal("tomate", alias)).isEmpty();
        }
    }

    @Test
    void anAllergenOutsideTheRealTableIsCheckedOnItsExactName() {
        assertThat(REAL_MATCHER.isCoveredByTable("kiwi")).isFalse();
        assertThat(matchReal("Kiwi", "kiwi")).contains("kiwi");
        assertThat(matchReal("kiwis verts", "kiwi")).contains("kiwi");
        assertThat(matchReal("kiwano", "kiwi")).isEmpty();
        assertThat(matchReal("fraise", "kiwi")).isEmpty();
    }

    @Test
    void coconutButterAndCoconutMilkMadeFromCoconutNutAreNotRejectedForLactose() {
        assertThat(matchReal("beurre de noix de coco", "lactose")).isEmpty();
        assertThat(matchReal("lait de noix de coco", "lactose")).isEmpty();
    }

    @Test
    void everyRealExclusionStillTriggersAnotherGroupWhoseTermItContainsWithoutExclusionOfItsOwn() {
        assertThat(matchReal("lait de soja", "soja")).contains("soja");
        assertThat(matchReal("beurre de cacahuète", "arachide")).contains("arachide");
        assertThat(matchReal("pâte d'amande", "fruits à coque")).contains("fruits à coque");
        assertThat(matchReal("lait d'amande", "fruits à coque")).contains("fruits à coque");
    }

    @Test
    void soySauceHidesWheatAndIsRejectedForGluten() {
        assertThat(matchReal("sauce soja", "gluten")).contains("gluten");
    }

    @Test
    void glutenFreeSoySauceIsNotRejectedForGluten() {
        assertThat(matchReal("sauce soja sans gluten", "gluten")).isEmpty();
    }

    @Test
    void soySauceIsNotRejectedForAnAllergenWithoutSoyOrWheat() {
        assertThat(matchReal("sauce soja", "arachide")).isEmpty();
    }

    @Test
    void soySauceIsStillRejectedForSoy() {
        assertThat(matchReal("sauce soja", "soja")).contains("soja");
    }

    @ParameterizedTest
    @org.junit.jupiter.params.provider.ValueSource(strings = {"sauce de soja", "shoyu", "tamari", "Sauce de soja claire"})
    void soySauceVariantsHideWheatAndAreRejectedForGluten(String ingredient) {
        assertThat(matchReal(ingredient, "gluten")).contains("gluten");
    }

    @ParameterizedTest
    @org.junit.jupiter.params.provider.ValueSource(strings = {"sauce de soja", "shoyu"})
    void soySauceVariantsAreRejectedForSoy(String ingredient) {
        assertThat(matchReal(ingredient, "soja")).contains("soja");
    }

    @ParameterizedTest
    @org.junit.jupiter.params.provider.ValueSource(strings = {"sauce de soja sans gluten", "shoyu sans gluten", "tamari sans gluten"})
    void glutenFreeSoySauceVariantsAreNotRejectedForGlutenButStillForSoy(String ingredient) {
        assertThat(matchReal(ingredient, "gluten")).isEmpty();
        assertThat(matchReal(ingredient, "soja")).contains("soja");
    }

    @Test
    void glutenFreeSoySauceIsStillRejectedForSoy() {
        assertThat(matchReal("sauce soja sans gluten", "soja")).contains("soja");
    }
}
