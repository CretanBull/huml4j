package io.github.cretanbull.huml4j.api;

import io.github.cretanbull.huml4j.internal.enums.DataType;
import io.github.cretanbull.huml4j.internal.exceptions.HumlParserException;
import io.github.cretanbull.huml4j.internal.exceptions.UnsupportedVersionException;

import java.math.BigDecimal;
import java.math.BigInteger;
import java.util.*;
import java.util.function.Supplier;

import static io.github.cretanbull.huml4j.internal.constants.CharacterConstants.*;
import static io.github.cretanbull.huml4j.internal.constants.NumericConstants.*;
import static io.github.cretanbull.huml4j.internal.constants.OperatorConstants.*;
import static io.github.cretanbull.huml4j.internal.constants.VersionConstants.*;
import static io.github.cretanbull.huml4j.internal.utils.StringUtils.substring;

/**
 * A parser for HUML (Human-Usable Markup Language) documents.
 */
public class HumlParser {

    private final String data;
    private int currentLine;
    private int currentPosition;

    /**
     * Constructs a HumlParser with the given HUML document data.
     *
     * @param data the HUML document as a string
     */
    public HumlParser(String data) {
        this.data = data;
        this.currentPosition = 0;
        this.currentLine = 0;
    }

    /**
     * Parses the HUML document and returns the root object.
     *
     * @return the parsed root object (scalar, list, or map)
     * @throws RuntimeException            if the document is null or empty
     * @throws HumlParserException         if the document structure is invalid, including:
     *                                     - empty documents
     *                                     - root elements with indentation
     *                                     - invalid root indicators ('::' or ':' without key-value pair)
     * @throws UnsupportedVersionException if the document version is not supported
     */
    public Object parse() {
        if (data == null || data.isEmpty()) {
            throw new RuntimeException("empty document is undefined");
        }

        checkVersion();
        skipBlankLines();

        if (isEndOfDocument()) {
            throw new HumlParserException("empty doc is undefined", currentLine);
        }

        if (getCurrentIndent() != 0) {
            throw new HumlParserException("root element must not be indented", currentLine);
        }

        if (peekString(DOUBLE_COLON)) {
            throw new HumlParserException("'::' indicator not allowed at document root", currentLine);
        }

        if (peekString(String.valueOf(COLON)) && !hasKeyValuePair()) {
            throw new HumlParserException("':' indicator not allowed at document root", currentLine);
        }

        return getHandler().get();
    }

    private void checkVersion() {
        if (peekString(VERSION_HEADER)) {
            moveCursorBy(5);

            if (!isEndOfDocument() && data.charAt(currentPosition) == WHITE_SPACE) {
                moveCursorBy(1);

                int startPosition = currentPosition;
                while (!isEndOfDocument() && !ESCAPE_CHARS.contains(data.charAt(currentPosition))) {
                    currentPosition++;
                }

                if (currentPosition > startPosition) {
                    String version = substring(data, startPosition, currentPosition);
                    if (!version.equalsIgnoreCase(VERSION_NUMBER)) {
                        throw new UnsupportedVersionException(version);
                    }
                }
            }

            consumeLine();
        }
    }

    private Supplier<Object> getHandler() {
        DataType rootType = getRootType();
        return switch (rootType) {
            case DataType.INLINE_DICT -> () -> assertRootEnd(
                    parseInlineVectorContents(DataType.INLINE_DICT),
                    "root inline dict"
            );

            case DataType.MULTILINE_DICT -> () -> parseMultilineDict(0);

            case DataType.EMPTY_LIST -> () -> {
                moveCursorBy(2);
                consumeLine();
                return assertRootEnd(List.of(), "root list");
            };

            case DataType.EMPTY_DICT -> () -> {
                moveCursorBy(2);
                consumeLine();
                return assertRootEnd(Map.of(), "root dict");
            };


            case DataType.MULTILINE_LIST -> () -> parseMultilineList(0);

            case DataType.INLINE_LIST -> () -> assertRootEnd(
                    parseInlineVectorContents(DataType.INLINE_LIST),
                    "root inline list"
            );

            case DataType.SCALAR -> () -> {
                var val = parseValue(0);
                consumeLine();
                return assertRootEnd(val, "root scalar value");
            };
        };
    }

