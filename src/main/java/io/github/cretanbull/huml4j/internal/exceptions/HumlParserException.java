package io.github.cretanbull.huml4j.internal.exceptions;

public class HumlParserException extends RuntimeException {
    private final int lineNumber;

    public HumlParserException(String message, int lineNumber) {
        super(String.format("line %d: %s", lineNumber, message));
        this.lineNumber = lineNumber;
    }

    public int getLineNumber() {
        return lineNumber;
    }
}
