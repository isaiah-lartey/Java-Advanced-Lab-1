package com.amalitech.training.dua.service;

import com.amalitech.training.dua.domain.DomesticConsignment;
import com.amalitech.training.dua.domain.ExportConsignment;
import com.amalitech.training.dua.domain.ManifestRecord;
import com.amalitech.training.dua.domain.TallyResult;
import com.amalitech.training.dua.parser.ManifestLineParser;
import com.amalitech.training.dua.repository.ManifestRepository;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.file.Path;
import java.util.concurrent.atomic.AtomicInteger;

public class ManifestProcessor {

    private final ManifestRepository repository;
    private final TallyResult result;

    public ManifestProcessor(ManifestRepository repository, TallyResult result) {
        this.repository = repository;
        this.result = result;
    }

    public void process(Path manifest) {
        AtomicInteger lineNumber = new AtomicInteger();
        try {
            repository.readLines(manifest, line -> apply(
                    ManifestLineParser.parse(line, manifest, lineNumber.incrementAndGet())));
        } catch (IOException e) {
            throw new UncheckedIOException("Could not read manifest " + manifest, e);
        }
    }

    private void apply(ManifestRecord record) {
        result.addWeight(record.vessel(), record.weightKg());

        if (isOverweight(record)) {
            result.countOverweight();
            result.addWarning("Overweight: " + record.containerId() + " on " + record.vessel() + ", "
                    + record.weightKg() + " kg (" + record.type().limitLabel() + " limit "
                    + record.type().limitKg() + ")");
        }
    }

    private boolean isOverweight(ManifestRecord record) {
        return switch (record.type()) {
            case DomesticConsignment domestic -> record.weightKg() > domestic.limitKg();
            case ExportConsignment export -> record.weightKg() > export.limitKg();
        };
    }
}