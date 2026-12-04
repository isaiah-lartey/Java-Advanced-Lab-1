package com.amalitech.training.dua.domain;

public record ExportConsignment(String code, long limitKg, String limitLabel)
        implements ConsignmentType {

    public ExportConsignment() {
        this("EXPORT", 26_000, "export");
    }
}