package com.gremlinkitchen.mcpserver;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import com.gremlinkitchen.mcpserver.client.ApiErrorTranslator;
import com.gremlinkitchen.mcpserver.client.GremlinKitchenApiClient;
import com.gremlinkitchen.mcpserver.tool.AllergenTools;
import com.gremlinkitchen.mcpserver.tool.PantryTools;

/**
 * Registers the MCP tool classes. The Spring AI MCP server starter scans every bean holding
 * {@code @McpTool} methods, so exposing a new tool class is one more {@code @Bean} method here.
 */
@Configuration(proxyBeanMethods = false)
class McpToolsConfiguration {

    @Bean
    PantryTools pantryTools(GremlinKitchenApiClient client, ApiErrorTranslator translator) {
        return new PantryTools(client, translator);
    }

    @Bean
    AllergenTools allergenTools(GremlinKitchenApiClient client, ApiErrorTranslator translator) {
        return new AllergenTools(client, translator);
    }
}
