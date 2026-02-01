package io.github.cretanbull.huml4j.api;

import io.github.cretanbull.huml4j.config.StringifyConfig;
import org.junit.jupiter.api.Test;
import tools.jackson.databind.DeserializationFeature;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;
import tools.jackson.databind.json.JsonMapper;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;

public class HumlWriterTest {

    private static final ObjectMapper OBJECT_MAPPER = JsonMapper.builder()
            .enable(DeserializationFeature.USE_LONG_FOR_INTS)
            .enable(DeserializationFeature.USE_BIG_DECIMAL_FOR_FLOATS)
            .build();

    @Test
    void testEncodeDoc() throws IOException {
        // Read source data as HUML.
        Path humlFilePath = Path.of("src/test/resources/huml-tests/documents/mixed.huml");
        String humlContent = Files.readString(humlFilePath);
        HumlParser humlParser = new HumlParser(humlContent);
        Object resHuml = humlParser.parse();

        // Marshal it back to HUML.
        HumlWriter humlWriter = new HumlWriter();
        StringifyConfig config = new StringifyConfig(true);
        String encoded = humlWriter.stringify((Map<String, Object>) resHuml, config);

        // Read it again using the HUML parser.
        HumlParser humlParserConverted = new HumlParser(encoded);
        Object resHumlConverted = humlParserConverted.parse();
        JsonNode out = OBJECT_MAPPER.readTree(OBJECT_MAPPER.writeValueAsString(resHumlConverted));

        // Read test.json and parse it.
        Path jsonFilePath = Path.of("src/test/resources/huml-tests/documents/mixed.json");
        String jsonContent = Files.readString(jsonFilePath);
        JsonNode resJson = OBJECT_MAPPER.readTree(jsonContent);

        // Deep compare both.
        assertEquals(
                resJson,
                out,
                "mixed.huml and mixed.json should be deeply equal"
        );
    }
}
