package com.medlab.common.importer;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.medlab.common.model.Range;
import java.io.StringReader;
import org.junit.jupiter.api.Test;

class ReferenceTableTest {

    private static final String HEADER = "loinc,description,type,unit,normal_low,normal_high,critical_low,critical_high,normal_values\n";

    private static ReferenceTable parse(String rows) {
        return ReferenceTable.parse(new StringReader(HEADER + rows));
    }

    @Test
    void defaultTableHasAtLeastTenCommonLabs() {
        ReferenceTable table = ReferenceTable.loadDefault();
        assertThat(table.size()).isGreaterThanOrEqualTo(10);
        for (String code : new String[] {"2823-3", "718-7", "2160-0", "3094-0", "1751-7", "2345-7", "2339-0"}) {
            assertThat(table.find(code)).as(code).isPresent();
        }
    }

    @Test
    void defaultNumericEntriesHaveNormalRangeAndSaneCriticalRange() {
        ReferenceTable table = ReferenceTable.loadDefault();
        for (String code : new String[] {"2823-3", "718-7", "2160-0", "3094-0", "1751-7", "2345-7", "2339-0", "33914-3"}) {
            ReferenceEntry e = table.find(code).orElseThrow();
            assertThat(e.kind()).isEqualTo(ReferenceEntry.Kind.NUMERIC);
            assertThat(e.unit()).isNotBlank();
            assertThat(e.criticalRange()).as(code).isNotNull();
            assertThat(e.criticalRange().low()).as(code).isLessThanOrEqualTo(e.normalRange().low());
            assertThat(e.criticalRange().high()).as(code).isGreaterThanOrEqualTo(e.normalRange().high());
        }
    }

    @Test
    void defaultTextEntriesHaveNormalValues() {
        ReferenceEntry e = ReferenceTable.loadDefault().find("5799-2").orElseThrow();
        assertThat(e.kind()).isEqualTo(ReferenceEntry.Kind.TEXT);
        assertThat(e.normalValues()).containsExactly("Urine leukocytes not detected (finding)");
    }

    @Test
    void parsesNumericWithAndWithoutCriticalRangeAndTextWithSeveralValues() {
        ReferenceTable table = parse("""
                A-1,Test A,numeric,mg/dL,1,2,0,3,
                B-2,Test B,numeric,mg/dL,1.5,2.5,,,
                C-3,Test C,text,,,,,,Negative|None detected
                """);
        assertThat(table.size()).isEqualTo(3);
        assertThat(table.find("A-1").orElseThrow().criticalRange()).isEqualTo(new Range(0, 3));
        assertThat(table.find("B-2").orElseThrow().criticalRange()).isNull();
        assertThat(table.find("B-2").orElseThrow().normalRange()).isEqualTo(new Range(1.5, 2.5));
        assertThat(table.find("C-3").orElseThrow().normalValues()).containsExactlyInAnyOrder("Negative", "None detected");
        assertThat(table.find("nope")).isEmpty();
    }

    @Test
    void rejectsInvalidTables() {
        assertThatThrownBy(() -> parse("A-1,A,numeric,u,1,2,,,\nA-1,A again,numeric,u,1,2,,,\n"))
                .hasMessageContaining("Duplicate");
        assertThatThrownBy(() -> parse("A-1,A,numeric,u,5,1,,,\n")).hasMessageContaining("row 1");
        assertThatThrownBy(() -> parse("A-1,A,numeric,u,1,2,0,,\n")).hasMessageContaining("both low and high");
        assertThatThrownBy(() -> parse("A-1,A,numeric,,1,2,,,\n")).hasMessageContaining("unit");
        assertThatThrownBy(() -> parse("A-1,A,numeric,u,,,,,\n")).hasMessageContaining("normalRange");
        assertThatThrownBy(() -> parse("A-1,A,text,,,,,,\n")).hasMessageContaining("normal value");
        assertThatThrownBy(() -> parse("A-1,A,boolean,u,1,2,,,\n")).isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> parse("A-1,A,numeric,u,x,2,,,\n")).isInstanceOf(IllegalArgumentException.class);
    }
}
