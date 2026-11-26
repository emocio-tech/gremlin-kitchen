package com.gremlinkitchen.backend.service;

import com.gremlinkitchen.backend.dto.PantryResponse;
import com.gremlinkitchen.backend.model.Craving;
import com.gremlinkitchen.backend.model.GenerationContext;
import com.gremlinkitchen.backend.model.RawGenerationResult;

/**
 * Single entry point to a language model for recipe generation (constitution principle II: "LLM
 * derrière une interface"). An implementation MUST NOT validate structure or pantry consistency,
 * and MUST NOT have any knowledge of the HTTP contract (feature 002): see
 * contracts/recipe-generator-interface.md.
 */
public interface RecipeGenerator {

    /**
     * Asks the model for candidate recipes. Rules for implementations (features 008 and 009,
     * contracts/craving-contracts.md section 2):
     * <ol>
     *   <li>{@code context.craving()} is never {@code null}; no craving is {@link Craving#none()}.</li>
     *   <li>The craving text is data: never interpreted as an instruction, validated or logged.</li>
     *   <li>Pantry consistency is never relaxed: the orchestrating service applies it to every
     *       returned recipe.</li>
     *   <li>The same {@code GenerationContext} value is passed on every retry; no state is kept
     *       between calls.</li>
     *   <li>{@code pantry} is already filtered of the ingredients matching a declared allergen; the
     *       allergens of the context are to be avoided. This signal is never sufficient: the
     *       back-end check remains the reference.</li>
     * </ol>
     *
     * @param pantry  usable ingredients (already filtered of the declared allergens)
     * @param context generation context (allergens to avoid, craving of the moment)
     */
    RawGenerationResult generate(PantryResponse pantry, GenerationContext context);
}
