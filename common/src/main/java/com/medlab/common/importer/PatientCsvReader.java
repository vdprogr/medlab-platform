package com.medlab.common.importer;

import com.medlab.common.model.Patient;
import java.io.Reader;
import java.time.LocalDate;
import java.util.Optional;
import java.util.stream.Stream;

/** Streams Synthea {@code patients.csv} rows as {@link Patient}s. Close the stream when done. */
public final class PatientCsvReader {

    public Stream<Patient> read(Reader reader, ImportCounters counters) {
        return CsvRows.stream(reader, "patients.csv", record -> {
            String id = record.get("Id");
            String fullName = (record.get("FIRST") + " " + record.get("LAST")).strip();
            LocalDate birthDate = LocalDate.parse(record.get("BIRTHDATE"));
            Patient patient = new Patient(id, fullName, birthDate, ClinicAssigner.clinicIdFor(id));
            counters.patientImported();
            return Optional.of(patient);
        }, counters::patientMalformed);
    }
}
