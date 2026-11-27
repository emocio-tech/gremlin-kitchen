package com.gremlinkitchen.mcpserver.tool;

import java.util.function.Supplier;

import com.gremlinkitchen.mcpserver.client.ApiErrorTranslator;
import com.gremlinkitchen.mcpserver.client.GremlinKitchenApiClient;

/** Shared back-end call wrapping for MCP tool classes: lets a tool-specific error pass through,
 * translates any other failure into a readable {@link McpToolException}. */
abstract class AbstractMcpTool {

    protected final GremlinKitchenApiClient client;
    private final ApiErrorTranslator translator;

    protected AbstractMcpTool(GremlinKitchenApiClient client, ApiErrorTranslator translator) {
        this.client = client;
        this.translator = translator;
    }

    /** @param invalidRequestMessage what to tell the agent when the back end reports a 400, in this tool's domain. */
    protected <T> T call(Supplier<T> backCall, String invalidRequestMessage) {
        try {
            return backCall.get();
        } catch (McpToolException e) {
            throw e;
        } catch (RuntimeException e) {
            throw new McpToolException(translator.translate(e, invalidRequestMessage));
        }
    }
}
