package com.medlab.patient;

import static org.assertj.core.api.Assertions.assertThat;

import com.medlab.common.model.Patient;
import java.time.LocalDate;
import org.junit.jupiter.api.Test;

class PatientMapperTest {

    @Test
    void requestBecomesPatientWithGivenId() {
        CreatePatientRequest request = new CreatePatientRequest("Ann Lee", LocalDate.of(1990, 5, 17), "CL-042");

        assertThat(PatientMapper.toPatient("p-1", request))
                .isEqualTo(new Patient("p-1", "Ann Lee", LocalDate.of(1990, 5, 17), "CL-042"));
    }

    @Test
    void patientBecomesResponse() {
        Patient patient = new Patient("p-1", "Ann Lee", LocalDate.of(1990, 5, 17), "CL-042");

        assertThat(PatientMapper.toResponse(patient))
                .isEqualTo(new PatientResponse("p-1", "Ann Lee", LocalDate.of(1990, 5, 17), "CL-042"));
    }
}
