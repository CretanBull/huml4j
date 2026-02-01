package io.github.cretanbull.huml4j.internal.utils;

/**
 * Utility class for string manipulation operations.
 */
public class StringUtils {

    /**
     * Returns a substring of the specified string from the beginning index to the end.
     *
     * @param str        the string to extract a substring from
     * @param beginIndex the beginning index, inclusive
     * @return a substring of {@code str} from {@code beginIndex} to the end
     */
    public static String substring(String str, int beginIndex) {
        return str.substring(beginIndex);
    }

    /**
     * Returns a substring of the specified string.
     *
     * @param str        the string to extract a substring from
     * @param beginIndex the beginning index, inclusive
     * @param endIndex   the ending index, exclusive. If -1, returns substring from beginIndex to the end
     * @return a substring of {@code str}
     */
    public static String substring(String str, int beginIndex, int endIndex) {
        return endIndex == -1 ? str.substring(beginIndex) : str.substring(beginIndex, endIndex);
    }
}
