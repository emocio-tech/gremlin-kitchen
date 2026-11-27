package com.gremlinkitchen.mcpserver.tool;

/** Failure of a tool call; the message (in French) is what the agent reads as the tool error. */
public class McpToolException extends RuntimeException {

    public McpToolException(String message) {
        super(message);
    }
}
