package com.amalitech.training.dua.domain;

public sealed interface ConsignmentType permits DomesticConsignment, ExportConsignment {
    String code();

    long limitKg();

    String limitLabel();

    boolean isOverweight(long weightKg);
}