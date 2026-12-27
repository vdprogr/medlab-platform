package com.medlab.common.importer;

import static org.assertj.core.api.Assertions.assertThat;

import com.medlab.common.importer.ImportReport.TestCount;
import java.io.StringReader;
import java.util.LinkedHashMap;
import java.util.Map;
import org.junit.jupiter.api.Test;

class ImportReportTest {

    private static final ReferenceTable TABLE = ReferenceTable.parse(new StringReader("""
            loinc,description,type,unit,normal_low,normal_high,critical_low,critical_high,normal_values
            A,Test A,numeric,u,1,2,,,
            B,Test B,numeric,u,1,2,,,
            C,Test C,numeric,u,1,2,,,
            """));

    @Test
    void topTestsAreOrderedByCountThenByCodeAndLimitedToTen() {
        Map<String, Long> perCode = new LinkedHashMap<>();
        perCode.put("T-12", 1L);
        perCode.put("T-02", 5L);
        perCode.put("T-01", 5L);   // tie with T-02: code ascending decides
        perCode.put("T-03", 9L);
        for (int i = 4; i <= 11; i++) {
            perCode.put("T-%02d".formatted(i), 2L);
        }

        ImportReport report = ImportReport.of(new ImportCounters(), Map.of(), perCode, TABLE);

        assertThat(report.topTests()).hasSize(10);
        assertThat(report.topTests()).extracting(TestCount::loincCode).containsExactly(
                "T-03", "T-01", "T-02", "T-04", "T-05", "T-06", "T-07", "T-08", "T-09", "T-10");
        assertThat(report.topTests().getFirst().count()).isEqualTo(9);
    }

    @Test
    void topTestsShowTheTableDescriptionAndFallBackToTheCode() {
        ImportReport report = ImportReport.of(new ImportCounters(), Map.of(), Map.of("A", 3L, "ZZ", 1L), TABLE);

        assertThat(report.topTests()).containsExactly(new TestCount("A", "Test A", 3), new TestCount("ZZ", "ZZ", 1));
    }

    @Test
    void formatPrintsCountsClinicSummaryAndTopTests() {
        ImportCounters counters = new ImportCounters();
        for (int i = 0; i < 6; i++) {
            counters.patientImported();
        }
        counters.patientMalformed();
        for (int i = 0; i < 7; i++) {
            counters.resultImported();
        }
        counters.resultSkippedUnknownCode();
        counters.resultSkippedUnknownCode();
        counters.resultTypeMismatch();
        counters.resultTypeMismatch();
        counters.resultTypeMismatch();
        counters.resultMalformed();

        Map<String, Long> perClinic = Map.of("CL-001", 3L, "CL-002", 1L, "CL-007", 2L);
        ImportReport report = ImportReport.of(counters, perClinic, Map.of("A", 4L, "B", 3L), TABLE);
        String text = report.format();

        assertThat(text)
                .contains("Patients:    imported 6, malformed 1")
                .contains("Lab results: imported 7, skipped (unknown code) 2, type mismatch 3, malformed 1")
                .contains("clinics with patients: 3 of 300")
                .contains("min 1, max 3, average 2.0")
                .contains("busiest: CL-001=3, CL-007=2, CL-002=1")
                .contains("Top 10 lab tests:")
                .containsPattern("1\\.\\s+A\\s+Test A\\s+4")
                .containsPattern("2\\.\\s+B\\s+Test B\\s+3");
    }

    @Test
    void emptyReportStillFormats() {
        String text = ImportReport.of(new ImportCounters(), Map.of(), Map.of(), TABLE).format();

        assertThat(text).contains("(no patients)").contains("(no lab results)");
    }
}
