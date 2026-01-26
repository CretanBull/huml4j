import com.humllang.huml4j.api.HumlParser;
import org.junit.jupiter.api.DynamicTest;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.TestFactory;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;

import java.io.IOException;
import java.math.BigInteger;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.stream.Stream;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.fail;

public class HumlParserTest {

    private static final ObjectMapper OBJECT_MAPPER = new ObjectMapper();

    @TestFactory
    Stream<DynamicTest> assertions() throws IOException {
        Path assertionsDir = Path.of("src/test/resources/huml-tests/assertions");
        try (Stream<Path> files = Files.list(assertionsDir)) {
            return files.filter(p -> p.toString().endsWith(".json")).flatMap(this::loadAssertionTests);
        }
    }

    private Stream<DynamicTest> loadAssertionTests(Path jsonFile) {
        try {
            List<Map<String, Object>> tests = OBJECT_MAPPER.readValue(Files.readString(jsonFile), List.class);
            List<DynamicTest> dynamicTests = new ArrayList<>();

            for (int i = 0; i < tests.size(); i++) {
                Map<String, Object> testCase = tests.get(i);
                String name = "line " + (i + 1) + ": " + testCase.get("name");
                String input = (String) testCase.get("input");
                boolean errorExpected = Boolean.TRUE.equals(testCase.get("error"));
                dynamicTests.add(DynamicTest.dynamicTest(name, () -> runAssertion(input, errorExpected)));
            }

            return dynamicTests.stream();
        } catch (Exception e) {
            throw new RuntimeException(e);
        }
    }

    private void runAssertion(String input, boolean errorExpected) {
        String failure = "";

        try {
            HumlParser humlParser = new HumlParser(input);
            Object result = humlParser.parse();

            if (errorExpected) {
                failure = "expected error but got none";
            }
        } catch (Exception e) {
            if (!errorExpected) {
                failure = "unexpected error: " + e.getMessage();
            }
        }

        if (!failure.isEmpty()) {
            fail(failure);
        }
    }

    /* ---------------------------------------------------------
     * Document tests (tests/documents/*.huml)
     * --------------------------------------------------------- */

    @TestFactory
    Stream<DynamicTest> documents() throws IOException {
        List<Path> humlFiles;
        Path documentsDir = Path.of("src/test/resources/huml-tests/documents");

        try (Stream<Path> files = Files.list(documentsDir)) {
            humlFiles = files.filter(p -> p.toString().endsWith(".huml")).toList();
        }

        if (humlFiles.isEmpty()) {
            throw new IllegalStateException("expected at least 1 huml file in tests/documents");
        }

        return humlFiles.stream().map(file -> DynamicTest.dynamicTest("testing " + file.getFileName(), () -> testDocument(file)));
    }

    private void testDocument(Path humlFile) throws IOException {
        String humlContent = Files.readString(humlFile);
        HumlParser humlParser = new HumlParser(humlContent);
        Object humlResult = humlParser.parse();
        Object normalizedHuml = normalizeToJson(humlResult);

        Path jsonFile = Path.of(humlFile.toString().replace(".huml", ".json"));
        Object jsonResult = OBJECT_MAPPER.readValue(Files.readString(jsonFile), Object.class);

        JsonNode expected = OBJECT_MAPPER.valueToTree(jsonResult);
        JsonNode actual = OBJECT_MAPPER.valueToTree(normalizedHuml);

        assertEquals(
                expected,
                actual,
                humlFile.getFileName() + " and " + jsonFile.getFileName() + " should be equal"
        );
    }

    /* ---------------------------------------------------------
     * Normalization logic
     * --------------------------------------------------------- */

    private Object normalizeToJson(Object data) {
        switch (data) {
            case null -> {
                return null;
            }
            case Map<?, ?> map -> {
                Map<String, Object> result = new LinkedHashMap<>();
                for (var entry : map.entrySet()) {
                    result.put(String.valueOf(entry.getKey()), normalizeToJson(entry.getValue()));
                }
                return result;
            }
            case List<?> list -> {
                List<Object> result = new ArrayList<>();
                for (Object val : list) {
                    result.add(normalizeToJson(val));
                }
                return result;
            }
            case BigInteger bigInt -> {
                return bigInt.longValue();
            }
            default -> {
            }
        }

        return data;
    }
}
