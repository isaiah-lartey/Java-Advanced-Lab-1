package com.amalitech.training.dua.domain;

import java.util.Objects;

public record ManifestRecord(
        String vessel,
        String containerId,
        ConsignmentType type,
        long weightKg) {

    public ManifestRecord {
        requireText(vessel, "vessel");
        requireText(containerId, "container ID");
        Objects.requireNonNull(type, "type");
        if (weightKg <= 0) {
            throw new IllegalArgumentException("Weight must be greater than zero: " + weightKg);
        }
    }

    private static void requireText(String value, String fieldName) {
        if (value == null || value.isBlank()) {
            throw new IllegalArgumentException("Field '" + fieldName + "' must not be blank");
        }
    }
}