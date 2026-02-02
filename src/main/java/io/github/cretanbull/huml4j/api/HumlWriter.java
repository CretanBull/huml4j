package io.github.cretanbull.huml4j.api;

import io.github.cretanbull.huml4j.config.StringifyConfig;
import io.github.cretanbull.huml4j.internal.constants.RegexConstants;
import io.github.cretanbull.huml4j.internal.exceptions.HumlWriterException;

import java.math.BigDecimal;
import java.math.BigInteger;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Map;

import static io.github.cretanbull.huml4j.internal.constants.CharacterConstants.*;

/**
 * HUML writer that converts map objects to HUML formatted strings.
 */
public class HumlWriter {

    /**
     * Constructs a new {@code HumlWriter}.
     */
    public HumlWriter() {
    }

    /**
     * Converts a map object to its HUML string representation.
     *
     * @param obj the map to stringify
     * @param cfg the configuration for stringification (can be null)
     * @return the HUML formatted string
     */
    public String stringify(Map<String, Object> obj, StringifyConfig cfg) {
        List<String> lines = new ArrayList<>();
        if (cfg != null && cfg.includeVersion()) {
            lines.add("%HUML v0.2.0");
            lines.add("");
        }

        toValue(obj, 0, lines, true);
        lines.add("");
        return String.join("\n", lines);
    }

    private void toValue(Object value, int indent, List<String> lines, boolean isRootLevel) {
        switch (value) {
            case null -> {
                String newLastValues = lines.getLast() + "null";
                lines.set(lines.size() - 1, newLastValues);
            }
            case Boolean b -> {
                String newLastValues = lines.getLast() + value;
                lines.set(lines.size() - 1, newLastValues);
            }
            case Number number -> {
                String newLastValues = lines.getLast() + formatNumber(number);
                lines.set(lines.size() - 1, newLastValues);
            }
            case String s -> {
                toString(s, indent, lines);
            }
            case List list -> {
                toArray((List<Object>) value, indent, lines, isRootLevel);
            }
            case Map map -> {
                toObject((Map<String, Object>) value, indent, lines, isRootLevel);
            }
            default -> {
                throw new HumlWriterException("Unsupported value type: " + value.getClass().getName());
            }
        }
    }

    private String formatNumber(Number value) {
        if (value instanceof Byte
                || value instanceof Short
                || value instanceof Integer
                || value instanceof Long
                || value instanceof BigInteger) {
            return value.toString();
        }

        if (value instanceof BigDecimal) {
            return value.toString();
        }

        double num = value.doubleValue();
        if (Double.isNaN(num)) return "nan";
        if (num == Double.POSITIVE_INFINITY) return "inf";
        if (num == Double.NEGATIVE_INFINITY) return "-inf";

        return Double.toString(num);
    }


    private void toString(String value, int indent, List<String> lines) {
        if (value.contains(String.valueOf(NEWLINE))) {
            int keyIndent = indent - 2;
            int contentIndent = indent;

            String lastElement = lines.getLast() + TRIPLE_QUOTE;
            lines.set(lines.size() - 1, lastElement);
            List<String> splitLines = Arrays.asList(value.split(String.valueOf(NEWLINE)));

            if (splitLines.getLast().isEmpty()) {
                splitLines.removeLast();
            }

            for (String line : splitLines) {
                lines.add(String.valueOf(WHITE_SPACE).repeat(contentIndent) + line);
            }

            lines.add(String.valueOf(WHITE_SPACE).repeat(keyIndent) + TRIPLE_QUOTE);
        } else {
            lines.set(lines.size() - 1, lines.getLast() + jsonStringify(value));
        }
    }

    private void toArray(List<Object> array, int indent, List<String> lines, boolean isRootLevel) {
        if (array.isEmpty()) {
            lines.set(lines.size() - 1, lines.getLast() + "[]");
            return;
        }

        int itemIndent = isRootLevel ? 0 : indent;
        array.forEach((item) -> {
            lines.add(String.valueOf(WHITE_SPACE).repeat(itemIndent) + HYPHEN + WHITE_SPACE);
            if (isVector(item)) {
                String newLastElement = lines.getLast() + DOUBLE_COLON;
                lines.set(lines.size() - 1, newLastElement);
                toValue(item, indent + 2, lines, false);
            } else {
                toValue(item, indent, lines, false);
            }
        });
    }

    private void toObject(Map<String, Object> obj, int indent, List<String> lines, boolean isRootLevel) {
        var entries = new ArrayList<>(obj.entrySet());

        if (entries.isEmpty()) {
            // Append '{}' to the last line
            int lastIndex = lines.size() - 1;
            lines.set(lastIndex, lines.get(lastIndex) + "{}");
            return;
        }

        // Sort keys for deterministic output
        entries.sort(Map.Entry.comparingByKey());

        // For root-level objects, don't add extra indentation
        int keyIndent = isRootLevel ? 0 : indent;

        for (Map.Entry<String, Object> entry : entries) {
            writeKeyValuePair(entry.getKey(), entry.getValue(), keyIndent, lines);
        }
    }

    private void writeKeyValuePair(String key, Object value, int indent, List<String> lines) {
        lines.add(String.valueOf(WHITE_SPACE).repeat(indent) + quoteKey(key));

        boolean isVector = isVector(value);
        boolean isEmpty = isEmptyVector(value);
        int lastIndex = lines.size() - 1;

        if (isVector)
            lines.set(lastIndex, lines.get(lastIndex) + (isEmpty ? DOUBLE_COLON + WHITE_SPACE : DOUBLE_COLON));
        else
            lines.set(lastIndex, lines.get(lastIndex) + COLON + WHITE_SPACE);

        toValue(value, indent + 2, lines, false);
    }


    private boolean isVector(Object item) {
        return item instanceof List || item instanceof Map;
    }

    private boolean isEmptyVector(Object value) {
        if (value instanceof List<?> list) return list.isEmpty();
        if (value instanceof Map<?, ?> map) return map.isEmpty();
        return false;
    }


    private String quoteKey(String key) {
        return key.matches(RegexConstants.BARE_KEY_REGEX) ? key : jsonStringify(key);
    }

    private String jsonStringify(String value) {
        return "\"" + value
                .replace("\\", "\\\\")
                .replace("\"", "\\\"")
                .replace("\n", "\\n")
                .replace("\r", "\\r")
                .replace("\t", "\\t")
                + "\"";
    }

}
