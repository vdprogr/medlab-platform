package com.medlab.common.importer;

import com.medlab.common.model.LabResult;
import com.medlab.common.model.NumericResult;
import com.medlab.common.model.TextResult;
import java.io.Reader;
import java.time.Instant;
import java.util.Optional;
import java.util.Set;
import java.util.stream.Stream;
import org.apache.commons.csv.CSVRecord;

/**
 * Streams Synthea {@code observations.csv} rows as {@link LabResult}s.
 *
 * <ul>
 *   <li>Only CATEGORY = laboratory is imported; other categories are ignored.</li>
 *   <li>LOINC codes missing from the reference table are skipped and counted.</li>
 *   <li>Rows whose TYPE contradicts the reference table (e.g. a numeric value for a text test) are
 *       skipped and counted separately as type mismatches.</li>
 *   <li>Rows for patients outside {@code knownPatientIds}, rows with empty or invalid values and rows
 *       with an unsupported TYPE are logged, counted as malformed and skipped.</li>
 * </ul>
 */
public final class ObservationCsvReader {

    static final String LABORATORY = "laboratory";
    private static final System.Logger LOG = System.getLogger(ObservationCsvReader.class.getName());

    private final ReferenceTable table;

    public ObservationCsvReader(ReferenceTable table) {
        this.table = table;
    }

    public Stream<LabResult> read(Reader reader, Set<String> knownPatientIds, ImportCounters counters) {
        return CsvRows.stream(reader, "observations.csv", record -> map(record, knownPatientIds, counters),
                counters::resultMalformed);
    }

    private Optional<LabResult> map(CSVRecord record, Set<String> knownPatientIds, ImportCounters counters) {
        if (!LABORATORY.equals(record.get("CATEGORY"))) {
            return Optional.empty();
        }
        String code = record.get("CODE");
        Optional<ReferenceEntry> found = table.find(code);
        if (found.isEmpty()) {
            counters.resultSkippedUnknownCode();
            return Optional.empty();
        }
        ReferenceEntry entry = found.get();

        ReferenceEntry.Kind rowKind = switch (record.get("TYPE")) {
            case "numeric" -> ReferenceEntry.Kind.NUMERIC;
            case "text" -> ReferenceEntry.Kind.TEXT;
            default -> throw new IllegalArgumentException("unsupported TYPE '" + record.get("TYPE") + "'");
        };
        if (rowKind != entry.kind()) {
            // Synthea sometimes reports e.g. a numeric 0.0 {presence} for a text test: counted, not malformed
            counters.resultTypeMismatch();
            LOG.log(System.Logger.Level.DEBUG, "observations.csv: row {0} has TYPE {1} but the reference table says {2} for {3}",
                    record.getRecordNumber(), rowKind, entry.kind(), code);
            return Optional.empty();
        }

        String patientId = record.get("PATIENT");
        if (!knownPatientIds.contains(patientId)) {
            throw new IllegalArgumentException("unknown patient " + patientId);
        }
        String value = record.get("VALUE");
        if (value.isBlank()) {
            throw new IllegalArgumentException("empty VALUE for " + code);
        }
        Instant collectedAt = Instant.parse(record.get("DATE"));

        LabResult result;
        if (rowKind == ReferenceEntry.Kind.NUMERIC) {
            String units = record.get("UNITS");
            result = new NumericResult(patientId, code, collectedAt, Double.parseDouble(value.strip()),
                    units.isBlank() ? entry.unit() : units, entry.normalRange(), entry.criticalRange());
        } else {
            result = new TextResult(patientId, code, collectedAt, value, entry.normalValues());
        }
        counters.resultImported();
        return Optional.of(result);
    }
}
