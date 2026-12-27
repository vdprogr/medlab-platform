package com.medlab.common.importer;

import static org.assertj.core.api.Assertions.assertThat;

import com.medlab.common.model.Patient;
import java.io.IOException;
import java.io.Reader;
import java.io.StringReader;
import java.nio.charset.StandardCharsets;
import java.time.LocalDate;
import java.util.List;
import java.util.concurrent.atomic.AtomicLong;
import java.util.stream.Stream;
import org.junit.jupiter.api.Test;

class PatientCsvReaderTest {

    private static final String HEADER = "Id,BIRTHDATE,DEATHDATE,FIRST,LAST\n";
    private final PatientCsvReader reader = new PatientCsvReader();

    private List<Patient> read(String csv, ImportCounters counters) {
        try (Stream<Patient> s = reader.read(new StringReader(csv), counters)) {
            return s.toList();
        }
    }

    @Test
    void mapsRowsAndAssignsClinicDeterministically() {
        ImportCounters counters = new ImportCounters();
        List<Patient> patients = read(HEADER + "p-1,1990-05-17,,Jane,Doe\np-2,1985-01-02,2020-03-04,John,Roe\n", counters);

        assertThat(patients).containsExactly(
                new Patient("p-1", "Jane Doe", LocalDate.of(1990, 5, 17), ClinicAssigner.clinicIdFor("p-1")),
                new Patient("p-2", "John Roe", LocalDate.of(1985, 1, 2), ClinicAssigner.clinicIdFor("p-2")));
        assertThat(counters.patientsImported()).isEqualTo(2);
        assertThat(counters.patientsMalformed()).isZero();
    }

    @Test
    void handlesQuotesCommasAndEmptyOptionalFields() {
        ImportCounters counters = new ImportCounters();
        List<Patient> patients = read(HEADER + "p-1,1990-05-17,,\"Mary, Ann\",\"O\"\"Brien\"\n", counters);

        assertThat(patients).singleElement().satisfies(p -> assertThat(p.fullName()).isEqualTo("Mary, Ann O\"Brien"));
    }

    @Test
    void logsAndSkipsMalformedRowsWithoutFailing() {
        ImportCounters counters = new ImportCounters();
        String csv = HEADER
                + "p-1,1990-05-17,,Jane,Doe\n"
                + ",1990-05-17,,No,Id\n"                  // blank id
                + "p-3,31/12/1990,,Bad,Date\n"            // unparseable date
                + "p-4,1990-01-01\n"                      // short row
                + "p-5,,,No,Birthdate\n"                  // empty birthdate
                + "p-6,1999-09-09,,Last,One\n";
        List<Patient> patients = read(csv, counters);

        assertThat(patients).extracting(Patient::id).containsExactly("p-1", "p-6");
        assertThat(counters.patientsImported()).isEqualTo(2);
        assertThat(counters.patientsMalformed()).isEqualTo(4);
    }

    @Test
    void survivesRowsTheCsvLexerRejects() {
        ImportCounters counters = new ImportCounters();
        // a quote followed by text is invalid CSV and makes the parser throw
        String csv = HEADER
                + "p-1,1990-05-17,,Jane,Doe\n"
                + "p-2,1990-05-17,,\"Bad\"quote,Doe\n"
                + "p-3,1991-06-18,,John,Roe\n"
                + "p-4,1992-01-01,,Ann,Poe\n";
        List<Patient> patients = read(csv, counters);

        // rows before and after the broken line are still imported
        assertThat(patients).extracting(Patient::id).containsExactly("p-1", "p-3", "p-4");
        // the parser error itself is one malformed entry; the leftover fragment of that line
        // surfaces as a second (short) row, so one bad physical line counts twice
        assertThat(counters.patientsMalformed()).isEqualTo(2);
    }

    @Test
    void emptyFileYieldsNothing() {
        ImportCounters counters = new ImportCounters();
        assertThat(read("", counters)).isEmpty();
        assertThat(read(HEADER, counters)).isEmpty();
    }

    /** Never loads a whole file: an endless input still lets us take the first few patients. */
    @Test
    void readsLazilyAndNeverLoadsTheWholeInput() {
        AtomicLong charsRead = new AtomicLong();
        ImportCounters counters = new ImportCounters();
        try (Stream<Patient> s = reader.read(new EndlessPatientsReader(charsRead), counters)) {
            List<Patient> first = s.limit(3).toList();
            assertThat(first).extracting(Patient::id).containsExactly("p-0", "p-1", "p-2");
        }
        assertThat(charsRead.get()).isLessThan(50_000);
    }

    /** Generates CSV rows forever and counts the characters handed out. */
    private static final class EndlessPatientsReader extends Reader {
        private final AtomicLong charsRead;
        private String pending = "Id,BIRTHDATE,DEATHDATE,FIRST,LAST\n";
        private int pos;
        private long row;

        EndlessPatientsReader(AtomicLong charsRead) {
            this.charsRead = charsRead;
        }

        @Override
        public int read(char[] buf, int off, int len) {
            if (pos >= pending.length()) {
                pending = "p-%d,1990-01-01,,First,Last\n".formatted(row++);
                pos = 0;
            }
            int n = Math.min(len, pending.length() - pos);
            pending.getChars(pos, pos + n, buf, off);
            pos += n;
            charsRead.addAndGet(n);
            return n;
        }

        @Override
        public void close() throws IOException {
            // nothing to release
        }
    }

    @Test
    void readsTheRealSampleFileAndSkipsItsTwoBadRows() throws IOException {
        try (Reader in = new java.io.InputStreamReader(
                getClass().getResourceAsStream("/synthea/patients.csv"), StandardCharsets.UTF_8)) {
            ImportCounters counters = new ImportCounters();
            try (Stream<Patient> s = reader.read(in, counters)) {
                assertThat(s.toList()).hasSize(10).allSatisfy(p -> assertThat(p.fullName()).isNotBlank());
            }
            assertThat(counters.patientsMalformed()).isEqualTo(2);
        }
    }
}
