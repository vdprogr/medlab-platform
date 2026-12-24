package com.medlab.common.model;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.time.Instant;
import java.util.HashSet;
import java.util.Set;
import org.junit.jupiter.api.Test;

class LabResultTest {

    private static final Instant NOW = Instant.parse("2026-01-01T10:00:00Z");

    @Test
    void rangeIsInclusiveAndValidated() {
        Range r = new Range(1, 5);
        assertThat(r.contains(1)).isTrue();
        assertThat(r.contains(5)).isTrue();
        assertThat(r.contains(0.999)).isFalse();
        assertThat(r.contains(5.001)).isFalse();
        assertThat(new Range(3, 3).contains(3)).isTrue();
        assertThatThrownBy(() -> new Range(5, 1)).isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> new Range(Double.NaN, 1)).isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    void numericResultHoldsFieldsAndAllowsNoCriticalRange() {
        NumericResult n = new NumericResult("p1", "2345-7", NOW, 5.0, "mmol/L", new Range(3, 6), null);
        assertThat(n.patientId()).isEqualTo("p1");
        assertThat(n.loincCode()).isEqualTo("2345-7");
        assertThat(n.collectedAt()).isEqualTo(NOW);
        assertThat(n.unit()).isEqualTo("mmol/L");
        assertThat(n.criticalRange()).isNull();
    }

    @Test
    void numericResultValidates() {
        Range r = new Range(3, 6);
        assertThatThrownBy(() -> new NumericResult(" ", "x", NOW, 1, "u", r, null))
                .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> new NumericResult("p", "", NOW, 1, "u", r, null))
                .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> new NumericResult("p", "x", NOW, 1, " ", r, null))
                .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> new NumericResult("p", "x", NOW, Double.NaN, "u", r, null))
                .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> new NumericResult("p", "x", null, 1, "u", r, null))
                .isInstanceOf(NullPointerException.class);
        assertThatThrownBy(() -> new NumericResult("p", "x", NOW, 1, "u", null, null))
                .isInstanceOf(NullPointerException.class);
    }

    @Test
    void textResultHoldsFieldsAndCopiesNormalValues() {
        Set<String> source = new HashSet<>(Set.of("negative"));
        TextResult t = new TextResult("p1", "5778-6", NOW, "negative", source);
        source.add("changed");
        assertThat(t.normalValues()).containsExactly("negative");
        assertThat(t.patientId()).isEqualTo("p1");
        assertThat(t.loincCode()).isEqualTo("5778-6");
        assertThat(t.collectedAt()).isEqualTo(NOW);
    }

    @Test
    void textResultValidates() {
        Set<String> n = Set.of("negative");
        assertThatThrownBy(() -> new TextResult("", "x", NOW, "v", n)).isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> new TextResult("p", " ", NOW, "v", n)).isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> new TextResult("p", "x", NOW, "", n)).isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> new TextResult("p", "x", NOW, "v", null)).isInstanceOf(NullPointerException.class);
    }

    @Test
    void labResultIsSealedWithExactlyTwoSubtypes() {
        assertThat(LabResult.class.isSealed()).isTrue();
        assertThat(LabResult.class.getPermittedSubclasses())
                .containsExactlyInAnyOrder(NumericResult.class, TextResult.class);
    }
}
