package com.medlab.common.loinc;

import java.util.Optional;

/** Where {@link LoincCatalog} gets entries from. Implementations must be thread-safe. */
@FunctionalInterface
public interface LoincSource {

    /** Returns the entry for the code, or empty if the code is unknown. Never returns null. */
    Optional<LoincEntry> load(String code);
}
