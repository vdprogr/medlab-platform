package com.medlab.patient;

import com.medlab.common.model.Patient;
import java.util.UUID;
import org.springframework.stereotype.Service;

@Service
public class PatientService {

    private final PatientRepository repository;

    public PatientService(PatientRepository repository) {
        this.repository = repository;
    }

    /** Creates a patient with a server-generated UUID. */
    public Patient create(CreatePatientRequest request) {
        return repository.save(PatientMapper.toPatient(UUID.randomUUID().toString(), request));
    }

    public Patient get(String id) {
        return repository.findById(id).orElseThrow(() -> new PatientNotFoundException(id));
    }
}
