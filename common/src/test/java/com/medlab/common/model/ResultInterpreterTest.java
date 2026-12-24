package com.medlab.common.model;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.Instant;
import java.util.Set;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

class ResultInterpreterTest {

    private static final Instant NOW = Instant.parse("2026-01-01T10:00:00Z");
    private static final Range NORMAL = new Range(4.0, 6.0);
    private static final Range CRITICAL = new Range(2.0, 10.0);

    private final ResultInterpreter interpreter = new ResultInterpreter();

    private static NumericResult numeric(double value, Range critical) {
        return new NumericResult("p1", "2345-7", NOW, value, "mmol/L", NORMAL, critical);
    }

    private static TextResult text(String value) {
        return new TextResult("p1", "5778-6", NOW, value, Set.of("Negative", "Clear"));
    }

    @ParameterizedTest(name = "{0} with critical range -> {1}")
    @CsvSource({
            "5.0,  NORMAL",
            "4.0,  NORMAL",     // exactly normal low (inclusive)
            "6.0,  NORMAL",     // exactly normal high (inclusive)
            "3.99, ABNORMAL",   // just below normal low
            "6.01, ABNORMAL",   // just above normal high
            "2.0,  ABNORMAL",   // exactly critical low (inclusive, so not critical)
            "10.0, ABNORMAL",   // exactly critical high (inclusive, so not critical)
            "1.99, CRITICAL",   // just below critical low
            "10.01, CRITICAL",  // just above critical high
            "-50,  CRITICAL"
    })
    void numericWithCriticalRange(double value, Interpretation expected) {
        assertThat(interpreter.interpret(numeric(value, CRITICAL))).isEqualTo(expected);
    }

    @ParameterizedTest(name = "{0} without critical range -> {1}")
    @CsvSource({
            "5.0,   NORMAL",
            "4.0,   NORMAL",
            "6.0,   NORMAL",
            "3.99,  ABNORMAL",
            "6.01,  ABNORMAL",
            "-1000, ABNORMAL",  // far out, still never CRITICAL
            "1000,  ABNORMAL"
    })
    void numericWithoutCriticalRangeIsNeverCritical(double value, Interpretation expected) {
        assertThat(interpreter.interpret(numeric(value, null))).isEqualTo(expected);
    }

    @Test
    void textMatchingNormalValueIsNormal() {
        assertThat(interpreter.interpret(text("Negative"))).isEqualTo(Interpretation.NORMAL);
    }

    @Test
    void textMatchIsCaseInsensitive() {
        assertThat(interpreter.interpret(text("nEGATIVE"))).isEqualTo(Interpretation.NORMAL);
        assertThat(interpreter.interpret(text("CLEAR"))).isEqualTo(Interpretation.NORMAL);
    }

    @Test
    void textNotMatchingIsAbnormalAndNeverCritical() {
        assertThat(interpreter.interpret(text("Positive"))).isEqualTo(Interpretation.ABNORMAL);
        assertThat(interpreter.interpret(text("Severely positive"))).isEqualTo(Interpretation.ABNORMAL);
    }
}
