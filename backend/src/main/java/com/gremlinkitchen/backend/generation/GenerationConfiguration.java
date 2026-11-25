package com.gremlinkitchen.backend.generation;

import org.springframework.ai.chat.client.ChatClient;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import com.gremlinkitchen.backend.generation.llmproxy.LlmProxyRecipeGenerator;
import com.gremlinkitchen.backend.generation.spi.RecipeGenerator;

/**
 * Wires the production {@link RecipeGenerator} implementation (constitution principle II: callers
 * depend on the interface, never on {@link LlmProxyRecipeGenerator} directly).
 */
@Configuration
@EnableConfigurationProperties(GenerationProperties.class)
public class GenerationConfiguration {

    @Bean
    public RecipeGenerator recipeGenerator(ChatClient.Builder chatClientBuilder, GenerationProperties properties) {
        return new LlmProxyRecipeGenerator(chatClientBuilder, properties);
    }
}
