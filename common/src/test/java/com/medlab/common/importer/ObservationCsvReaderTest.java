package com.medlab.common.importer;

import static org.assertj.core.api.Assertions.assertThat;

import com.medlab.common.model.Interpretation;
import com.medlab.common.model.LabResult;
import com.medlab.common.model.NumericResult;
import com.medlab.common.model.Range;
import com.medlab.common.model.ResultInterpreter;
import com.medlab.common.model.TextResult;
import java.io.StringReader;
import java.time.Instant;
import java.util.List;
import java.util.Set;
import java.util.stream.Stream;
import org.junit.jupiter.api.Test;

class ObservationCsvReaderTest {

    private static final String HEADER = "DATE,PATIENT,ENCOUNTER,CATEGORY,CODE,DESCRIPTION,VALUE,UNITS,TYPE\n";
    private static final ReferenceTable TABLE = ReferenceTable.parse(new StringReader("""
            loinc,description,type,unit,normal_low,normal_high,critical_low,critical_high,normal_values
            2823-3,Potassium,numeric,mmol/L,3.5,5.0,2.5,6.5,
            718-7,Hemoglobin,numeric,g/dL,12,17.5,,,
            5799-2,Leukocyte esterase,text,,,,,,Urine leukocytes not detected (finding)
            """));
    private static final Set<String> PATIENTS = Set.of("p-1");

    private final ObservationCsvReader reader = new ObservationCsvReader(TABLE);
    private final ResultInterpreter interpreter = new ResultInterpreter();

    private List<LabResult> read(String rows, ImportCounters counters) {
        try (Stream<LabResult> s = reader.read(new StringReader(HEADER + rows), PATIENTS, counters)) {
            return s.toList();
        }
    }

    private static String row(String category, String code, String value, String units, String type) {
        return "2020-03-01T08:00:00Z,p-1,enc-1,%s,%s,Some description,%s,%s,%s\n".formatted(category, code, value, units, type);
    }

    @Test
    void mapsNumericRowToNumericResultWithTableRanges() {
        ImportCounters counters = new ImportCounters();
        List<LabResult> results = read(row("laboratory", "2823-3", "4.2", "mmol/L", "numeric"), counters);

        assertThat(results).containsExactly(new NumericResult("p-1", "2823-3",
                Instant.parse("2020-03-01T08:00:00Z"), 4.2, "mmol/L", new Range(3.5, 5.0), new Range(2.5, 6.5)));
        assertThat(counters.resultsImported()).isEqualTo(1);
    }

    @Test
    void numericResultWithoutCriticalRangeInTableHasNone() {
        List<LabResult> results = read(row("laboratory", "718-7", "13.1", "g/dL", "numeric"), new ImportCounters());

        assertThat(results).singleElement().isInstanceOfSatisfying(NumericResult.class,
                n -> assertThat(n.criticalRange()).isNull());
    }

    @Test
    void emptyUnitsFallBackToTheTableUnit() {
        List<LabResult> results = read(row("laboratory", "2823-3", "4.2", "", "numeric"), new ImportCounters());

        assertThat(results).singleElement().isInstanceOfSatisfying(NumericResult.class,
                n -> assertThat(n.unit()).isEqualTo("mmol/L"));
    }

    @Test
    void mapsTextRowToTextResultWithNormalValues() {
        List<LabResult> results = read(
                row("laboratory", "5799-2", "Urine leukocytes not detected (finding)", "{nominal}", "text"), new ImportCounters());

        assertThat(results).singleElement().isInstanceOfSatisfying(TextResult.class, t -> {
            assertThat(t.value()).isEqualTo("Urine leukocytes not detected (finding)");
            assertThat(t.normalValues()).containsExactly("Urine leukocytes not detected (finding)");
        });
    }

