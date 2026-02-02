package io.github.cretanbull.huml4j.config;

/**
 * Configuration for HUML stringification.
 *
 * @param includeVersion whether to include the HUML version header
 */
public record StringifyConfig(Boolean includeVersion) {
}