    private DataType getRootType() {
        if (hasKeyValuePair()) {
            return hasInlineDictAtRoot() ? DataType.INLINE_DICT : DataType.MULTILINE_DICT;
        }

        Map<Supplier<Boolean>, DataType> rootTypeMap = new HashMap<>() {{
            put(() -> peekString("[]"), DataType.EMPTY_LIST);
            put(() -> peekString("{}"), DataType.EMPTY_DICT);
            put(() -> peekChar(currentPosition) == HYPHEN, DataType.MULTILINE_LIST);
            put(() -> hasInlineListAtRoot(), DataType.INLINE_LIST);
        }};

        for (Map.Entry<Supplier<Boolean>, DataType> entry : rootTypeMap.entrySet()) {
            if (entry.getKey().get()) return entry.getValue();
        }

        return DataType.SCALAR;
    }

    private <T> T assertRootEnd(T value, String description) {
        skipBlankLines();
        if (!isEndOfDocument()) {
            throw new HumlParserException(String.format("unexpected content after %s", description), currentLine);
        }
        return value;
    }

    private Object parseMultilineDict(int indent) {
        Map<String, Object> out = new LinkedHashMap<>();

        while (true) {
            skipBlankLines();
            if (isEndOfDocument()) break;

            int curIndent = getCurrentIndent();
            if (curIndent < indent) break; // De-indented, dict ends.
            if (curIndent != indent) {
                throw new HumlParserException(String.format("bad indent %d, expected %d", curIndent, indent), currentLine);
            }
            if (!isKeyStart()) {
                throw new HumlParserException(String.format("invalid character '%s', expected key", data.charAt(currentPosition)), currentLine);
            }

            String key = parseKey();
            if (out.containsKey(key)) {
                throw new HumlParserException(String.format("duplicate key '%s' in dict", key), currentLine);
            }

            Object val;
            String indicator = parseIndicator();

            if (indicator.equalsIgnoreCase(String.valueOf(COLON))) {
                // Scalar value on same line.
                assertSpace("after ':'");

                // Check if multiline string before parsing (they consume their own newlines).
                boolean isMultiline = peekString(TRIPLE_QUOTE);
                val = parseValue(curIndent);
                if (!isMultiline) consumeLine();
            } else {
                val = parseVector(curIndent + 2);
            }

            out.put(key, val);
        }

        return out;
    }

    private Object parseMultilineList(int indent) {
        List<Object> out = new ArrayList<>();

        while (true) {
            skipBlankLines();
            if (isEndOfDocument()) break;

            int curIndent = getCurrentIndent();
            if (curIndent < indent) break;

            if (curIndent != indent) {
                throw new HumlParserException(String.format("bad indent %d, expected %d", curIndent, indent), currentLine);
            }

            if (peekChar(currentPosition) != HYPHEN) break;

            moveCursorBy(1);
            assertSpace("after '-'");

            Object val;
            if (peekString(DOUBLE_COLON)) {
                // Nested vector.
                moveCursorBy(2);
                val = parseVector(curIndent + 2);
            } else {
                // Scalar value.
                val = parseValue(curIndent);
                consumeLine();
            }

            out.add(val);
        }

        return out;
    }

    private DataType getMultilineVectorType(int indent) {
        skipBlankLines();

        if (isEndOfDocument()) {
            throw new HumlParserException("ambiguous empty vector after '::'. Use [] or {}.", currentLine);
        }

        int curIndent = getCurrentIndent();
        if (curIndent < indent) {
            throw new HumlParserException("ambiguous empty vector after '::'. Use [] or {}.", currentLine);
        }

        return data.charAt(currentPosition) == HYPHEN ? DataType.MULTILINE_LIST : DataType.MULTILINE_DICT;
    }

    private Object parseVector(int indent) {
        // Save position to check for multiline vs inline.
        int startPos = currentPosition;
        skipSpaces();

        // Multiline vector if followed by newline/comment.
        if (isEndOfDocument() || data.charAt(currentPosition) == NEWLINE || data.charAt(currentPosition) == HASH) {
            currentPosition = startPos;
            consumeLine();

            DataType vectorType = getMultilineVectorType(indent);
            return vectorType == DataType.MULTILINE_LIST ? parseMultilineList(indent) : parseMultilineDict(indent);
        }

        // Inline vector requires exactly one space after ::.
        currentPosition = startPos;
        assertSpace("after '::'");

        return parseInlineVector();
    }

