package com.gremlinkitchen.backend.dto;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.List;

import org.junit.jupiter.api.Test;

/** The service layer reads allergens as typed texts while the DTO keeps the raw list for validation. */
class ProfileDtoTest {

    @Test
    void ofNamesKeepsTheNamesInOrder() {
        assertThat(ProfileDto.ofNames(List.of("lait", "gluten")).allergens()).containsExactly("lait", "gluten");
    }

    @Test
    void allergenNamesExposesTheTextsAsATypedList() {
        List<String> names = new ProfileDto(List.of("lait", "gluten")).allergenNames();

        assertThat(names).containsExactly("lait", "gluten");
    }

    @Test
    void allergenNamesOfAnEmptyProfileIsEmpty() {
        assertThat(ProfileDto.ofNames(List.of()).allergenNames()).isEmpty();
    }
}
