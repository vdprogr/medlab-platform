package com.medlab.common.importer;

import static org.assertj.core.api.Assertions.assertThat;

import com.medlab.common.importer.ImportReport.TestCount;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.Reader;
import java.net.URISyntaxException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Path;
import org.junit.jupiter.api.Test;

/**
 * End-to-end on the small sample in src/test/resources/synthea: 10 real Synthea patients and 50 real
 * observations (5 per patient: 2 numeric lab, 1 text lab, 1 lab with a code unknown to the table,
 * 1 vital sign), plus deliberately bad rows appended at the end.
 */
class SyntheaImporterTest {

    private final SyntheaImporter importer = new SyntheaImporter();

    private static Reader sample(String name) {
        return new InputStreamReader(SyntheaImporterTest.class.getResourceAsStream("/synthea/" + name), StandardCharsets.UTF_8);
    }

    @Test
    void importsTheSampleAndReportsExactCounts() throws IOException {
        ImportReport report;
        try (Reader patients = sample("patients.csv"); Reader observations = sample("observations.csv")) {
            report = importer.importFrom(patients, observations);
        }

        // patients: 10 real + 1 bad birthdate + 1 short row
        assertThat(report.patientsImported()).isEqualTo(10);
        assertThat(report.patientsMalformed()).isEqualTo(2);
        // results: 21 numeric (20 + one glucose row) + 10 text + 2 extra good rows (quoted description, empty units)
        assertThat(report.resultsImported()).isEqualTo(33);
        // 9 unknown-code labs in the real rows + 1 appended; the 10 vital-signs rows are ignored
        assertThat(report.resultsSkippedUnknownCode()).isEqualTo(10);
        // one appended numeric value for a text lab ({presence})
        assertThat(report.resultsTypeMismatch()).isEqualTo(1);
        // bad date, non-numeric, empty value, unknown patient, short row, unsupported TYPE
        assertThat(report.resultsMalformed()).isEqualTo(6);
    }

    @Test
    void patientsPerClinicCoversEveryImportedPatient() throws IOException {
        ImportReport report;
        try (Reader patients = sample("patients.csv"); Reader observations = sample("observations.csv")) {
            report = importer.importFrom(patients, observations);
        }

        assertThat(report.patientsPerClinic().values().stream().mapToLong(Long::longValue).sum()).isEqualTo(10);
        assertThat(report.patientsPerClinic().keySet()).allMatch(id -> id.matches("CL-\\d{3}"));
        // the first sample patient (id fixed in the file) lands in the clinic the formula gives
        String patientId = "5c9f20d5-8361-b331-9267-5303ca5b136a";
        int expected = Math.abs(patientId.hashCode()) % 300 + 1;
        assertThat(report.patientsPerClinic()).containsKey("CL-%03d".formatted(expected));
    }

    @Test
    void topTestsAreRankedByCountThenCodeWithDescriptions() throws IOException {
        ImportReport report;
        try (Reader patients = sample("patients.csv"); Reader observations = sample("observations.csv")) {
            report = importer.importFrom(patients, observations);
        }

        assertThat(report.topTests()).extracting(TestCount::loincCode, TestCount::count).containsExactly(
                org.assertj.core.groups.Tuple.tuple("2514-8", 10L),
                org.assertj.core.groups.Tuple.tuple("38483-4", 6L),
                org.assertj.core.groups.Tuple.tuple("6299-2", 6L),
                org.assertj.core.groups.Tuple.tuple("718-7", 6L),
                org.assertj.core.groups.Tuple.tuple("2160-0", 1L),
                org.assertj.core.groups.Tuple.tuple("2345-7", 1L),
                org.assertj.core.groups.Tuple.tuple("2823-3", 1L),
                org.assertj.core.groups.Tuple.tuple("3094-0", 1L),
                org.assertj.core.groups.Tuple.tuple("6298-4", 1L));
        assertThat(report.topTests().getFirst().description()).isEqualTo("Ketones [Presence] in Urine by Test strip");
    }

    @Test
    void printedReportContainsCountsClinicSummaryAndTopTests() throws IOException {
        ImportReport report;
        try (Reader patients = sample("patients.csv"); Reader observations = sample("observations.csv")) {
            report = importer.importFrom(patients, observations);
        }
        String text = report.format();
        System.out.println(text);

        assertThat(text)
                .contains("Patients:    imported 10, malformed 2")
                .contains("Lab results: imported 33, skipped (unknown code) 10, type mismatch 1, malformed 6")
                .contains("Patients per clinic:")
                .contains("Top 10 lab tests:")
                .containsPattern("1\\.\\s+2514-8\\s+Ketones \\[Presence\\] in Urine by Test strip\\s+10");
    }

    @Test
    void importsFromADirectoryOfCsvFiles() throws URISyntaxException {
        Path dir = Path.of(getClass().getResource("/synthea/patients.csv").toURI()).getParent();

        ImportReport report = importer.importFrom(dir);

        assertThat(report.patientsImported()).isEqualTo(10);
        assertThat(report.resultsImported()).isEqualTo(33);
    }
}
