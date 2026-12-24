package com.medlab.common.model;

/** Inclusive numeric range: a value equal to low or high is inside. */
public record Range(double low, double high) {

    public Range {
        if (Double.isNaN(low) || Double.isNaN(high)) {
            throw new IllegalArgumentException("range bounds must not be NaN");
        }
        if (low > high) {
            throw new IllegalArgumentException("low must be <= high: " + low + " > " + high);
        }
    }

    public boolean contains(double value) {
        return value >= low && value <= high;
    }
}
