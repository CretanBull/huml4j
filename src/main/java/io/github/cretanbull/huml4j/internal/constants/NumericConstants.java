package io.github.cretanbull.huml4j.internal.constants;

import java.util.List;
import java.util.Map;

public class NumericConstants {
    public static final List<Map<String, Number>> NUMBER_BASE_PREFIXES = List.of(
            Map.of("0x", 16),
            Map.of("0o", 8),
            Map.of("0b", 2)
    );
}
