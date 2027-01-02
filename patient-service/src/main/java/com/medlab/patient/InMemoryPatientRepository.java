package com.medlab.patient;

import com.medlab.common.model.Patient;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.concurrent.ConcurrentHashMap;
import org.springframework.stereotype.Repository;

@Repository
public class InMemoryPatientRepository implements PatientRepository {

    private final Map<String, Patient> patients = new ConcurrentHashMap<>();

    @Override
    public Patient save(Patient patient) {
        Objects.requireNonNull(patient, "patient must not be null");
        patients.put(patient.id(), patient);
        return patient;
    }

    @Override
    public Optional<Patient> findById(String id) {
        return id == null ? Optional.empty() : Optional.ofNullable(patients.get(id));
    }
}
