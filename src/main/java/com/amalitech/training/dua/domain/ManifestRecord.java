package com.amalitech.training.dua.domain;

public record ManifestRecord(
        String vessel,
        String containerId,
        ConsignmentType type,
        long weightKg) {
}