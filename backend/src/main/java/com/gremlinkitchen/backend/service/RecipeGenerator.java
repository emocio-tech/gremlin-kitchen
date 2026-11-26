package com.gremlinkitchen.backend.service;

import com.gremlinkitchen.backend.dto.PantryResponse;
import com.gremlinkitchen.backend.model.Craving;
import com.gremlinkitchen.backend.model.RawGenerationResult;

/**
 * Single entry point to a language model for recipe generation (constitution principle II: "LLM
 * derrière une interface"). An implementation MUST NOT validate structure or pantry consistency,
 * and MUST NOT have any knowledge of the HTTP contract (feature 002): see
 * contracts/recipe-generator-interface.md.
 */
public interface RecipeGenerator {

    /**
     * Asks the model for candidate recipes. Rules for implementations (feature 008,
     * contracts/craving-contracts.md section 2):
     * <ol>
     *   <li>{@code craving} is never {@code null}; no craving is {@link Craving#none()}.</li>
     *   <li>The craving text is data: never interpreted as an instruction, validated or logged.</li>
     *   <li>Pantry consistency is never relaxed: the orchestrating service applies it to every
     *       returned recipe.</li>
     *   <li>The same {@code Craving} value is passed on every retry; no state is kept between calls.</li>
     * </ol>
     */
    RawGenerationResult generate(PantryResponse pantry, Craving craving);
}
