package com.amalitech.training.dua.parser;

import com.amalitech.training.dua.domain.ConsignmentType;
import com.amalitech.training.dua.domain.ConsignmentTypes;
import com.amalitech.training.dua.domain.ManifestRecord;
import com.amalitech.training.dua.exception.MalformedManifestException;

import java.nio.file.Path;

public final class ManifestLineParser {

    private static final String[] FIELD_NAMES = {
            "vessel", "container ID", "consignment type", "weight"
    };

    private ManifestLineParser() {
    }

    public static ManifestRecord parse(String line, Path file, int lineNumber) {
        String[] parts = line.split(",", -1);
        if (parts.length != FIELD_NAMES.length) {
            throw new MalformedManifestException(file, lineNumber,
                    "Expected " + FIELD_NAMES.length + " fields, found " + parts.length);
        }

        for (int i = 0; i < parts.length; i++) {
            if (parts[i].isBlank()) {
                throw new MalformedManifestException(file, lineNumber,
                        "Field '" + FIELD_NAMES[i] + "' must not be blank");
            }
        }

        ConsignmentType type;
        try {
            type = ConsignmentTypes.fromCode(parts[2]);
        } catch (IllegalArgumentException e) {
            throw new MalformedManifestException(file, lineNumber,
                    "Unknown consignment type: " + parts[2], e);
        }

        long weightKg;
        try {
            weightKg = Long.parseLong(parts[3]);
        } catch (NumberFormatException e) {
            throw new MalformedManifestException(file, lineNumber,
                    "Invalid weight: " + parts[3], e);
        }

        try {
            return new ManifestRecord(parts[0], parts[1], type, weightKg);
        } catch (IllegalArgumentException exception) {
            throw new MalformedManifestException(
                    file, lineNumber, exception.getMessage(), exception);
        }
    }
}