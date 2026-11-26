package com.gremlinkitchen.backend.model;

import static org.assertj.core.api.Assertions.assertThat;

import java.io.IOException;
import java.nio.file.Files;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.NullSource;
import org.junit.jupiter.params.provider.ValueSource;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.gremlinkitchen.backend.contract.ContractSchemas;

/** Tests of {@link Craving}: normalization (T002) and length rule in Unicode code points (T003). */
class CravingTest {

    private static final ObjectMapper JSON_MAPPER = new ObjectMapper();
    private static final String FAMILY_EMOJI = "👨‍👩‍👧‍👦";

    @ParameterizedTest
    @NullSource
    @ValueSource(strings = {"", " ", "   ", "\n", " \t\n \r\n "})
    void absentOrBlankValuesBecomeNoCraving(String raw) {
        Craving craving = Craving.of(raw);

        assertThat(craving.isPresent()).isFalse();
        assertThat(craving).isEqualTo(Craving.none());
    }

    @Test
    void noneIsNotPresent() {
        assertThat(Craving.none().isPresent()).isFalse();
    }

    @Test
    void textIsStrippedAndPresent() {
        Craving craving = Craving.of("  \n je veux un gâteau \t ");

        assertThat(craving.isPresent()).isTrue();
        assertThat(craving.text()).isEqualTo("je veux un gâteau");
    }

    @Test
    void specialCharactersAreKeptAsIs() {
        String special = "des \"pâtes\" {craving} \\ <b>vite</b> 🍝\nligne 2";

        assertThat(Craving.of(special).text()).isEqualTo(special);
    }

    @Test
    void equalTextsGiveEqualCravings() {
        assertThat(Craving.of(" x ")).isEqualTo(Craving.of("x"));
    }

    @Test
    void exactlyMaxLengthCodePointsIsAccepted() {
        assertThat(Craving.isTooLong("a".repeat(200))).isFalse();
    }

    @Test
    void oneCodePointOverTheLimitIsRefused() {
        assertThat(Craving.isTooLong("a".repeat(201))).isTrue();
    }

    @Test
    void nullIsNeverTooLong() {
        assertThat(Craving.isTooLong(null)).isFalse();
    }

    @Test
    void accentedLettersAndSimpleEmojiCountForOneCodePointEach() {
        String text = "é".repeat(199) + "🍰";

        assertThat(text.length()).isEqualTo(201);
        assertThat(Craving.isTooLong(text)).isFalse();
    }

    @Test
    void compositeEmojiIsCountedInCodePoints() {
        assertThat(FAMILY_EMOJI.codePointCount(0, FAMILY_EMOJI.length())).isEqualTo(7);
        assertThat(Craving.isTooLong("a".repeat(193) + FAMILY_EMOJI)).isFalse();
        assertThat(Craving.isTooLong("a".repeat(194) + FAMILY_EMOJI)).isTrue();
    }

    @Test
    void lengthIsMeasuredOnTheRawValueNotTheStrippedOne() {
        assertThat(Craving.isTooLong(" ".repeat(201))).isTrue();
        assertThat(Craving.isTooLong(" " + "a".repeat(200))).isTrue();
    }

    @Test
    void contractEmojiBoundaryExampleIsAccepted() throws IOException {
        assertThat(Craving.isTooLong(cravingOf("valid/generate-request-craving-emoji-boundary.json"))).isFalse();
    }

    @Test
    void contractTooLongExampleIsRefused() throws IOException {
        assertThat(Craving.isTooLong(cravingOf("invalid/generate-request-craving-too-long.json"))).isTrue();
    }

    @Test
    void maxLengthEqualsTheContractMaxLength() throws IOException {
        JsonNode components = ContractSchemas.readOpenApiComponents();
        int contractMaxLength = components.at("/schemas/GenerateRecipesRequest/properties/craving/maxLength").asInt();

        assertThat(Craving.MAX_LENGTH).isEqualTo(contractMaxLength);
    }

    private static String cravingOf(String example) throws IOException {
        String json = Files.readString(ContractSchemas.EXAMPLES_DIR.resolve(example));
        return JSON_MAPPER.readTree(json).get("craving").asText();
    }
}
