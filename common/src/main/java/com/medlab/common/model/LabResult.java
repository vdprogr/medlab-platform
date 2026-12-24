package com.medlab.common.model;

import java.time.Instant;

public sealed interface LabResult permits NumericResult, TextResult {

    String patientId();

    String loincCode();

    Instant collectedAt();
}