    private Object parseInlineVector() {
        // Check for empty inline list or dict
        if (peekString("[]")) {
            moveCursorBy(2);
            consumeLine();
            return List.of();
        }

        if (peekString("{}")) {
            moveCursorBy(2);
            consumeLine();
            return Map.of();
        }

        return hasInlineDict() ?
                parseInlineVectorContents(DataType.INLINE_DICT) :
                parseInlineVectorContents(DataType.INLINE_LIST);
    }

    private Object parseInlineVectorContents(DataType dataType) {
        var result = dataType == DataType.INLINE_DICT ? new LinkedHashMap<>() : new ArrayList<>();
        boolean isFirst = true;

        while (!isEndOfDocument()
                && data.charAt(currentPosition) != NEWLINE
                && data.charAt(currentPosition) != HASH
        ) {
            if (!isFirst) expectComma();
            isFirst = false;

            if (dataType == DataType.INLINE_DICT) {
                String key = parseKey();

                if (isEndOfDocument() || data.charAt(currentPosition) != COLON) {
                    throw new HumlParserException("expected ':' in inline dict", currentLine);
                }

                moveCursorBy(1);
                assertSpace("in inline dict");

                if (((HashMap<String, Object>) result).containsKey(key)) {
                    throw new HumlParserException(String.format("duplicate key '%s' in dict", key), currentLine);
                }
                Object value = parseValue(0);
                ((Map<String, Object>) result).put(key, value);

            } else if (dataType == DataType.INLINE_LIST) {
                ((List<Object>) result).add(parseValue(0));
            }

            if (!isEndOfDocument() && data.charAt(currentPosition) == WHITE_SPACE) {
                int nextCharPos = currentPosition + 1;
                while (nextCharPos < data.length() && data.charAt(nextCharPos) == WHITE_SPACE) {
                    nextCharPos++;
                }
                if (nextCharPos < data.length() && data.charAt(nextCharPos) == COMMA) {
                    skipSpaces();
                } else {
                    break;
                }
            }
        }

        consumeLine();
        return result;
    }

    private String parseKey() {
        skipSpaces();

        if (peekChar(currentPosition) == DOUBLE_QUOTE) {
            return parseString();
        } else if (!isKeyStart()) {
            throw new HumlParserException(String.format("invalid character '%s', expected key", data.charAt(currentPosition)), currentLine);
        }

        int startPosition = currentPosition;
        while (!isEndOfDocument() && (isAlphaNumeric(data.charAt(currentPosition))
                || data.charAt(currentPosition) == HYPHEN
                || data.charAt(currentPosition) == UNDERSCORE)) {
            currentPosition++;
        }

        if (currentPosition == startPosition) {
            throw new HumlParserException("expected a key", currentLine);
        }

        return substring(data, startPosition, currentPosition);
    }

    private String parseIndicator() {
        if (isEndOfDocument() || data.charAt(currentPosition) != COLON) {
            throw new HumlParserException("expected ':' or '::' after key", currentLine);
        }

        moveCursorBy(1);
        if (!isEndOfDocument() && data.charAt(currentPosition) == COLON) {
            moveCursorBy(1);
            return DOUBLE_COLON;
        }

        return String.valueOf(COLON);
    }

    private Object parseValue(int keyIndent) {
        if (isEndOfDocument()) {
            throw new HumlParserException("unexpected end of input, expected a value", currentLine);
        }

        char c = data.charAt(currentPosition);
        if (c == DOUBLE_QUOTE) {
            return peekString(TRIPLE_QUOTE) ? parseMultilineString(keyIndent) : parseString();
        }

        for (Map<String, Object> specialValueMap : SPECIAL_VALUES) {
            for (Map.Entry<String, Object> entry : specialValueMap.entrySet()) {
                if (peekString(entry.getKey())) {
                    moveCursorBy(entry.getKey().length());
                    return entry.getValue();
                }
            }
        }

        if (c == PLUS_OPERATOR) {
            moveCursorBy(1);
            if (peekString("inf")) {
                moveCursorBy(3);
                return Double.POSITIVE_INFINITY;
            }

            if (isDigit(peekChar(currentPosition))) {
                currentPosition--;
                return parseNumber();
            }
            throw new HumlParserException("invalid value after '+'", currentLine);
        }

        if (c == MINUS_OPERATOR) {
            moveCursorBy(1);
            if (peekString("inf")) {
                moveCursorBy(3);
                return Double.NEGATIVE_INFINITY;
            }

            if (isDigit(peekChar(currentPosition))) {
                currentPosition--;
                return parseNumber();
            }
            throw new HumlParserException("invalid value after '-'", currentLine);
        }

        if (isDigit(c)) {
            return parseNumber();
        }

        throw new HumlParserException(String.format("unexpected character '%s' when parsing value", c), currentLine);
    }

