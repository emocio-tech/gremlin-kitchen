package com.gremlinkitchen.backend.contract;

import java.io.IOException;
import java.nio.file.Path;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.node.ObjectNode;
import com.fasterxml.jackson.dataformat.yaml.YAMLMapper;
import com.networknt.schema.JsonSchema;
import com.networknt.schema.JsonSchemaFactory;
import com.networknt.schema.SpecVersion;

/**
 * Shared access to the frozen contract's schemas (contract/openapi.yaml), used by both
 * {@link ContractExamplesTest} and the generation feature's contract conformance test. Extracted
 * so neither duplicates schema loading (DRY, consignes globales).
 */
public final class ContractSchemas {

    public static final Path CONTRACT_DIR = Path.of("..", "contract");
    public static final Path EXAMPLES_DIR = CONTRACT_DIR.resolve("examples");

    private static final ObjectMapper JSON_MAPPER = new ObjectMapper();
    private static final JsonSchemaFactory SCHEMA_FACTORY = JsonSchemaFactory.getInstance(SpecVersion.VersionFlag.V202012);

    private ContractSchemas() {
    }

    public static JsonNode readOpenApiComponents() throws IOException {
        JsonNode openApi = new YAMLMapper().readTree(CONTRACT_DIR.resolve("openapi.yaml").toFile());
        return openApi.get("components");
    }

    public static JsonSchema schemaFor(String schemaName, JsonNode components) {
        ObjectNode root = JSON_MAPPER.createObjectNode();
        root.put("$schema", "https://json-schema.org/draft/2020-12/schema");
        root.put("$ref", "#/components/schemas/" + schemaName);
        root.set("components", components);
        return SCHEMA_FACTORY.getSchema(root);
    }
}
