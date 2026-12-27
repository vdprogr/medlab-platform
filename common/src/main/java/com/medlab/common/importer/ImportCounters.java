package com.medlab.common.importer;

import java.util.concurrent.atomic.AtomicLong;

/** Thread-safe counters shared by the readers and the importer. */
public final class ImportCounters {

    private final AtomicLong patientsImported = new AtomicLong();
    private final AtomicLong patientsMalformed = new AtomicLong();
    private final AtomicLong resultsImported = new AtomicLong();
    private final AtomicLong resultsSkippedUnknownCode = new AtomicLong();
    private final AtomicLong resultsTypeMismatch = new AtomicLong();
    private final AtomicLong resultsMalformed = new AtomicLong();

    void patientImported() {
        patientsImported.incrementAndGet();
    }

    void patientMalformed() {
        patientsMalformed.incrementAndGet();
    }

    void resultImported() {
        resultsImported.incrementAndGet();
    }

    void resultSkippedUnknownCode() {
        resultsSkippedUnknownCode.incrementAndGet();
    }

    void resultTypeMismatch() {
        resultsTypeMismatch.incrementAndGet();
    }

    void resultMalformed() {
        resultsMalformed.incrementAndGet();
    }

    public long patientsImported() {
        return patientsImported.get();
    }

    public long patientsMalformed() {
        return patientsMalformed.get();
    }

    public long resultsImported() {
        return resultsImported.get();
    }

    public long resultsSkippedUnknownCode() {
        return resultsSkippedUnknownCode.get();
    }

    /** Rows whose TYPE contradicts the reference table, e.g. a numeric value for a text lab. */
    public long resultsTypeMismatch() {
        return resultsTypeMismatch.get();
    }

    public long resultsMalformed() {
        return resultsMalformed.get();
    }
}
