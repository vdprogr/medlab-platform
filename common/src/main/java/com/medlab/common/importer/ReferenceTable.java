package com.medlab.common.importer;

import com.medlab.common.model.Range;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.io.Reader;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.util.Arrays;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.stream.Collectors;
import org.apache.commons.csv.CSVFormat;
import org.apache.commons.csv.CSVParser;
import org.apache.commons.csv.CSVRecord;

/**
 * Reference ranges and normal text values per LOINC code, loaded from a CSV resource. A LOINC-based
 * catalog may replace it later (LAB-5).
 */
public final class ReferenceTable {

    public static final String DEFAULT_RESOURCE = "/lab-reference.csv";

    private final Map<String, ReferenceEntry> byCode;

    private ReferenceTable(Map<String, ReferenceEntry> byCode) {
        this.byCode = Map.copyOf(byCode);
    }

    public static ReferenceTable loadDefault() {
        InputStream in = ReferenceTable.class.getResourceAsStream(DEFAULT_RESOURCE);
        if (in == null) {
            throw new IllegalStateException("Missing classpath resource " + DEFAULT_RESOURCE);
        }
        try (Reader reader = new InputStreamReader(in, StandardCharsets.UTF_8)) {
            return parse(reader);
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }

    public static ReferenceTable parse(Reader reader) {
        Map<String, ReferenceEntry> entries = new LinkedHashMap<>();
        try (CSVParser parser = CSVFormat.DEFAULT.builder()
                .setHeader().setSkipHeaderRecord(true).setIgnoreEmptyLines(true).get().parse(reader)) {
            for (CSVRecord record : parser) {
                ReferenceEntry entry;
                try {
                    entry = toEntry(record);
                } catch (RuntimeException e) {
                    throw new IllegalArgumentException(
                            "Invalid reference table row " + record.getRecordNumber() + ": " + e.getMessage(), e);
                }
                if (entries.put(entry.loincCode(), entry) != null) {
                    throw new IllegalArgumentException("Duplicate LOINC code in reference table: " + entry.loincCode());
                }
            }
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
        return new ReferenceTable(entries);
    }

    public Optional<ReferenceEntry> find(String loincCode) {
        return Optional.ofNullable(byCode.get(loincCode));
    }

    public int size() {
        return byCode.size();
    }

    private static ReferenceEntry toEntry(CSVRecord r) {
        ReferenceEntry.Kind kind = ReferenceEntry.Kind.valueOf(r.get("type").trim().toUpperCase(java.util.Locale.ROOT));
        Range normal = range(r.get("normal_low"), r.get("normal_high"), "normal");
        Range critical = range(r.get("critical_low"), r.get("critical_high"), "critical");
        Set<String> normalValues = r.get("normal_values").isBlank()
                ? Set.of()
                : Arrays.stream(r.get("normal_values").split("\\|")).map(String::strip).collect(Collectors.toSet());
        return new ReferenceEntry(r.get("loinc").strip(), r.get("description").strip(), kind,
                r.get("unit").strip(), normal, critical, normalValues);
    }

    /** Both bounds blank means "no range"; exactly one blank is an error. */
    private static Range range(String low, String high, String name) {
        boolean noLow = low.isBlank();
        boolean noHigh = high.isBlank();
        if (noLow && noHigh) {
            return null;
        }
        if (noLow || noHigh) {
            throw new IllegalArgumentException(name + " range needs both low and high");
        }
        return new Range(Double.parseDouble(low.strip()), Double.parseDouble(high.strip()));
    }
}
