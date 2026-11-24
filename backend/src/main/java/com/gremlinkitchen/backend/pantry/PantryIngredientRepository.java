package com.gremlinkitchen.backend.pantry;

import org.springframework.data.jpa.repository.JpaRepository;

interface PantryIngredientRepository extends JpaRepository<PantryIngredient, Long> {
}
