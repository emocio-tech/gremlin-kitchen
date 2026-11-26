package com.gremlinkitchen.backend.repository;

import org.springframework.data.jpa.repository.JpaRepository;

import com.gremlinkitchen.backend.model.PantryIngredient;

public interface PantryIngredientRepository extends JpaRepository<PantryIngredient, Long> {

    boolean existsByNormalizedName(String normalizedName);

    boolean existsByNormalizedNameAndIdNot(String normalizedName, Long id);
}
