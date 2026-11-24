package com.gremlinkitchen.backend.contract;

import static org.assertj.core.api.Assertions.assertThat;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.node.ObjectNode;
import com.fasterxml.jackson.dataformat.yaml.YAMLMapper;
import com.networknt.schema.JsonSchema;
import com.networknt.schema.JsonSchemaFactory;
import com.networknt.schema.SpecVersion;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Set;
import java.util.stream.Collectors;
import java.util.stream.Stream;
import org.junit.jupiter.api.Test;

/**
 * Validates the shared contract examples (contract/examples) against the schemas of contract/openapi.yaml.
 * Files are read in place, never copied.
 */
class ContractExamplesTest {

    private static final Path CONTRACT_DIR = Path.of("..", "contract");
    private static final Path EXAMPLES_DIR = CONTRACT_DIR.resolve("examples");
    private static final List<String> EXCHANGE_SCHEMAS =
            List.of("Pantry", "GenerateRecipesRequest", "GenerateRecipesResponse", "ApiError");
    private static final int MINIMUM_INVALID_EXAMPLES = 8;

    private final ObjectMapper jsonMapper = new ObjectMapper();
    private final JsonSchemaFactory schemaFactory = JsonSchemaFactory.getInstance(SpecVersion.VersionFlag.V202012);

    @Test
    void everyExampleVerdictMatchesItsManifestEntry() throws IOException {
        JsonNode components = readOpenApiComponents();

        List<String> mismatches = readManifest().stream()
                .filter(entry -> isValid(entry, components) != entry.valid())
                .map(entry -> entry.file() + " expected valid=" + entry.valid())
                .toList();

        assertThat(mismatches).as("examples whose verdict differs from the manifest").isEmpty();
    }

    @Test
    void everyInvalidExampleDeclaresTheViolatedRule() throws IOException {
        List<String> withoutRule = invalidEntries().stream()
                .filter(entry -> entry.violatedRule() == null || entry.violatedRule().isBlank())
                .map(ManifestEntry::file)
                .toList();

        assertThat(withoutRule).as("invalid examples without violatedRule").isEmpty();
    }

    @Test
    void everyExchangeHasAtLeastOneValidExample() throws IOException {
        Set<String> schemasWithValidExample = readManifest().stream()
                .filter(ManifestEntry::valid)
                .map(ManifestEntry::schema)
                .collect(Collectors.toSet());

        assertThat(schemasWithValidExample).containsAll(EXCHANGE_SCHEMAS);
    }

    @Test
    void thereAreEnoughInvalidExamples() throws IOException {
        assertThat(invalidEntries()).hasSizeGreaterThanOrEqualTo(MINIMUM_INVALID_EXAMPLES);
    }

    @Test
    void everyManifestFileExists() throws IOException {
        List<String> missing = readManifest().stream()
                .map(ManifestEntry::file)
                .filter(file -> !Files.isRegularFile(EXAMPLES_DIR.resolve(file)))
                .toList();

        assertThat(missing).as("manifest files missing on disk").isEmpty();
    }

    @Test
    void everyExampleFileIsListedInTheManifest() throws IOException {
        Set<String> listed = readManifest().stream()
                .map(entry -> normalize(entry.file()))
                .collect(Collectors.toSet());

        Set<String> onDisk = Stream.of("valid", "invalid")
                .flatMap(this::filesUnder)
                .collect(Collectors.toSet());

        assertThat(onDisk).as("example files absent from the manifest").isSubsetOf(listed);
    }

    private Stream<String> filesUnder(String directoryName) {
        Path directory = EXAMPLES_DIR.resolve(directoryName);
        try (Stream<Path> files = Files.list(directory)) {
            return files.filter(Files::isRegularFile)
                    .map(path -> normalize(EXAMPLES_DIR.relativize(path).toString()))
                    .toList()
                    .stream();
        } catch (IOException e) {
            throw new IllegalStateException("Cannot list " + directory, e);
        }
    }

    private static String normalize(String file) {
        return file.replace('\\', '/');
    }

    private List<ManifestEntry> invalidEntries() throws IOException {
        return readManifest().stream().filter(entry -> !entry.valid()).toList();
    }

    private List<ManifestEntry> readManifest() throws IOException {
        JsonNode manifest = jsonMapper.readTree(EXAMPLES_DIR.resolve("manifest.json").toFile());
        return Stream.iterate(0, index -> index + 1)
                .limit(manifest.size())
                .map(manifest::get)
                .map(ContractExamplesTest::toEntry)
                .toList();
    }

    private static ManifestEntry toEntry(JsonNode node) {
        JsonNode rule = node.get("violatedRule");
        return new ManifestEntry(
                node.get("file").asText(),
                node.get("schema").asText(),
                node.get("valid").asBoolean(),
                rule == null || rule.isNull() ? null : rule.asText());
    }

    private JsonNode readOpenApiComponents() throws IOException {
        JsonNode openApi = new YAMLMapper().readTree(CONTRACT_DIR.resolve("openapi.yaml").toFile());
        return openApi.get("components");
    }

    private boolean isValid(ManifestEntry entry, JsonNode components) {
        JsonNode example;
        try {
            example = jsonMapper.readTree(EXAMPLES_DIR.resolve(entry.file()).toFile());
        } catch (IOException notJson) {
            return false;
        }
        return schemaFor(entry.schema(), components).validate(example).isEmpty();
    }

    private JsonSchema schemaFor(String schemaName, JsonNode components) {
        ObjectNode root = jsonMapper.createObjectNode();
        root.put("$schema", "https://json-schema.org/draft/2020-12/schema");
        root.put("$ref", "#/components/schemas/" + schemaName);
        root.set("components", components);
        return schemaFactory.getSchema(root);
    }

    private record ManifestEntry(String file, String schema, boolean valid, String violatedRule) {}
}
