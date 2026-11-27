package com.gremlinkitchen.backend.controller;

import org.springframework.web.bind.annotation.CrossOrigin;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RestController;

import com.gremlinkitchen.backend.dto.ProfileDto;
import com.gremlinkitchen.backend.service.ProfileService;

/** Exposition du profil (lecture et remplacement) conformément au contrat d'API figé. */
@RestController
class ProfileController {

    private final ProfileService profileService;

    ProfileController(ProfileService profileService) {
        this.profileService = profileService;
    }

    @CrossOrigin(origins = "http://localhost:4200")
    @GetMapping("/api/profile")
    ProfileDto readProfile() {
        return profileService.readProfile();
    }

    /** Le corps est facultatif côté Spring pour que son absence arrive au service et finisse en 400. */
    @CrossOrigin(origins = "http://localhost:4200")
    @PutMapping("/api/profile")
    ProfileDto replaceProfile(@RequestBody(required = false) ProfileDto request) {
        return profileService.replaceProfile(request);
    }
}
