package io.github.cretanbull.huml4j.internal.exceptions;

public class UnsupportedVersionException extends RuntimeException {
    public UnsupportedVersionException(String unsupportedVersion) {
        super(String.format("unsupported version '%s'. expected 'v0.2.0'`", unsupportedVersion));
    }
}
