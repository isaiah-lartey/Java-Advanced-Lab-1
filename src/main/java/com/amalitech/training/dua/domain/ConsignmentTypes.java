package com.amalitech.training.dua.domain;

import java.util.Map;

public final class ConsignmentTypes {

    // Sharing these stateless records is safe.
    // ConsignmentTypesTest guards registration of each permitted type.
    private static final ConsignmentType DOMESTIC = new DomesticConsignment();
    private static final ConsignmentType EXPORT = new ExportConsignment();

    private static final Map<String, ConsignmentType> BY_CODE = Map.of(
            DOMESTIC.code(), DOMESTIC,
            EXPORT.code(), EXPORT);

    private ConsignmentTypes() {
    }

    public static ConsignmentType fromCode(String code) {
        ConsignmentType type = BY_CODE.get(code);
        if (type == null) {
            throw new IllegalArgumentException("Unknown consignment type: " + code);
        }
        return type;
    }
}