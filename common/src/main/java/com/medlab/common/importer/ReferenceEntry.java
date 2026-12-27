package com.medlab.common.importer;

import com.medlab.common.model.Range;
import java.util.Objects;
import java.util.Set;

/** Reference data for one lab test (Synthea has no reference ranges, so they come from this table). */
public record ReferenceEntry(
        String loincCode,
        String description,
        Kind kind,
        String unit,
        Range normalRange,
        Range criticalRange,
        Set<String> normalValues) {

    public enum Kind { NUMERIC, TEXT }

    public ReferenceEntry {
        requireNotBlank(loincCode, "loincCode");
        requireNotBlank(description, "description");
        Objects.requireNonNull(kind, "kind must not be null");
        normalValues = normalValues == null ? Set.of() : Set.copyOf(normalValues);
        switch (kind) {
            case NUMERIC -> {
                requireNotBlank(unit, "unit");
                Objects.requireNonNull(normalRange, "normalRange must not be null for numeric tests");
            }
            case TEXT -> {
                if (normalValues.isEmpty()) {
                    throw new IllegalArgumentException("text tests need at least one normal value");
                }
            }
        }
    }

    private static void requireNotBlank(String value, String name) {
        if (value == null || value.isBlank()) {
            throw new IllegalArgumentException(name + " must not be blank");
        }
    }
}
