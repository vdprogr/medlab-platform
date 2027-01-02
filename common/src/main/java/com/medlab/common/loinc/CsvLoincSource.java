package com.medlab.common.loinc;

import com.medlab.common.importer.ReferenceEntry;
import com.medlab.common.importer.ReferenceTable;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.io.Reader;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.util.Objects;
import java.util.Optional;
import java.util.function.Supplier;

/**
 * Reads LOINC entries from the reference CSV ({@code lab-reference.csv}). The file is parsed once, on
 * the first lookup, using double-checked locking on a volatile field, so concurrent first calls parse it
 * only once and later calls take no lock.
 */
public final class CsvLoincSource implements LoincSource {

    private final Supplier<Reader> readerSupplier;
    private final Object lock = new Object();
    private volatile ReferenceTable table;

    public CsvLoincSource(Supplier<Reader> readerSupplier) {
        this.readerSupplier = Objects.requireNonNull(readerSupplier, "readerSupplier must not be null");
    }

    /** Source backed by the classpath resource {@code /lab-reference.csv}. */
    public static CsvLoincSource defaultSource() {
        return new CsvLoincSource(CsvLoincSource::openDefaultResource);
    }

    @Override
    public Optional<LoincEntry> load(String code) {
        return table().find(code).map(CsvLoincSource::toEntry);
    }

    private ReferenceTable table() {
        ReferenceTable result = table;
        if (result == null) {
            synchronized (lock) {
                result = table;
                if (result == null) {
                    try (Reader reader = readerSupplier.get()) {
                        result = ReferenceTable.parse(reader);
                    } catch (IOException e) {
                        throw new UncheckedIOException(e);
                    }
                    table = result;
                }
            }
        }
        return result;
    }

    private static LoincEntry toEntry(ReferenceEntry e) {
        return new LoincEntry(e.loincCode(), e.description(), e.unit(), e.normalRange(), e.criticalRange(),
                e.normalValues());
    }

    private static Reader openDefaultResource() {
        InputStream in = CsvLoincSource.class.getResourceAsStream(ReferenceTable.DEFAULT_RESOURCE);
        if (in == null) {
            throw new IllegalStateException("Missing classpath resource " + ReferenceTable.DEFAULT_RESOURCE);
        }
        return new InputStreamReader(in, StandardCharsets.UTF_8);
    }
}
