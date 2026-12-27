package com.medlab.common.importer;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.UUID;
import org.junit.jupiter.api.Test;

class ClinicAssignerTest {

    @Test
    void followsTheAgreedFormula() {
        String id = "patient-1";
        int expected = Math.abs(id.hashCode()) % 300 + 1;
        assertThat(ClinicAssigner.clinicIdFor(id)).isEqualTo("CL-%03d".formatted(expected));
    }

    @Test
    void isDeterministic() {
        String id = UUID.randomUUID().toString();
        assertThat(ClinicAssigner.clinicIdFor(id)).isEqualTo(ClinicAssigner.clinicIdFor(id));
    }

    @Test
    void alwaysStaysWithinClinicRange() {
        for (int i = 0; i < 10_000; i++) {
            String clinicId = ClinicAssigner.clinicIdFor(UUID.randomUUID().toString());
            assertThat(clinicId).matches("CL-\\d{3}");
            int n = Integer.parseInt(clinicId.substring(3));
            assertThat(n).isBetween(1, 300);
        }
    }

    @Test
    void handlesIdWhoseHashCodeIsMinValue() {
        // "polygenelubricants".hashCode() == Integer.MIN_VALUE
        assertThat("polygenelubricants".hashCode()).isEqualTo(Integer.MIN_VALUE);
        assertThat(ClinicAssigner.clinicIdFor("polygenelubricants")).isEqualTo("CL-001");
    }
}
