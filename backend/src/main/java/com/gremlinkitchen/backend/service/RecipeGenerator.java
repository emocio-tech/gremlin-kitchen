package com.gremlinkitchen.backend.service;

import com.gremlinkitchen.backend.dto.PantryResponse;
import com.gremlinkitchen.backend.model.RawGenerationResult;

/**
 * Single entry point to a language model for recipe generation (constitution principle II: "LLM
 * derrière une interface"). An implementation MUST NOT validate structure or pantry consistency,
 * and MUST NOT have any knowledge of the HTTP contract (feature 002): see
 * contracts/recipe-generator-interface.md.
 */
public interface RecipeGenerator {

    RawGenerationResult generate(PantryResponse pantry);
}
