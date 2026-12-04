package com.amalitech.training.dua.cli;

import com.amalitech.training.dua.config.TallyConfig;
import com.amalitech.training.dua.repository.FileManifestRepository;
import com.amalitech.training.dua.report.TallyReport;
import com.amalitech.training.dua.service.TallyService;
import com.amalitech.training.dua.tools.DataGenerator;
import com.amalitech.training.dua.tools.StressRunner;

import java.nio.file.Path;

public final class CommandLine {

    private CommandLine() {
    }

    public static void execute(String[] args) throws Exception {
        Command command = Command.fromName(args.length > 0 ? args[0] : "run");
        switch (command) {
            case GENERATE -> DataGenerator.generate(args.length > 1
                    ? Path.of(args[1])
                    : TallyConfig.DATA_DIR);
            case STRESS -> StressRunner.run(
                    args.length > 1 ? Integer.parseInt(args[1]) : TallyConfig.DEFAULT_STRESS_RUNS,
                    args.length > 2 ? Integer.parseInt(args[2]) : TallyConfig.DEFAULT_STRESS_THREADS);
            case RUN -> {
                TallyService service = new TallyService(new FileManifestRepository(TallyConfig.DATA_DIR));
                TallyReport.print(service.tally(TallyConfig.DEFAULT_THREADS));
            }
        }
    }
}