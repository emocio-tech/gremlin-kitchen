package com.gremlinkitchen.backend.service;

import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import org.junit.jupiter.api.Test;
import org.springframework.dao.DataAccessResourceFailureException;

import com.gremlinkitchen.backend.repository.ProfileRepository;

/** R7 : a data access failure on read is reported as {@link ProfileUnreadableException} (fail-closed). */
class ProfileServiceUnreadableTest {

    @Test
    void readReportsUnreadableProfileWhenDataAccessFails() {
        ProfileRepository repository = mock(ProfileRepository.class);
        when(repository.findById(1L)).thenThrow(new DataAccessResourceFailureException("database down"));

        assertThatThrownBy(() -> new ProfileService(repository).readProfile())
                .isInstanceOf(ProfileUnreadableException.class)
                .hasCauseInstanceOf(DataAccessResourceFailureException.class);
    }
}
