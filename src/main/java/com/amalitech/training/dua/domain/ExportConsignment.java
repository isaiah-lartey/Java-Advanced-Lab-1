package com.amalitech.training.dua.domain;

public record ExportConsignment() implements ConsignmentType {

    // Per-container limit carried over unchanged from the original program: 26,000 kg export.
    private static final long LIMIT_KG = 26_000;

    @Override
    public String code() {
        return "EXPORT";
    }

    @Override
    public long limitKg() {
        return LIMIT_KG;
    }

    @Override
    public String limitLabel() {
        return "export";
    }

    @Override
    public boolean isOverweight(long weightKg) {
        return weightKg > LIMIT_KG;
    }
}