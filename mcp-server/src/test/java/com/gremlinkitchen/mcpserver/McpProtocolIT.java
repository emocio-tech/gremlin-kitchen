package com.gremlinkitchen.mcpserver;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.when;

import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.bean.override.mockito.MockitoBean;

import com.gremlinkitchen.mcpserver.client.GremlinKitchenApiClient;
import com.gremlinkitchen.mcpserver.dto.Profile;

import io.modelcontextprotocol.server.McpServerFeatures.SyncToolSpecification;
import io.modelcontextprotocol.spec.McpSchema.CallToolRequest;
import io.modelcontextprotocol.spec.McpSchema.CallToolResult;
import io.modelcontextprotocol.spec.McpSchema.TextContent;

/** Starts the MCP server with the real tool registration; the back end is mocked (no real LLM or HTTP call). */
@SpringBootTest(properties = {"spring.ai.mcp.server.stdio=false", "logging.file.name=target/mcp-server-it.log"})
class McpProtocolIT {

    private static final Set<String> EXPECTED_TOOLS = Set.of(
            "list_pantry_ingredients", "add_pantry_ingredient", "update_pantry_ingredient",
            "delete_pantry_ingredient", "list_allergens", "add_allergen", "remove_allergen");

    @Autowired
    @Qualifier("syncTools")
    private List<SyncToolSpecification> toolSpecifications;

    @MockitoBean
    private GremlinKitchenApiClient apiClient;

    @Test
    void exposesExactlyTheSevenDocumentedToolsWithDescriptions() {
        assertThat(toolSpecifications.stream().map(spec -> spec.tool().name()).collect(Collectors.toSet()))
                .isEqualTo(EXPECTED_TOOLS);
        assertThat(toolSpecifications).hasSize(7).allSatisfy(spec -> {
            assertThat(spec.tool().description()).isNotBlank();
            assertThat(spec.tool().inputSchema()).isNotNull();
        });
    }

    @Test
    void exposesNoRecipeToolAndNoBulkTool() {
        assertThat(toolSpecifications).noneSatisfy(spec ->
                assertThat(spec.tool().name()).containsAnyOf("recipe", "all", "bulk", "clear", "import"));
    }

    @Test
    void toolCallGoesThroughTheProtocolHandler() {
        when(apiClient.getProfile()).thenReturn(new Profile(List.of("gluten")));
        SyncToolSpecification listAllergens = toolSpecifications.stream()
                .filter(spec -> spec.tool().name().equals("list_allergens")).findFirst().orElseThrow();

        CallToolResult result = listAllergens.callHandler()
                .apply(null, new CallToolRequest("list_allergens", Map.of()));

        assertThat(result.isError()).isNotEqualTo(Boolean.TRUE);
        assertThat(result.content()).hasSize(1);
        assertThat(((TextContent) result.content().get(0)).text()).contains("gluten");
    }
}
