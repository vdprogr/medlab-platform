package com.medlab.patient;

import java.time.LocalDate;

public record PatientResponse(String id, String fullName, LocalDate birthDate, String clinicId) {
}
