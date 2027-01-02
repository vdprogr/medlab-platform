package com.medlab.patient;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.medlab.common.model.Patient;
import java.time.LocalDate;
import java.util.UUID;
import org.junit.jupiter.api.Test;

class PatientServiceTest {

    private final InMemoryPatientRepository repository = new InMemoryPatientRepository();
    private final PatientService service = new PatientService(repository);
    private final CreatePatientRequest request =
            new CreatePatientRequest("Ann Lee", LocalDate.of(1990, 5, 17), "CL-042");

    @Test
    void createGeneratesUuidAndStoresPatient() {
        Patient created = service.create(request);

        assertThat(UUID.fromString(created.id())).isNotNull();
        assertThat(created.fullName()).isEqualTo("Ann Lee");
        assertThat(created.birthDate()).isEqualTo(LocalDate.of(1990, 5, 17));
        assertThat(created.clinicId()).isEqualTo("CL-042");
        assertThat(repository.findById(created.id())).contains(created);
    }

    @Test
    void eachCreateGetsANewId() {
        assertThat(service.create(request).id()).isNotEqualTo(service.create(request).id());
    }

    @Test
    void getReturnsStoredPatient() {
        Patient created = service.create(request);
        assertThat(service.get(created.id())).isEqualTo(created);
    }

    @Test
    void getUnknownIdThrowsNotFound() {
        assertThatThrownBy(() -> service.get("nope"))
                .isInstanceOf(PatientNotFoundException.class)
                .hasMessageContaining("nope");
    }
}
