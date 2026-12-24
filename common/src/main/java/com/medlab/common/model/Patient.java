package com.medlab.common.model;

import java.time.LocalDate;
import java.util.Objects;

public record Patient(String id, String fullName, LocalDate birthDate, String clinicId) {

    public Patient {
        requireNotBlank(id, "id");
        requireNotBlank(fullName, "fullName");
        Objects.requireNonNull(birthDate, "birthDate must not be null");
        requireNotBlank(clinicId, "clinicId");
    }

    static void requireNotBlank(String value, String name) {
        if (value == null || value.isBlank()) {
            throw new IllegalArgumentException(name + " must not be blank");
        }
    }
}
