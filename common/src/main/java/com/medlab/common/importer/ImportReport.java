package com.medlab.common.importer;

import java.util.Comparator;
import java.util.List;
import java.util.LongSummaryStatistics;
import java.util.Map;
import java.util.SortedMap;
import java.util.TreeMap;
import java.util.stream.Collectors;

/**
 * Result of an import: counts, patients per clinic and the top-10 lab tests.
 *
 * @param patientsPerClinic number of imported patients per clinic id, sorted by clinic id
 * @param topTests the most frequent lab tests by LOINC code, ties broken by code
 */
public record ImportReport(
        long patientsImported,
        long patientsMalformed,
        long resultsImported,
        long resultsSkippedUnknownCode,
        long resultsTypeMismatch,
        long resultsMalformed,
        SortedMap<String, Long> patientsPerClinic,
        List<TestCount> topTests) {

    public static final int TOP_TESTS = 10;
    private static final int BUSIEST_CLINICS = 5;

    public record TestCount(String loincCode, String description, long count) {
    }

    public ImportReport {
        patientsPerClinic = java.util.Collections.unmodifiableSortedMap(new TreeMap<>(patientsPerClinic));
        topTests = List.copyOf(topTests);
    }

    /** Builds the report with Streams from the counters and the per-clinic / per-test tallies. */
    static ImportReport of(ImportCounters counters, Map<String, Long> patientsPerClinic,
                           Map<String, Long> resultsPerCode, ReferenceTable table) {
        List<TestCount> top = resultsPerCode.entrySet().stream()
                .sorted(Comparator.comparingLong((Map.Entry<String, Long> e) -> e.getValue()).reversed()
                        .thenComparing(Map.Entry::getKey))
                .limit(TOP_TESTS)
                .map(e -> new TestCount(e.getKey(),
                        table.find(e.getKey()).map(ReferenceEntry::description).orElse(e.getKey()), e.getValue()))
                .toList();
        return new ImportReport(counters.patientsImported(), counters.patientsMalformed(),
                counters.resultsImported(), counters.resultsSkippedUnknownCode(), counters.resultsTypeMismatch(),
                counters.resultsMalformed(),
                new TreeMap<>(patientsPerClinic), top);
    }

    public String format() {
        StringBuilder out = new StringBuilder();
        out.append("=== Synthea import report ===\n");
        out.append("Patients:    imported %d, malformed %d%n".formatted(patientsImported, patientsMalformed));
        out.append("Lab results: imported %d, skipped (unknown code) %d, type mismatch %d, malformed %d%n%n"
                .formatted(resultsImported, resultsSkippedUnknownCode, resultsTypeMismatch, resultsMalformed));

        out.append("Patients per clinic:\n");
        if (patientsPerClinic.isEmpty()) {
            out.append("  (no patients)\n");
        } else {
            LongSummaryStatistics stats = patientsPerClinic.values().stream()
                    .mapToLong(Long::longValue).summaryStatistics();
            out.append("  clinics with patients: %d of %d%n".formatted(stats.getCount(), ClinicAssigner.CLINIC_COUNT));
            out.append("  per clinic: min %d, max %d, average %.1f%n".formatted(stats.getMin(), stats.getMax(), stats.getAverage()));
            String busiest = patientsPerClinic.entrySet().stream()
                    .sorted(Comparator.comparingLong((Map.Entry<String, Long> e) -> e.getValue()).reversed()
                            .thenComparing(Map.Entry::getKey))
                    .limit(BUSIEST_CLINICS)
                    .map(e -> e.getKey() + "=" + e.getValue())
                    .collect(Collectors.joining(", "));
            out.append("  busiest: ").append(busiest).append('\n');
        }

        out.append("\nTop %d lab tests:%n".formatted(TOP_TESTS));
        if (topTests.isEmpty()) {
            out.append("  (no lab results)\n");
        }
        int rank = 1;
        for (TestCount t : topTests) {
            out.append("  %2d. %-8s %-60s %d%n".formatted(rank++, t.loincCode(), t.description(), t.count()));
        }
        return out.toString();
    }
}
