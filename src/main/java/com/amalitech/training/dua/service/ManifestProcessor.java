package com.amalitech.training.dua.service;

import com.amalitech.training.dua.domain.DomesticConsignment;
import com.amalitech.training.dua.domain.ExportConsignment;
import com.amalitech.training.dua.domain.ManifestRecord;
import com.amalitech.training.dua.domain.ManifestTally;
import com.amalitech.training.dua.domain.OverweightFlag;
import com.amalitech.training.dua.exception.ManifestReadException;
import com.amalitech.training.dua.parser.ManifestLineParser;
import com.amalitech.training.dua.repository.ManifestRepository;

import java.io.IOException;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.atomic.AtomicInteger;

public class ManifestProcessor {

    private final ManifestRepository repository;

    public ManifestProcessor(ManifestRepository repository) {
        this.repository = repository;
    }

    public ManifestTally process(Path manifest) throws ManifestReadException {
        ManifestAccumulator accumulator = new ManifestAccumulator();
        AtomicInteger lineNumber = new AtomicInteger();
        try {
            repository.readLines(manifest, line -> accumulator.add(
                    ManifestLineParser.parse(line, manifest, lineNumber.incrementAndGet())));
        } catch (IOException e) {
            throw new ManifestReadException(manifest, e);
        }
        return accumulator.toTally();
    }

    private static final class ManifestAccumulator {
        private final Map<String, Long> weightByVessel = new HashMap<>();
        private final List<OverweightFlag> flags = new ArrayList<>();
        private long overweightContainers;

        private void add(ManifestRecord record) {
            weightByVessel.merge(record.vessel(), record.weightKg(), Long::sum);
            if (isOverweight(record)) {
                overweightContainers++;
                flags.add(new OverweightFlag(
                        record.containerId(), record.vessel(), record.weightKg(), record.type()));
            }
        }

        private ManifestTally toTally() {
            return new ManifestTally(weightByVessel, overweightContainers, flags);
        }

        private boolean isOverweight(ManifestRecord record) {
            return switch (record.type()) {
                case DomesticConsignment domestic -> record.weightKg() > domestic.limitKg();
                case ExportConsignment export -> record.weightKg() > export.limitKg();
            };
        }
    }
}