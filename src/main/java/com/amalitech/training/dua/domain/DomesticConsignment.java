package com.amalitech.training.dua.domain;

public record DomesticConsignment() implements ConsignmentType {

    // Per-container limit carried over unchanged from the original program: 28,000 kg domestic.
    private static final long LIMIT_KG = 28_000;

    @Override
    public String code() {
        return "DOMESTIC";
    }

    @Override
    public long limitKg() {
        return LIMIT_KG;
    }

    @Override
    public String limitLabel() {
        return "domestic";
    }

    @Override
    public boolean isOverweight(long weightKg) {
        return weightKg > LIMIT_KG;
    }
}