package com.medlab.patient;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.medlab.common.model.Patient;
import java.time.LocalDate;
import org.junit.jupiter.api.Test;

class InMemoryPatientRepositoryTest {

    private final InMemoryPatientRepository repository = new InMemoryPatientRepository();
    private final Patient patient = new Patient("p-1", "Ann Lee", LocalDate.of(1990, 5, 17), "CL-042");

    @Test
    void savedPatientCanBeFound() {
        assertThat(repository.save(patient)).isEqualTo(patient);
        assertThat(repository.findById("p-1")).contains(patient);
    }

    @Test
    void unknownIdIsEmpty() {
        assertThat(repository.findById("nope")).isEmpty();
        assertThat(repository.findById(null)).isEmpty();
    }

    @Test
    void savingSameIdReplaces() {
        repository.save(patient);
        Patient changed = new Patient("p-1", "Ann Smith", patient.birthDate(), patient.clinicId());
        repository.save(changed);
        assertThat(repository.findById("p-1")).contains(changed);
    }

    @Test
    void rejectsNullPatient() {
        assertThatThrownBy(() -> repository.save(null)).isInstanceOf(NullPointerException.class);
    }
}
