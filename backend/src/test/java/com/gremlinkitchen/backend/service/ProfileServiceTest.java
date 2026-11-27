package com.gremlinkitchen.backend.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.transaction.annotation.Transactional;

import com.gremlinkitchen.backend.dto.ProfileDto;
import com.gremlinkitchen.backend.repository.ProfileRepository;

/** Rules of the stored profile; each test rolls back, on an in-memory database isolated from ./data. */
@SpringBootTest(properties = "spring.datasource.url=jdbc:h2:mem:profile-service-test;DB_CLOSE_DELAY=-1")
@Transactional
class ProfileServiceTest {

    private static final String EMOJI = "😀";

    @Autowired
    private ProfileService service;

    @Autowired
    private ProfileRepository repository;

    @Test
    void readWithoutStoredProfileReturnsEmptyListAndCreatesNoRow() {
        assertThat(service.readProfile().allergens()).isEmpty();
        assertThat(repository.count()).isZero();
    }

    @Test
    void replaceNormalizesCaseAccentsAndPlural() {
        ProfileDto stored = service.replaceProfile(request("Fruits à Coque", "ARACHIDES", "Noix", "Œufs"));

        assertThat(stored.allergens()).containsExactly("fruit a coque", "arachide", "noix", "oeuf");
    }

    @Test
    void replaceIgnoresEmptyAndBlankElements() {
        ProfileDto stored = service.replaceProfile(request("", "   ", "lait", "\t"));

        assertThat(stored.allergens()).containsExactly("lait");
    }

    @Test
    void replaceMergesDuplicatesKeepingFirstOccurrenceOrder() {
        ProfileDto stored = service.replaceProfile(request("Lait", "gluten", "LAITS", "Gluten ", "lait"));

        assertThat(stored.allergens()).containsExactly("lait", "gluten");
    }

    @Test
    void replaceReplacesWholeListWithoutMerging() {
        service.replaceProfile(request("lait", "gluten"));

        ProfileDto stored = service.replaceProfile(request("arachide"));

        assertThat(stored.allergens()).containsExactly("arachide");
        assertThat(service.readProfile().allergens()).containsExactly("arachide");
    }

    @Test
    void replaceAcceptsEmptyListAndClearsTheProfile() {
        service.replaceProfile(request("lait"));

        ProfileDto stored = service.replaceProfile(request());

        assertThat(stored.allergens()).isEmpty();
        assertThat(service.readProfile().allergens()).isEmpty();
    }

    @Test
    void readReturnsTheStoredList() {
        service.replaceProfile(request("Lait", "Gluten"));

        assertThat(service.readProfile().allergens()).containsExactly("lait", "gluten");
    }

    @Test
    void replaceAcceptsExactlyTwentyElements() {
        Object[] twenty = new Object[20];
        for (int i = 0; i < twenty.length; i++) {
            twenty[i] = "allergene" + (char) ('a' + i);
        }

        assertThat(service.replaceProfile(request(twenty)).allergens()).hasSize(20);
    }

    @Test
    void replaceAcceptsMoreThanTwentyRawElementsOnceBlankOnesAreIgnored() {
        Object[] raw = new Object[21];
        Arrays.fill(raw, "");

        assertThat(service.replaceProfile(request(raw)).allergens()).isEmpty();
    }

    @Test
    void replaceAcceptsMoreThanTwentyRawElementsOnceDuplicatesAreMerged() {
        Object[] raw = new Object[21];
        Arrays.fill(raw, "lait");

        assertThat(service.replaceProfile(request(raw)).allergens()).containsExactly("lait");
    }

    @Test
    void replaceRejectsMoreThanTwentyNormalizedElements() {
        Object[] raw = new Object[21];
        for (int i = 0; i < raw.length; i++) {
            raw[i] = "allergene" + (char) ('a' + i);
        }

        assertRejectedAndProfileUnchanged(request(raw));
    }

    @Test
    void replaceAcceptsElementOfExactlyFiftyCodePoints() {
        assertThat(service.replaceProfile(request("a".repeat(50))).allergens()).hasSize(1);
    }

    @Test
    void replaceRejectsElementOfMoreThanFiftyCodePoints() {
        assertRejectedAndProfileUnchanged(request("a".repeat(51)));
    }

    @Test
    void replaceRejectsRawElementOverFiftyEvenIfTrimFitsInFifty() {
        assertRejectedAndProfileUnchanged(request(" " + "a".repeat(50)));
    }

    @Test
    void replaceCountsCodePointsNotUtf16Units() {
        String thirtyCodePoints = "a" + EMOJI.repeat(29);
        assertThat(thirtyCodePoints.length()).isEqualTo(59);

        assertThat(service.replaceProfile(request(thirtyCodePoints, "lait")).allergens())
                .containsExactly("a", "lait");
        assertRejectedAndProfileUnchanged(request(EMOJI.repeat(51)));
    }

    @Test
    void replaceRejectsNonTextElement() {
        assertRejectedAndProfileUnchanged(request("lait", 42));
        assertRejectedAndProfileUnchanged(request("lait", (Object) null));
        assertRejectedAndProfileUnchanged(request("lait", List.of("gluten")));
    }

    @Test
    void replaceRejectsNonBlankElementReducingToZeroTokens() {
        assertRejectedAndProfileUnchanged(request("花生"));
        assertRejectedAndProfileUnchanged(request("!!"));
        assertRejectedAndProfileUnchanged(request(EMOJI));
        assertRejectedAndProfileUnchanged(request("lait", "!!", "gluten"));
    }

    @Test
    void replaceRejectionOfAnUnusableElementDoesNotRevealItsContent() {
        assertThatThrownBy(() -> service.replaceProfile(request("花生")))
                .isInstanceOf(InvalidProfileException.class)
                .hasMessageNotContaining("花生");
    }

    @Test
    void replaceRejectsMissingRequestOrMissingList() {
        assertRejectedAndProfileUnchanged(null);
        assertRejectedAndProfileUnchanged(new ProfileDto(null));
    }

    private void assertRejectedAndProfileUnchanged(ProfileDto invalid) {
        service.replaceProfile(request("arachide"));

        assertThatThrownBy(() -> service.replaceProfile(invalid)).isInstanceOf(InvalidProfileException.class);

        assertThat(service.readProfile().allergens()).containsExactly("arachide");
    }

    private static ProfileDto request(Object... allergens) {
        return new ProfileDto(new ArrayList<>(Arrays.asList(allergens)));
    }
}
