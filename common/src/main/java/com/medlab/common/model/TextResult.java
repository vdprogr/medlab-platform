package com.medlab.common.model;

import java.time.Instant;
import java.util.Objects;
import java.util.Set;

public record TextResult(
        String patientId,
        String loincCode,
        Instant collectedAt,
        String value,
        Set<String> normalValues) implements LabResult {

    public TextResult {
        Patient.requireNotBlank(patientId, "patientId");
        Patient.requireNotBlank(loincCode, "loincCode");
        Objects.requireNonNull(collectedAt, "collectedAt must not be null");
        Patient.requireNotBlank(value, "value");
        Objects.requireNonNull(normalValues, "normalValues must not be null");
        normalValues = Set.copyOf(normalValues);
    }
}
