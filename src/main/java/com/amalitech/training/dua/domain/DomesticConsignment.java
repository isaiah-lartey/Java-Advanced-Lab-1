package com.amalitech.training.dua.domain;

public record DomesticConsignment(String code, long limitKg, String limitLabel)
        implements ConsignmentType {

    public DomesticConsignment() {
        this("DOMESTIC", 28_000, "domestic");
    }
}