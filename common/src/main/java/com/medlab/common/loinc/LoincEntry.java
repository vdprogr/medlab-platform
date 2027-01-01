package com.medlab.common.loinc;

import com.medlab.common.model.Range;
import java.util.Set;

/**
 * Catalog entry for one LOINC code. Numeric tests have a unit and a normal range (critical range is
 * optional); text tests have normal values instead.
 */
public record LoincEntry(
        String code,
        String name,
        String unit,
        Range normalRange,
        Range criticalRange,
        Set<String> normalValues) {

    public LoincEntry {
        requireNotBlank(code, "code");
        requireNotBlank(name, "name");
        normalValues = normalValues == null ? Set.of() : Set.copyOf(normalValues);
    }

    private static void requireNotBlank(String value, String field) {
        if (value == null || value.isBlank()) {
            throw new IllegalArgumentException(field + " must not be blank");
        }
    }
}
