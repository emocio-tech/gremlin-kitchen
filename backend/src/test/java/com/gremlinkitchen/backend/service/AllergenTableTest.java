package com.gremlinkitchen.backend.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.io.StringReader;
import java.util.List;

import org.junit.jupiter.api.Test;

import com.gremlinkitchen.backend.model.AllergenGroup;

class AllergenTableTest {

    private static AllergenGroup group(AllergenTable table, String name) {
        return table.groups().stream()
                .filter(candidate -> candidate.name().equals(name))
                .findFirst()
                .orElseThrow(() -> new AssertionError("Groupe absent : " + name));
    }

    @Test
    void realTableContainsTheNineInitialGroups() {
        AllergenTable table = AllergenTable.fromClasspath("allergen-table.txt");

        assertThat(table.groups()).extracting(AllergenGroup::name)
                .containsExactlyInAnyOrder("arachide", "lactose", "gluten", "oeuf", "fruits a coque", "poisson",
                        "crustaces", "soja", "sesame");
    }

    @Test
    void groupNamesAndValuesAreNormalizedIntoTokens() {
        AllergenGroup lactose = group(AllergenTable.fromClasspath("allergen-table.txt"), "lactose");

        assertThat(lactose.declarationAliases()).contains(List.of("lactose"), List.of("lait"),
                List.of("produit", "laitier"));
        assertThat(lactose.terms()).contains(List.of("lait"), List.of("creme", "fraiche"), List.of("petit", "suisse"));
        assertThat(lactose.exclusions()).contains(List.of("beurre", "de", "cacahuete"), List.of("lait", "de", "coco"));
    }

    @Test
    void everyGroupOfTheRealTableHasAliasesAndTerms() {
        AllergenTable table = AllergenTable.fromClasspath("allergen-table.txt");

        assertThat(table.groups()).allSatisfy(group -> {
            assertThat(group.declarationAliases()).isNotEmpty();
            assertThat(group.terms()).isNotEmpty();
        });
    }

    @Test
    void groupsAreImmutable() {
        AllergenTable table = AllergenTable.fromClasspath("allergen-table.txt");

        assertThatThrownBy(() -> table.groups().clear()).isInstanceOf(UnsupportedOperationException.class);
        assertThatThrownBy(() -> table.groups().get(0).terms().add(List.of("x")))
                .isInstanceOf(UnsupportedOperationException.class);
    }

    @Test
    void parsesSeveralValuesPerLineAndRepeatedDirectives() {
        String content = """
                # commentaire
                [lactose]
                alias: lactose | lait
                alias: produits laitiers
                term: lait | crème
                term: beurre
                exclude: lait de coco
                """;

        AllergenGroup lactose = group(AllergenTable.parse(new StringReader(content)), "lactose");

        assertThat(lactose.declarationAliases()).containsExactly(List.of("lactose"), List.of("lait"),
                List.of("produit", "laitier"));
        assertThat(lactose.terms()).containsExactly(List.of("lait"), List.of("creme"), List.of("beurre"));
        assertThat(lactose.exclusions()).containsExactly(List.of("lait", "de", "coco"));
    }

    @Test
    void rejectsAGroupWithoutTerm() {
        assertThatThrownBy(() -> AllergenTable.fromClasspath("allergen-table-group-without-term.txt"))
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("lactose");
    }

    @Test
    void rejectsAnExclusionContainingNoTermOfItsGroup() {
        assertThatThrownBy(() -> AllergenTable.fromClasspath("allergen-table-exclude-without-term.txt"))
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("lactose")
                .hasMessageContaining("beurre de cacahuete");
    }

    @Test
    void rejectsAGroupWithoutAlias() {
        assertThatThrownBy(() -> AllergenTable.fromClasspath("allergen-table-group-without-alias.txt"))
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("lactose")
                .hasMessageContaining("alias");
    }

    @Test
    void rejectsTwoGroupsDeclaringTheSameAlias() {
        assertThatThrownBy(() -> AllergenTable.fromClasspath("allergen-table-duplicate-alias.txt"))
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("lait")
                .hasMessageContaining("lactose")
                .hasMessageContaining("lait-vegetal");
    }

    @Test
    void acceptsTheSameAliasRepeatedInsideOneGroup() {
        String content = "[oeuf]\nalias: œuf | oeuf | œufs\nterm: œuf\n";

        assertThat(group(AllergenTable.parse(new StringReader(content)), "oeuf").declarationAliases()).isNotEmpty();
    }

    @Test
    void rejectsAMissingResource() {
        assertThatThrownBy(() -> AllergenTable.fromClasspath("does-not-exist.txt"))
                .isInstanceOf(IllegalStateException.class);
    }

    @Test
    void rejectsADirectiveOutsideAnyGroup() {
        assertThatThrownBy(() -> AllergenTable.parse(new StringReader("term: lait\n")))
                .isInstanceOf(IllegalStateException.class);
    }

    @Test
    void rejectsAnUnknownDirective() {
        assertThatThrownBy(() -> AllergenTable.parse(new StringReader("[lactose]\nterm: lait\nfoo: bar\n")))
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("foo");
    }

    @Test
    void rejectsAnEmptyValue() {
        assertThatThrownBy(() -> AllergenTable.parse(new StringReader("[lactose]\nterm: lait | \n")))
                .isInstanceOf(IllegalStateException.class);
    }

    @Test
    void rejectsADuplicatedGroupName() {
        String content = "[lactose]\nalias: lait\nterm: lait\n[lactose]\nalias: beurre\nterm: beurre\n";

        assertThatThrownBy(() -> AllergenTable.parse(new StringReader(content)))
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("lactose");
    }

    @Test
    void rejectsATableWithoutGroup() {
        assertThatThrownBy(() -> AllergenTable.parse(new StringReader("# rien\n")))
                .isInstanceOf(IllegalStateException.class);
    }
}
