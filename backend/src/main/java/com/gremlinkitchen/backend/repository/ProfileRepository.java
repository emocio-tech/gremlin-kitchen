package com.gremlinkitchen.backend.repository;

import org.springframework.data.jpa.repository.JpaRepository;

import com.gremlinkitchen.backend.model.Profile;

public interface ProfileRepository extends JpaRepository<Profile, Long> {
}
