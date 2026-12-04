package com.amalitech.training.dua.parser;

import com.amalitech.training.dua.domain.ManifestRecord;

public final class ManifestLineParser {

    private ManifestLineParser() {
    }

    // Same behaviour as the starter: a bad line throws an unchecked exception (defect #5).
    public static ManifestRecord parse(String line) {
        String[] p = line.split(",");
        return new ManifestRecord(p[0], p[1], p[2], Long.parseLong(p[3]));
    }
}