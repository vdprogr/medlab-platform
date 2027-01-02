package com.medlab.patient;

import com.medlab.common.model.Patient;
import java.util.Optional;

/** Storage for patients. The in-memory implementation is to be replaced by JPA later. */
public interface PatientRepository {

    Patient save(Patient patient);

    Optional<Patient> findById(String id);
}
