package com.medlab.patient;

import com.medlab.common.model.Patient;

/** The only place that converts between API DTOs and the domain {@link Patient}. */
public final class PatientMapper {

    private PatientMapper() {
    }

    public static Patient toPatient(String id, CreatePatientRequest request) {
        return new Patient(id, request.fullName(), request.birthDate(), request.clinicId());
    }

    public static PatientResponse toResponse(Patient patient) {
        return new PatientResponse(patient.id(), patient.fullName(), patient.birthDate(), patient.clinicId());
    }
}
