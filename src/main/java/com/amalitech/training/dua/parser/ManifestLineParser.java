package com.amalitech.training.dua.parser;

import com.amalitech.training.dua.domain.ConsignmentTypes;
import com.amalitech.training.dua.domain.ManifestRecord;

public final class ManifestLineParser {

    private ManifestLineParser() {
    }

    public static ManifestRecord parse(String line) {
        String[] parts = line.split(",");
        return new ManifestRecord(
                parts[0],
                parts[1],
                ConsignmentTypes.fromCode(parts[2]),
                Long.parseLong(parts[3]));
    }
}