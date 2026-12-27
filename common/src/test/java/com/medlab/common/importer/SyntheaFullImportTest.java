package com.medlab.common.importer;

import static org.assertj.core.api.Assertions.assertThat;

import java.nio.file.Files;
import java.nio.file.Path;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIf;

/**
 * End-to-end import of the full generated dataset (1000 patients, seed 12345). Runs only when the data
 * exists (see README, "Synthea data"), so CI and fresh checkouts skip it.
 */
@EnabledIf("dataAvailable")
class SyntheaFullImportTest {

    // surefire runs with the module directory (common/) as working directory
    private static final Path CSV_DIR = Path.of("..", "data", "synthea", "csv");

    static boolean dataAvailable() {
        return Files.isRegularFile(CSV_DIR.resolve("patients.csv"))
                && Files.isRegularFile(CSV_DIR.resolve("observations.csv"));
    }

    @Test
    void importsAThousandPatientsEndToEnd() {
        ImportReport report = new SyntheaImporter().importFrom(CSV_DIR);
        System.out.println(report.format());

        assertThat(report.patientsImported()).isGreaterThanOrEqualTo(1000);
        assertThat(report.patientsMalformed()).isZero();
        assertThat(report.resultsImported()).isPositive();
        // the only known quirk in Synthea's data is TYPE contradicting the table; nothing else is malformed
        assertThat(report.resultsMalformed()).isZero();
        assertThat(report.resultsTypeMismatch()).isPositive();
        assertThat(report.patientsPerClinic().values().stream().mapToLong(Long::longValue).sum())
                .isEqualTo(report.patientsImported());
        assertThat(report.topTests()).hasSize(10);
    }
}
