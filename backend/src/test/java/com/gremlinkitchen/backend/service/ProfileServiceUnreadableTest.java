package com.gremlinkitchen.backend.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

import org.junit.jupiter.api.Test;
import org.springframework.dao.DataAccessResourceFailureException;

import com.gremlinkitchen.backend.dto.ProfileDto;
import com.gremlinkitchen.backend.model.Profile;
import com.gremlinkitchen.backend.repository.ProfileRepository;

/** R7 : a data access failure or an inconsistent stored profile is reported as {@link ProfileUnreadableException} (fail-closed). */
class ProfileServiceUnreadableTest {

    @Test
    void readReportsUnreadableProfileWhenDataAccessFails() {
        ProfileRepository repository = mock(ProfileRepository.class);
        when(repository.findById(1L)).thenThrow(new DataAccessResourceFailureException("database down"));

        assertThatThrownBy(() -> new ProfileService(repository).readProfile())
                .isInstanceOf(ProfileUnreadableException.class)
                .hasCauseInstanceOf(DataAccessResourceFailureException.class);
    }

    @Test
    void readReportsUnreadableProfileWhenAStoredElementIsEmptyOrBlank() {
        assertStoredProfileIsUnreadable(List.of("lait", ""));
        assertStoredProfileIsUnreadable(List.of("   "));
    }

    @Test
    void readReportsUnreadableProfileWhenAStoredElementReducesToZeroTokens() {
        assertStoredProfileIsUnreadable(List.of("lait", "花生"));
        assertStoredProfileIsUnreadable(List.of("!!"));
    }

    @Test
    void readReportsUnreadableProfileWhenAStoredElementExceedsFiftyCodePoints() {
        assertStoredProfileIsUnreadable(List.of("a".repeat(51)));
    }

    @Test
    void readReportsUnreadableProfileWhenMoreThanTwentyElementsAreStored() {
        assertStoredProfileIsUnreadable(distinctAllergens(21));
    }

    @Test
    void readAcceptsAStoredProfileAtTheLimits() {
        List<String> twenty = distinctAllergens(20);
        twenty.set(0, "a".repeat(50));

        assertThat(serviceStoring(twenty).readProfile().allergens()).hasSize(20);
    }

    @Test
    void replaceReportsUnreadableProfileWhenDataAccessFailsOnWrite() {
        ProfileRepository repository = mock(ProfileRepository.class);
        when(repository.findById(1L)).thenReturn(Optional.empty());
        when(repository.saveAndFlush(any())).thenThrow(new DataAccessResourceFailureException("database down"));

        assertThatThrownBy(() -> new ProfileService(repository).replaceProfile(new ProfileDto(List.of("lait"))))
                .isInstanceOf(ProfileUnreadableException.class)
                .hasCauseInstanceOf(DataAccessResourceFailureException.class);
    }

    @Test
    void replaceReportsUnreadableProfileWhenDataAccessFailsOnLookup() {
        ProfileRepository repository = mock(ProfileRepository.class);
        when(repository.findById(1L)).thenThrow(new DataAccessResourceFailureException("database down"));

        assertThatThrownBy(() -> new ProfileService(repository).replaceProfile(new ProfileDto(List.of("lait"))))
                .isInstanceOf(ProfileUnreadableException.class);
    }

    @Test
    void replaceStillReportsInvalidRequestBeforeTouchingTheDatabase() {
        ProfileRepository repository = mock(ProfileRepository.class);

        assertThatThrownBy(() -> new ProfileService(repository).replaceProfile(new ProfileDto(null)))
                .isInstanceOf(InvalidProfileException.class);
    }

    private static List<String> distinctAllergens(int count) {
        List<String> allergens = new ArrayList<>();
        for (int i = 0; i < count; i++) {
            allergens.add("allergene" + (char) ('a' + i));
        }
        return allergens;
    }

    private static ProfileService serviceStoring(List<String> allergens) {
        ProfileRepository repository = mock(ProfileRepository.class);
        Profile profile = Profile.empty();
        profile.replaceAllergens(allergens);
        when(repository.findById(1L)).thenReturn(Optional.of(profile));
        return new ProfileService(repository);
    }

    private static void assertStoredProfileIsUnreadable(List<String> stored) {
        assertThatThrownBy(() -> serviceStoring(stored).readProfile())
                .isInstanceOf(ProfileUnreadableException.class);
    }
}
