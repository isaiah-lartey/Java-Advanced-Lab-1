package com.amalitech.training.dua.domain;

public record DomesticConsignment() implements ConsignmentType {

    @Override
    public String code() {
        return "DOMESTIC";
    }

    @Override
    public long limitKg() {
        return 28_000;
    }

    @Override
    public String limitLabel() {
        return "domestic";
    }
}