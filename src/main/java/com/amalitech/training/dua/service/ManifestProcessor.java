package com.amalitech.training.dua.service;

import com.amalitech.training.dua.domain.ManifestRecord;
import com.amalitech.training.dua.domain.TallyResult;
import com.amalitech.training.dua.parser.ManifestLineParser;
import com.amalitech.training.dua.repository.ManifestRepository;

import java.io.BufferedReader;
import java.io.IOException;
import java.nio.file.Path;

// One manifest file in, its records added to the shared result.
public class ManifestProcessor {

    private final ManifestRepository repository;
    private final TallyResult result;

    public ManifestProcessor(ManifestRepository repository, TallyResult result) {
        this.repository = repository;
        this.result = result;
    }

    public void process(Path manifest) {
        try {
            BufferedReader r = repository.open(manifest);
            String line;
            while ((line = r.readLine()) != null) {
                apply(ManifestLineParser.parse(line));
            }
        } catch (IOException e) {
            System.out.println("could not read " + manifest + ": " + e.getMessage());
        }
    }

    // Limits are still duplicated here and in the generator (defect #11).
    private void apply(ManifestRecord rec) {
        if (rec.type().equals("DOMESTIC")) {
            result.addWeight(rec.vessel(), rec.weightKg());
            if (rec.weightKg() > 28000) {
                result.countOverweight();
                result.addWarning("Overweight: " + rec.containerId() + " on " + rec.vessel() + ", "
                        + rec.weightKg() + " kg (domestic limit 28000)");
            }
        } else if (rec.type().equals("EXPORT")) {
            result.addWeight(rec.vessel(), rec.weightKg());
            if (rec.weightKg() > 26000) {
                result.countOverweight();
                result.addWarning("Overweight: " + rec.containerId() + " on " + rec.vessel() + ", "
                        + rec.weightKg() + " kg (export limit 26000)");
            }
        }
    }
}