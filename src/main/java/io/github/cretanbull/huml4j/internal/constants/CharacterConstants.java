package io.github.cretanbull.huml4j.internal.constants;

import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

public class CharacterConstants {
    public static final char HASH = '#';
    public static final char COMMA = ',';
    public static final char NEWLINE = '\n';
    public static final char UNDERSCORE = '_';
    public static final char WHITE_SPACE = ' ';
    public static final char COLON = ':';
    public static final char HYPHEN = '-';
    public static final char BACKSLASH = '/';
    public static final char DOUBLE_QUOTE = '"';
    public static final char DOUBLE_FORWARD_SLASH = '\\';
    public static final char FULL_STOP = '.';

    public static final String DOUBLE_COLON = "::";
    public static final String TRIPLE_QUOTE = "\"\"\"";

    public static final List<Character> ESCAPE_CHARS = List.of(WHITE_SPACE, HASH, NEWLINE);
    public static final List<Map<String, Object>> SPECIAL_VALUES = List.of(
            Map.of("true", true),
            Map.of("false", false),
            new HashMap<>(Map.of("nan", Double.NaN)),
            new HashMap<>(Map.of("inf", Double.POSITIVE_INFINITY)),
            new HashMap<>(Collections.singletonMap("null", null))
    );

    public static final Map<Character, Character> ESCAPE_CHARS_MAP = Map.of(
            DOUBLE_QUOTE, DOUBLE_QUOTE,
            DOUBLE_FORWARD_SLASH, DOUBLE_FORWARD_SLASH,
            BACKSLASH, BACKSLASH,
            'n', NEWLINE,
            't', '\t',
            'r', '\r',
            'f', '\f',
            'v', 'v'
    );
}
