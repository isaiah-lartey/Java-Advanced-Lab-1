package com.amalitech.training.dua.cli;

import com.amalitech.training.dua.config.TallyConfig;
import com.amalitech.training.dua.exception.TallyIncompleteException;
import com.amalitech.training.dua.repository.FileManifestRepository;
import com.amalitech.training.dua.report.TallyReport;
import com.amalitech.training.dua.service.TallyService;
import com.amalitech.training.dua.tools.DataGenerator;
import com.amalitech.training.dua.tools.StressRunner;

import java.io.IOException;
import java.nio.file.Path;
import java.util.concurrent.TimeoutException;

public final class CommandLine {

    private CommandLine() {
    }

    public static void execute(String[] args)
            throws IOException, InterruptedException, TimeoutException, TallyIncompleteException {
        Command command = Command.fromName(args.length > 0 ? args[0] : "run");
        switch (command) {
            case GENERATE -> DataGenerator.generate(args.length > 1
                    ? Path.of(args[1])
                    : TallyConfig.DATA_DIR);
            case STRESS -> StressRunner.run(
                    args.length > 1 ? parsePositiveInteger(args[1], "Run count")
                            : TallyConfig.DEFAULT_STRESS_RUNS,
                    args.length > 2 ? parsePositiveInteger(args[2], "Thread count")
                            : TallyConfig.DEFAULT_STRESS_THREADS);
            case RUN -> runTally();
        }
    }

    static int parsePositiveInteger(String value, String argumentName) {
        int parsedValue;
        try {
            parsedValue = Integer.parseInt(value);
        } catch (NumberFormatException exception) {
            throw new IllegalArgumentException(
                    argumentName + " must be a positive integer: " + value, exception);
        }
        if (parsedValue < 1) {
            throw new IllegalArgumentException(argumentName + " must be at least 1");
        }
        return parsedValue;
    }

    private static void runTally()
            throws IOException, InterruptedException, TimeoutException, TallyIncompleteException {
        FileManifestRepository repository = new FileManifestRepository(TallyConfig.DATA_DIR);
        TallyService service = new TallyService(repository);
        TallyReport.print(service.tally(TallyConfig.DEFAULT_THREADS));
    }
}