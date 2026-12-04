package com.amalitech.training.dua.domain;

public record ExportConsignment() implements ConsignmentType {

    @Override
    public String code() {
        return "EXPORT";
    }

    @Override
    public long limitKg() {
        return 26_000;
    }

    @Override
    public String limitLabel() {
        return "export";
    }
}