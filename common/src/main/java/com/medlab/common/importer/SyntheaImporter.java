package com.medlab.common.importer;

import com.medlab.common.model.LabResult;
import com.medlab.common.model.Patient;
import java.io.IOException;
import java.io.Reader;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;
import java.util.stream.Collectors;
import java.util.stream.Stream;

/**
 * Imports Synthea CSV export (patients.csv, then observations.csv) into the domain model and builds
 * an {@link ImportReport}. Both files are streamed; only the patient ids and the per-clinic /
 * per-test tallies stay in memory.
 */
public final class SyntheaImporter {

    private final ReferenceTable table;
    private final PatientCsvReader patientReader = new PatientCsvReader();
    private final ObservationCsvReader observationReader;

    public SyntheaImporter(ReferenceTable table) {
        this.table = table;
        this.observationReader = new ObservationCsvReader(table);
    }

    public SyntheaImporter() {
        this(ReferenceTable.loadDefault());
    }

    /** Imports {@code patients.csv} and {@code observations.csv} from a Synthea {@code csv} directory. */
    public ImportReport importFrom(Path csvDirectory) {
        try (Reader patients = Files.newBufferedReader(csvDirectory.resolve("patients.csv"), StandardCharsets.UTF_8);
             Reader observations = Files.newBufferedReader(csvDirectory.resolve("observations.csv"), StandardCharsets.UTF_8)) {
            return importFrom(patients, observations);
        } catch (IOException e) {
            throw new UncheckedIOException("Cannot read Synthea CSV files in " + csvDirectory, e);
        }
    }

    public ImportReport importFrom(Reader patientsCsv, Reader observationsCsv) {
        ImportCounters counters = new ImportCounters();
        Set<String> patientIds = new HashSet<>();

        Map<String, Long> patientsPerClinic;
        try (Stream<Patient> patients = patientReader.read(patientsCsv, counters)) {
            patientsPerClinic = patients
                    .peek(p -> patientIds.add(p.id()))
                    .collect(Collectors.groupingBy(Patient::clinicId, TreeMap::new, Collectors.counting()));
        }

        Map<String, Long> resultsPerCode;
        try (Stream<LabResult> results = observationReader.read(observationsCsv, patientIds, counters)) {
            resultsPerCode = results.collect(Collectors.groupingBy(LabResult::loincCode, Collectors.counting()));
        }
        return ImportReport.of(counters, patientsPerClinic, resultsPerCode, table);
    }
}
