package com.medlab.common.loinc;

import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Thread-safe lazy cache of LOINC entries. Each code is loaded from the {@link LoincSource} at most
 * once, including unknown codes (cached as {@code Optional.empty()}, because {@code computeIfAbsent}
 * stores nothing when the mapping function returns null).
 *
 * <p>The source is called inside {@code computeIfAbsent}, so it must be quick and must not touch this
 * catalog (see README).
 */
public final class LoincCatalog {

    private final LoincSource source;
    private final Map<String, Optional<LoincEntry>> cache = new ConcurrentHashMap<>();

    public LoincCatalog(LoincSource source) {
        this.source = Objects.requireNonNull(source, "source must not be null");
    }

    /** Catalog backed by the bundled {@code lab-reference.csv}. */
    public static LoincCatalog withDefaultSource() {
        return new LoincCatalog(CsvLoincSource.defaultSource());
    }

    /** Returns the entry for the code, or empty if unknown. Throws for a null or blank code. */
    public Optional<LoincEntry> find(String code) {
        if (code == null || code.isBlank()) {
            throw new IllegalArgumentException("code must not be blank");
        }
        return cache.computeIfAbsent(code, c -> Objects.requireNonNull(source.load(c),
                "LoincSource must return Optional.empty(), not null"));
    }
}
