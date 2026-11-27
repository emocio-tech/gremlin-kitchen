package com.gremlinkitchen.backend.service;

import java.util.List;

import com.gremlinkitchen.backend.dto.PantryResponse;
import com.gremlinkitchen.backend.model.GenerationContext;
import com.gremlinkitchen.backend.model.RawCorrectionResult;
import com.gremlinkitchen.backend.model.RejectedRecipe;

/**
 * Single entry point to a second language model that repairs recipes rejected by the back-end checks
 * (constitution principle II: "LLM derrière une interface"). Like {@link RecipeGenerator}, an
 * implementation MUST NOT validate anything itself: the orchestrating service revalidates every
 * corrected recipe with all the existing checks. See contracts/recipe-corrector-interface.md.
 */
public interface RecipeCorrector {

    /**
     * Asks the model to correct rejected recipes with minimal modifications, keeping the same recipe.
     * The caller guarantees at most one call per generation request.
     *
     * @param rejectedRecipes one or more rejected recipes, each with its reason and faulty value
     * @param pantry          the pantry used for the generation
     * @param context         generation context (declared allergens; the craving is data, never logged)
     * @return corrected recipes to revalidate, or a technical failure
     */
    RawCorrectionResult correct(List<RejectedRecipe> rejectedRecipes, PantryResponse pantry, GenerationContext context);
}