    private String parseString() {
        // Skip the opening double quote
        moveCursorBy(1);
        StringBuilder result = new StringBuilder();

        while (!isEndOfDocument()) {
            char c = data.charAt(currentPosition);
            if (c == DOUBLE_QUOTE) {
                moveCursorBy(1);
                return result.toString();
            }

            if (c == NEWLINE) {
                throw new HumlParserException("newlines not allowed in single-line strings", currentLine);
            }

            if (c == DOUBLE_FORWARD_SLASH) {
                moveCursorBy(1);
                if (isEndOfDocument()) {
                    throw new HumlParserException("incomplete escape sequence", currentLine);
                }

                char esc = data.charAt(currentPosition);
                if (ESCAPE_CHARS_MAP.containsKey(esc)) {
                    result.append(ESCAPE_CHARS_MAP.get(esc));
                } else {
                    throw new HumlParserException(String.format("invalid escape character '\\%s'", esc), currentLine);
                }
            } else {
                result.append(c);
            }

            moveCursorBy(1);
        }

        throw new HumlParserException("unclosed string", currentLine);
    }

    // Parses """ (preserves preceding space) multiline strings.
    private String parseMultilineString(int keyIndent) {
        String delimiter = substring(data, currentPosition, currentPosition + 3);
        moveCursorBy(3);
        consumeLine();

        List<String> lines = new ArrayList<>();
        while (!isEndOfDocument()) {
            int lineStartPosition = currentPosition;
            int lineIndent = 0;

            while (!isEndOfDocument() && data.charAt(currentPosition) == WHITE_SPACE) {
                lineIndent++;
                currentPosition++;
            }

            if (peekString(delimiter)) {
                if (lineIndent != keyIndent) {
                    throw new HumlParserException(String.format("multiline closing delimiter must be at same indentation as the key (%s) spaces", keyIndent), currentLine);
                }

                moveCursorBy(3);
                consumeLine();

                return String.join(String.valueOf(NEWLINE), lines);
            }

            currentPosition = lineStartPosition;
            String lineContent = consumeLineContent();
            lines.add(processLine(lineContent, keyIndent));
        }

        throw new HumlParserException("unclosed multiline string", currentLine);
    }


    private Number parseNumber() {
        int start = currentPosition;

        char c = peekChar(currentPosition);
        if (c == PLUS_OPERATOR || c == MINUS_OPERATOR) {
            moveCursorBy(1);
        }

        // Check for special bases
        for (Map<String, Number> entry : NUMBER_BASE_PREFIXES) {
            for (Map.Entry<String, Number> prefixEntry : entry.entrySet()) {
                String prefix = prefixEntry.getKey();
                Number base = prefixEntry.getValue();

                if (peekString(prefix)) {
                    return parseBase(start, base, prefix);
                }
            }
        }

        boolean isFloat = false;
        while (!isEndOfDocument()) {
            c = data.charAt(currentPosition);

            if (isDigit(c) || c == UNDERSCORE) {
                moveCursorBy(1);
            } else if (c == FULL_STOP) {
                isFloat = true;
                moveCursorBy(1);
            } else if (String.valueOf(c).equalsIgnoreCase("e")) {
                isFloat = true;
                moveCursorBy(1);
                if (List.of(PLUS_OPERATOR, MINUS_OPERATOR).contains(peekChar(currentPosition))) {
                    moveCursorBy(1);
                }
            } else {
                break;
            }
        }

        String numStr = substring(data, start, currentPosition).replace("_", "");
        BigDecimal bd = new BigDecimal(numStr);

        if (isFloat) {
            bd = bd.stripTrailingZeros();
            if (bd.scale() <= 0) {
                try {
                    return bd.longValueExact();
                } catch (ArithmeticException _) {
                    return bd;
                }
            }

            return bd;
        }
        BigInteger bi = bd.toBigIntegerExact();
        if (bi.bitLength() <= 31) return bi.intValue();
        if (bi.bitLength() <= 63) return bi.longValue();
        return bi;
    }

