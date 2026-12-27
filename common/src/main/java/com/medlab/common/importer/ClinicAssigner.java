package com.medlab.common.importer;

/**
 * Deterministic patient -> clinic assignment: 300 clinics "CL-001".."CL-300",
 * index = abs(patientId.hashCode()) % 300 + 1. The same ids are used by the generated clinics
 * in the Clinic API task.
 */
public final class
ClinicAssigner {

    public static final int CLINIC_COUNT = 300;

    private ClinicAssigner() {
    }

    public static String clinicIdFor(String patientId) {
        int hash = patientId.hashCode();
        // Math.abs(Integer.MIN_VALUE) is still negative; map it to 0 so the index stays in range.
        int abs = hash == Integer.MIN_VALUE ? 0 : Math.abs(hash);
        return "CL-%03d".formatted(abs % CLINIC_COUNT + 1);
    }
}
