package com.gremlinkitchen.backend.service;

import org.springframework.ai.chat.client.ChatClient;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/**
 * Wires the production {@link RecipeGenerator} implementation (constitution principle II: callers
 * depend on the interface, never on {@link LlmProxyRecipeGenerator} directly).
 */
@Configuration
@EnableConfigurationProperties(GenerationProperties.class)
public class GenerationConfiguration {

    private static final String ALLERGEN_TABLE_RESOURCE = "allergen-table.txt";

    @Bean
    public RecipeGenerator recipeGenerator(ChatClient.Builder chatClientBuilder, GenerationProperties properties) {
        return new LlmProxyRecipeGenerator(chatClientBuilder, properties);
    }

    /** Second model (feature 016): same proxy as the generator, model chosen by {@code generation.corrector-model}. */
    @Bean
    public RecipeCorrector recipeCorrector(ChatClient.Builder chatClientBuilder, GenerationProperties properties) {
        return new LlmProxyRecipeCorrector(chatClientBuilder, properties);
    }

    /** Table des allergènes lue au démarrage ; un fichier mal formé fait échouer le démarrage. */
    @Bean
    AllergenTable allergenTable() {
        return AllergenTable.fromClasspath(ALLERGEN_TABLE_RESOURCE);
    }

    @Bean
    AllergenGuard allergenGuard(AllergenTable allergenTable) {
        return new AllergenGuard(new AllergenMatcher(allergenTable));
    }
}