    // Parses numbers in non-decimal bases.
    private Number parseBase(int start, Number base, String prefix) {
        moveCursorBy(prefix.length());
        int numStart = currentPosition;

        // Define validators for different bases
        Map<Integer, java.util.function.Predicate<Character>> validators = Map.of(
                16, this::isHex,                // Hexadecimal
                8, c -> c >= '0' && c <= '7',   // Octal
                2, c -> c == '0' || c == '1'    // Binary
        );

        java.util.function.Predicate<Character> isValid = validators.get(base.intValue());

        while (!isEndOfDocument() && isValid.test(data.charAt(currentPosition))) {
            moveCursorBy(1);
        }

        if (currentPosition == numStart) {
            throw new HumlParserException("invalid number literal, requires digits after prefix", currentLine);
        }

        int sign = data.charAt(start) == MINUS_OPERATOR ? -1 : 1;
        String numStr = substring(data, numStart, currentPosition).replaceAll(String.valueOf(UNDERSCORE), "");
        return sign * Long.parseLong(numStr, base.intValue());
    }

    private void skipBlankLines() {
        while (!isEndOfDocument()) {
            int lineStart = currentPosition;
            skipSpaces();

            if (isEndOfDocument()) {
                if (currentPosition > lineStart) {
                    throw new HumlParserException("trailing spaces are not allowed", currentLine);
                }
                return;
            }

            if (!List.of(NEWLINE, HASH).contains(data.charAt(currentPosition))) {
                return; // Since content is found
            }

            if (data.charAt(currentPosition) == NEWLINE && currentPosition > lineStart) {
                throw new HumlParserException("trailing spaces are not allowed", currentLine);
            }

            currentPosition = lineStart;
            consumeLine();
        }
    }

    private void consumeLine() {
        int contentStart = currentPosition;
        skipSpaces();

        if (isEndOfDocument() || data.charAt(currentPosition) == NEWLINE) {
            if (currentPosition > contentStart) {
                throw new HumlParserException("a trailing new line characters are not allowed", currentLine);
            }
        } else if (data.charAt(currentPosition) == HASH) {
            if (currentPosition == contentStart && getCurrentIndent() != currentPosition - lineStart()) {
                throw new HumlParserException("a value must be separated from an inline comment by a space", currentLine);
            }

            currentPosition++;
            if (!isEndOfDocument() && !List.of(WHITE_SPACE, NEWLINE).contains(data.charAt(currentPosition))) {
                throw new HumlParserException("comment hash '#' must be followed by a space", currentLine);
            }
        } else {
            throw new HumlParserException("unexpected content at end of line", currentLine);
        }

        String remLine = substring(data, currentPosition, data.indexOf(NEWLINE, currentPosition));
        if (remLine.endsWith(String.valueOf(WHITE_SPACE)) && !remLine.isEmpty()) {
            throw new HumlParserException("trailing spaces are not allowed", currentLine);
        }

        int nextNewLine = data.indexOf(NEWLINE, currentPosition);
        if (nextNewLine != -1) {
            currentPosition = nextNewLine + 1;
            currentLine++;
        } else {
            currentPosition = data.length();
        }
    }

    private String consumeLineContent() {
        int contentStart = currentPosition;
        int nextNewLine = data.indexOf(NEWLINE, currentPosition);
        if (nextNewLine == -1) {
            String content = substring(data, contentStart);
            currentPosition = data.length();
            return content;
        }

        String content = substring(data, contentStart, nextNewLine);
        currentPosition = nextNewLine + 1;
        currentLine++;
        return content;
    }

    private void assertSpace(String context) {
        if (isEndOfDocument() || data.charAt(currentPosition) != WHITE_SPACE) {
            throw new HumlParserException(String.format("expected single space %s", context), currentLine);
        }

        moveCursorBy(1);

        if (!isEndOfDocument() && data.charAt(currentPosition) == WHITE_SPACE) {
            throw new HumlParserException(String.format("expected single space %s, found multiple", context), currentLine);
        }
    }

    private void expectComma() {
        skipSpaces();

        if (isEndOfDocument() || data.charAt(currentPosition) != COMMA) {
            throw new HumlParserException("expected a comma in inline collection", currentLine);
        }

        if (currentPosition > 0 && data.charAt(currentPosition - 1) == WHITE_SPACE) {
            throw new HumlParserException("no spaces allowed before comma", currentLine);
        }

        moveCursorBy(1);
        assertSpace("after comma");
    }

