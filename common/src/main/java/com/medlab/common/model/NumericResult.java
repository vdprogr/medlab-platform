package com.medlab.common.model;

import java.time.Instant;
import java.util.Objects;

/**
 * Numeric lab result. Reference ranges come with the result (HL7 OBX-7).
 * {@code criticalRange} is optional (nullable); without it the result can never be CRITICAL.
 */
public record NumericResult(
        String patientId,
        String loincCode,
        Instant collectedAt,
        double value,
        String unit,
        Range normalRange,
        Range criticalRange) implements LabResult {

    public NumericResult {
        Patient.requireNotBlank(patientId, "patientId");
        Patient.requireNotBlank(loincCode, "loincCode");
        Objects.requireNonNull(collectedAt, "collectedAt must not be null");
        if (Double.isNaN(value)) {
            throw new IllegalArgumentException("value must not be NaN");
        }
        Patient.requireNotBlank(unit, "unit");
        Objects.requireNonNull(normalRange, "normalRange must not be null");
    }
}
