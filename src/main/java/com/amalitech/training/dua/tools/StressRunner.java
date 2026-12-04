package com.amalitech.training.dua.tools;

import com.amalitech.training.dua.config.TallyConfig;
import com.amalitech.training.dua.domain.TallyResult;
import com.amalitech.training.dua.repository.FileManifestRepository;
import com.amalitech.training.dua.service.TallyService;

import java.util.concurrent.atomic.AtomicInteger;

// Development tool: runs the tally many times and compares each result with the known answer.
public final class StressRunner {

    private StressRunner() {
    }

    public static void run(int runs, int threads) throws Exception {
        ExpectedAnswer expected = ExpectedAnswer.read(TallyConfig.DATA_DIR.resolve(TallyConfig.EXPECTED_FILE));
        long expGrand = expected.grandTotal(), expScalar = expected.overweightContainers();
        int expWarnings = expected.overweightFlags();
        AtomicInteger crashedWorkers = new AtomicInteger();
        Thread.setDefaultUncaughtExceptionHandler((t, ex) -> crashedWorkers.incrementAndGet());
        FileManifestRepository.resetReaderCounts();
        TallyService service = new TallyService(new FileManifestRepository(TallyConfig.DATA_DIR));
        int wrong = 0, crashedRuns = 0, shown = 0;
        for (int i = 0; i < runs; i++) {
            int before = crashedWorkers.get();
            TallyResult result = service.tally(threads);
            long grand = result.grandTotal();
            boolean crashed = crashedWorkers.get() > before;
            boolean bad = grand != expGrand || result.overweightContainers() != expScalar || result.warningCount() != expWarnings;
            if (crashed) crashedRuns++;
            if (bad) wrong++;
            if ((crashed || bad) && shown++ < 10) {
                System.out.println("run " + i + ": grand " + grand + " (expected " + expGrand + "), overweight containers "
                        + result.overweightContainers() + " (expected " + expScalar + "), overweight flags " + result.warningCount()
                        + " (expected " + expWarnings + ")" + (crashed ? ", a worker thread crashed" : ""));
            }
        }
        System.out.println("--- " + runs + " runs on " + threads + " threads: " + wrong + " wrong, "
                + crashedRuns + " with a crashed worker, " + (runs - wrong) + " correct");
        System.out.println("--- log readers opened: " + FileManifestRepository.readersOpened()
                + ", closed: " + FileManifestRepository.readersClosed());
    }
}