    private int getCurrentIndent() {
        int lineStart = lineStart();
        int indent = 0;

        while (lineStart + indent < data.length() && data.charAt(lineStart + indent) == WHITE_SPACE) {
            indent++;
        }

        return indent;
    }

    private int lineStart() {
        int start = currentPosition;
        if (start > 0 && start <= data.length() && data.charAt(start - 1) == NEWLINE) {
            return start;
        }

        return data.lastIndexOf(NEWLINE, start - 1) + 1;
    }

    private boolean hasKeyValuePair() {
        int savedPosition = currentPosition;
        try {
            parseKey();
            return !isEndOfDocument() && data.charAt(currentPosition) == COLON;
        } catch (Exception _) {
            return false;
        } finally {
            currentPosition = savedPosition;
        }
    }

    private boolean hasInlineDict() {
        int pos = currentPosition;
        while (pos < data.length() && data.charAt(pos) != NEWLINE && data.charAt(pos) != HASH) {
            if (data.charAt(pos) == COLON) {
                if (pos + 1 >= data.length() || data.charAt(pos + 1) != COLON) {
                    return true;
                }
            }
            pos++;
        }
        return false;
    }

    private boolean hasInlineListAtRoot() {
        String line = substring(data, currentPosition, data.indexOf(NEWLINE, currentPosition));
        int commentIdx = line.indexOf(HASH);
        String content = commentIdx >= 0 ? line.substring(0, commentIdx) : line;
        return content.contains(String.valueOf(COMMA)) && !content.contains(String.valueOf(COLON));
    }

    private boolean hasInlineDictAtRoot() {
        int lineEnd = data.indexOf(NEWLINE, currentPosition);
        int commentIdx = data.indexOf(HASH, currentPosition);
        int end = Math.min(
                lineEnd == -1 ? data.length() : lineEnd,
                commentIdx == -1 ? data.length() : commentIdx
        );

        String line = substring(data, currentPosition, end);
        boolean hasColon = line.contains(String.valueOf(COLON)) && !line.contains(DOUBLE_COLON);
        boolean hasComma = line.contains(String.valueOf(COMMA));

        if (!(hasColon && hasComma)) return false;

        // Check if there's any content after this line (excluding blank lines and comments)
        boolean hasRemContent = Arrays.stream(substring(data, lineEnd == -1 ? data.length() : lineEnd)
                .split(String.valueOf(NEWLINE))).skip(1L).anyMatch(remContentLine -> {
            String trimmed = remContentLine.trim();
            return !trimmed.isBlank() && !trimmed.startsWith(String.valueOf(HASH));
        });

        return !hasRemContent;
    }

    private boolean isKeyStart() {
        return !isEndOfDocument() && data.charAt(currentPosition) == DOUBLE_QUOTE || isAlpha(data.charAt(currentPosition));
    }

    private void moveCursorBy(int steps) {
        currentPosition += steps;
    }

    private boolean isEndOfDocument() {
        return currentPosition >= data.length();
    }

    private void skipSpaces() {
        while (!isEndOfDocument() && data.charAt(currentPosition) == WHITE_SPACE) {
            moveCursorBy(1);
        }
    }

    private boolean peekString(String value) {
        return currentPosition + value.length() <= data.length() && data.startsWith(value, currentPosition);
    }

    private char peekChar(int position) {
        return position >= 0 && position < data.length() ? data.charAt(position) : '\0';
    }

    private boolean isDigit(char c) {
        return c >= '0' && c <= '9';
    }

    private boolean isAlpha(char c) {
        return (c >= 'a' && c <= 'z') || (c >= 'A' && c <= 'Z');
    }

    private boolean isAlphaNumeric(char c) {
        return isAlpha(c) || isDigit(c);
    }

    private boolean isHex(char c) {
        return isDigit(c) || (c >= 'a' && c <= 'f') || (c >= 'A' && c <= 'F');
    }

    private boolean isSpaceString(String s) {
        return s.trim().isEmpty();
    }

    private String processLine(String content, int keyIndent) {
        int requiredIndent = keyIndent + 2;
        if (content.length() >= requiredIndent && isSpaceString(content.substring(0, requiredIndent))) {
            return content.substring(requiredIndent);
        }
        return content;
    }
}