    @Test
    void importedResultsFeedTheLab3Interpreter() {
        List<LabResult> results = read(
                row("laboratory", "2823-3", "4.2", "mmol/L", "numeric")      // normal
                        + row("laboratory", "2823-3", "5.8", "mmol/L", "numeric")   // abnormal
                        + row("laboratory", "2823-3", "7.0", "mmol/L", "numeric")   // critical
                        + row("laboratory", "718-7", "5.0", "g/dL", "numeric")      // abnormal, no critical range
                        + row("laboratory", "5799-2", "Urine leukocytes not detected (finding)", "{nominal}", "text")
                        + row("laboratory", "5799-2", "Urine leukocyte test one plus (finding)", "{nominal}", "text"),
                new ImportCounters());

        assertThat(results).extracting(interpreter::interpret).containsExactly(
                Interpretation.NORMAL, Interpretation.ABNORMAL, Interpretation.CRITICAL,
                Interpretation.ABNORMAL, Interpretation.NORMAL, Interpretation.ABNORMAL);
    }

    @Test
    void ignoresNonLaboratoryCategoriesWithoutCounting() {
        ImportCounters counters = new ImportCounters();
        List<LabResult> results = read(
                row("vital-signs", "8302-2", "167.3", "cm", "numeric") + row("survey", "2823-3", "4.2", "mmol/L", "numeric"),
                counters);

        assertThat(results).isEmpty();
        assertThat(counters.resultsImported() + counters.resultsSkippedUnknownCode() + counters.resultsMalformed()).isZero();
    }

    @Test
    void skipsAndCountsCodesMissingFromTheReferenceTable() {
        ImportCounters counters = new ImportCounters();
        List<LabResult> results = read(row("laboratory", "99999-9", "1", "mg/dL", "numeric")
                + row("laboratory", "2823-3", "4.2", "mmol/L", "numeric"), counters);

        assertThat(results).hasSize(1);
        assertThat(counters.resultsSkippedUnknownCode()).isEqualTo(1);
        assertThat(counters.resultsMalformed()).isZero();
    }

    @Test
    void logsAndSkipsMalformedRowsAndKeepsGoing() {
        ImportCounters counters = new ImportCounters();
        String rows = row("laboratory", "2823-3", "4.2", "mmol/L", "numeric")
                + row("laboratory", "2823-3", "", "mmol/L", "numeric")               // empty value
                + row("laboratory", "2823-3", "abc", "mmol/L", "numeric")            // not a number
                + row("laboratory", "2823-3", "NaN", "mmol/L", "numeric")            // NaN rejected by the model
                + row("laboratory", "2823-3", "4.2", "mmol/L", "boolean")            // unsupported TYPE
                + "not-a-date,p-1,enc-1,laboratory,2823-3,d,4.2,mmol/L,numeric\n"     // bad date
                + "2020-03-01T08:00:00Z,someone-else,enc-1,laboratory,2823-3,d,4.2,mmol/L,numeric\n" // unknown patient
                + "2020-03-01T08:00:00Z,p-1\n"                                       // short row
                + row("laboratory", "718-7", "13.1", "g/dL", "numeric");

        List<LabResult> results = read(rows, counters);

        assertThat(results).extracting(LabResult::loincCode).containsExactly("2823-3", "718-7");
        assertThat(counters.resultsImported()).isEqualTo(2);
        assertThat(counters.resultsMalformed()).isEqualTo(7);
        assertThat(counters.resultsTypeMismatch()).isZero();
    }

    @Test
    void countsTypeMismatchesSeparatelyFromMalformedRows() {
        ImportCounters counters = new ImportCounters();
        List<LabResult> results = read(
                row("laboratory", "5799-2", "0.0", "{presence}", "numeric")      // numeric value for a text lab (real Synthea quirk)
                        + row("laboratory", "2823-3", "Negative", "mmol/L", "text") // text value for a numeric lab
                        + row("laboratory", "2823-3", "4.2", "mmol/L", "numeric"),
                counters);

        assertThat(results).hasSize(1);
        assertThat(counters.resultsImported()).isEqualTo(1);
        assertThat(counters.resultsTypeMismatch()).isEqualTo(2);
        assertThat(counters.resultsMalformed()).isZero();
        assertThat(counters.resultsSkippedUnknownCode()).isZero();
    }

    @Test
    void handlesQuotedDescriptionsWithCommasAndQuotes() {
        String rows = "2020-03-01T08:00:00Z,p-1,enc-1,laboratory,2823-3,\"Potassium, \"\"serum\"\" level\",4.2,mmol/L,numeric\n";

        assertThat(read(rows, new ImportCounters())).hasSize(1);
    }
}
