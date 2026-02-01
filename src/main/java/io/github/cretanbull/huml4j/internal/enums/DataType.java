package io.github.cretanbull.huml4j.internal.enums;

/**
 * Enumeration of data types supported by the HUML parser.
 */
public enum DataType {
    /**
     * Dictionary on a single line
     */
    INLINE_DICT,
    /**
     * Dictionary spanning multiple lines
     */
    MULTILINE_DICT,
    /**
     * Empty list structure
     */
    EMPTY_LIST,
    /**
     * Empty dictionary structure
     */
    EMPTY_DICT,
    /**
     * List spanning multiple lines
     */
    MULTILINE_LIST,
    /**
     * List on a single line
     */
    INLINE_LIST,
    /**
     * Single scalar value
     */
    SCALAR;
}
