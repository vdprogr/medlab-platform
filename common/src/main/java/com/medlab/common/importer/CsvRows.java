package com.medlab.common.importer;

import java.io.IOException;
import java.io.Reader;
import java.io.UncheckedIOException;
import java.util.Iterator;
import java.util.Optional;
import java.util.Spliterator;
import java.util.Spliterators;
import java.util.stream.Stream;
import java.util.stream.StreamSupport;
import org.apache.commons.csv.CSVFormat;
import org.apache.commons.csv.CSVParser;
import org.apache.commons.csv.CSVRecord;

/**
 * Lazy, streaming CSV rows mapped to domain objects. Nothing is read until the stream is consumed,
 * and only a small buffer is held. Malformed rows are logged, counted through {@code onMalformed}
 * and skipped; they never fail the stream.
 */
final class CsvRows {

    private static final System.Logger LOG = System.getLogger(CsvRows.class.getName());
    private static final int MAX_CONSECUTIVE_PARSE_ERRORS = 100;

    private CsvRows() {
    }

    /** Maps one row; empty means "intentionally ignored". Throwing a RuntimeException means "malformed". */
    @FunctionalInterface
    interface RowMapper<T> {
        Optional<T> map(CSVRecord record);
    }

    static <T> Stream<T> stream(Reader reader, String source, RowMapper<T> mapper, Runnable onMalformed) {
        CSVParser parser;
        try {
            parser = CSVFormat.DEFAULT.builder()
                    .setHeader()
                    .setSkipHeaderRecord(true)
                    .setIgnoreEmptyLines(true)
                    .get()
                    .parse(reader);
        } catch (IOException e) {
            throw new UncheckedIOException("Cannot read " + source, e);
        }
        Iterator<T> iterator = new RowIterator<>(parser, source, mapper, onMalformed);
        return StreamSupport.stream(
                        Spliterators.spliteratorUnknownSize(iterator, Spliterator.ORDERED | Spliterator.NONNULL), false)
                .onClose(() -> closeQuietly(parser));
    }

    private static void closeQuietly(CSVParser parser) {
        try {
            parser.close();
        } catch (IOException e) {
            LOG.log(System.Logger.Level.WARNING, "Failed to close CSV parser: {0}", e.getMessage());
        }
    }

    private static final class RowIterator<T> implements Iterator<T> {

        private final CSVParser parser;
        private final Iterator<CSVRecord> records;
        private final String source;
        private final RowMapper<T> mapper;
        private final Runnable onMalformed;
        private T next;
        private int consecutiveParseErrors;

        RowIterator(CSVParser parser, String source, RowMapper<T> mapper, Runnable onMalformed) {
            this.parser = parser;
            this.records = parser.iterator();
            this.source = source;
            this.mapper = mapper;
            this.onMalformed = onMalformed;
        }

        @Override
        public boolean hasNext() {
            while (next == null) {
                CSVRecord record;
                try {
                    if (!records.hasNext()) {
                        return false;
                    }
                    record = records.next();
                    consecutiveParseErrors = 0;
                } catch (UncheckedIOException | IllegalStateException e) {
                    LOG.log(System.Logger.Level.WARNING, "{0}: unreadable CSV data near line {1}, skipped: {2}",
                            source, parser.getCurrentLineNumber(), e.getMessage());
                    onMalformed.run();
                    if (++consecutiveParseErrors >= MAX_CONSECUTIVE_PARSE_ERRORS) {
                        LOG.log(System.Logger.Level.ERROR, "{0}: too many consecutive parse errors, stopping", source);
                        return false;
                    }
                    continue;
                }
                try {
                    if (!record.isConsistent()) {
                        throw new IllegalArgumentException(
                                "expected %d columns but found %d".formatted(parser.getHeaderNames().size(), record.size()));
                    }
                    Optional<T> mapped = mapper.map(record);
                    if (mapped.isPresent()) {
                        next = mapped.get();
                    }
                } catch (RuntimeException e) {
                    LOG.log(System.Logger.Level.WARNING, "{0}: malformed row {1} skipped: {2}",
                            source, record.getRecordNumber(), e.getMessage());
                    onMalformed.run();
                }
            }
            return true;
        }

        @Override
        public T next() {
            if (!hasNext()) {
                throw new java.util.NoSuchElementException();
            }
            T result = next;
            next = null;
            return result;
        }
    }
}
