package com.medlab.common.model;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.time.LocalDate;
import org.junit.jupiter.api.Test;

class PatientAndClinicTest {

    private static final LocalDate BORN = LocalDate.of(1990, 5, 17);

    @Test
    void patientHoldsFields() {
        Patient p = new Patient("p1", "Jane Doe", BORN, "c1");
        assertThat(p.id()).isEqualTo("p1");
        assertThat(p.fullName()).isEqualTo("Jane Doe");
        assertThat(p.birthDate()).isEqualTo(BORN);
        assertThat(p.clinicId()).isEqualTo("c1");
    }

    @Test
    void patientRejectsBlankOrNullIds() {
        assertThatThrownBy(() -> new Patient(" ", "Jane", BORN, "c1")).isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> new Patient(null, "Jane", BORN, "c1")).isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> new Patient("p1", "Jane", BORN, "")).isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> new Patient("p1", " ", BORN, "c1")).isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> new Patient("p1", "Jane", null, "c1")).isInstanceOf(NullPointerException.class);
    }

    @Test
    void clinicHoldsFields() {
        Clinic c = new Clinic("c1", "Central");
        assertThat(c.id()).isEqualTo("c1");
        assertThat(c.name()).isEqualTo("Central");
    }

    @Test
    void clinicRejectsBlankOrNull() {
        assertThatThrownBy(() -> new Clinic("", "Central")).isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> new Clinic(null, "Central")).isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> new Clinic("c1", " ")).isInstanceOf(IllegalArgumentException.class);
    }
}
