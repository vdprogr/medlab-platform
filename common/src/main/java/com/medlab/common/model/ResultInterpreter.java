package com.medlab.common.model;

import java.util.Locale;

public final class ResultInterpreter {

    public Interpretation interpret(LabResult result) {
        return switch (result) {
            case NumericResult n -> interpretNumeric(n);
            case TextResult t -> interpretText(t);
        };
    }

    private static Interpretation interpretNumeric(NumericResult n) {
        if (n.criticalRange() != null && !n.criticalRange().contains(n.value())) {
            return Interpretation.CRITICAL;
        }
        if (!n.normalRange().contains(n.value())) {
            return Interpretation.ABNORMAL;
        }
        return Interpretation.NORMAL;
    }

    private static Interpretation interpretText(TextResult t) {
        String value = t.value().toLowerCase(Locale.ROOT);
        boolean normal = t.normalValues().stream()
                .anyMatch(v -> v.toLowerCase(Locale.ROOT).equals(value));
        return normal ? Interpretation.NORMAL : Interpretation.ABNORMAL;
    }
}
