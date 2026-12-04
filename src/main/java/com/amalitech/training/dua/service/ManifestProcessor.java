package com.amalitech.training.dua.service;

import com.amalitech.training.dua.domain.ManifestRecord;
import com.amalitech.training.dua.domain.ManifestTally;
import com.amalitech.training.dua.domain.OverweightFlag;
import com.amalitech.training.dua.exception.MalformedManifestException;
import com.amalitech.training.dua.exception.ManifestReadException;
import com.amalitech.training.dua.parser.ManifestLineParser;
import com.amalitech.training.dua.repository.ManifestRepository;

import java.io.IOException;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

public class ManifestProcessor {

    private final ManifestRepository repository;

    public ManifestProcessor(ManifestRepository repository) {
        this.repository = repository;
    }

    /**
     * Reads one manifest and returns its private tally.
     *
     * @throws ManifestReadException checked exception if the file cannot be read
     * @throws MalformedManifestException unchecked exception if a line is invalid; it keeps its
     *                                    file and line context through the worker future
     */
    public ManifestTally process(Path manifest) throws ManifestReadException {
        ManifestAccumulator accumulator = new ManifestAccumulator(manifest);
        try {
            repository.readLines(manifest, accumulator::addLine);
        } catch (IOException e) {
            throw new ManifestReadException(manifest, e);
        }
        return accumulator.toTally();
    }

    private static final class ManifestAccumulator {
        private final Path manifest;
        private final Map<String, Long> weightByVessel = new HashMap<>();
        private final List<OverweightFlag> flags = new ArrayList<>();
        private long overweightContainers;
        private int lineNumber;

        private ManifestAccumulator(Path manifest) {
            this.manifest = manifest;
        }

        private void addLine(String line) {
            lineNumber++;
            add(ManifestLineParser.parse(line, manifest, lineNumber));
        }

        private void add(ManifestRecord record) {
            weightByVessel.merge(record.vessel(), record.weightKg(), Long::sum);
            if (record.type().isOverweight(record.weightKg())) {
                overweightContainers++;
                flags.add(new OverweightFlag(
                        record.containerId(), record.vessel(), record.weightKg(), record.type()));
            }
        }

        private ManifestTally toTally() {
            return new ManifestTally(weightByVessel, overweightContainers, flags);
        }
    }
}