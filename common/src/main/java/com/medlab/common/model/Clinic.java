package com.medlab.common.model;

public record Clinic(String id, String name) {

    public Clinic {
        Patient.requireNotBlank(id, "id");
        Patient.requireNotBlank(name, "name");
    }
}
