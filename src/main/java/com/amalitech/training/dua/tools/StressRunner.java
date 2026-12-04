package com.amalitech.training.dua.tools;

import com.amalitech.training.dua.config.TallyConfig;
import com.amalitech.training.dua.domain.TallyResult;
import com.amalitech.training.dua.repository.FileManifestRepository;
import com.amalitech.training.dua.service.TallyService;

import java.util.concurrent.ExecutionException;
import java.util.concurrent.TimeoutException;

// Development tool: runs the tally many times and compares each result with the known answer.
public final class StressRunner {

    private StressRunner() {
    }

    public static void run(int runs, int threads) throws Exception {
        ExpectedAnswer expected = ExpectedAnswer.read(TallyConfig.DATA_DIR.resolve(TallyConfig.EXPECTED_FILE));
        long expGrand = expected.grandTotal(), expScalar = expected.overweightContainers();
        int expWarnings = expected.overweightFlags();
        FileManifestRepository.resetReaderCounts();
        TallyService service = new TallyService(new FileManifestRepository(TallyConfig.DATA_DIR));
        int wrong = 0, failedRuns = 0, shown = 0;

        for (int i = 0; i < runs; i++) {
            TallyResult result;
            try {
                result = service.tally(threads);
            } catch (ExecutionException e) {
                wrong++;
                failedRuns++;
                if (shown++ < 10) {
                    System.out.println("run " + i + ": worker task failed: " + e.getCause());
                }
                continue;
            } catch (TimeoutException e) {
                wrong++;
                failedRuns++;
                if (shown++ < 10) {
                    System.out.println("run " + i + ": " + e.getMessage());
                }
                continue;
            }

            long grand = result.grandTotal();
            boolean bad = grand != expGrand
                    || result.overweightContainers() != expScalar
                    || result.warningCount() != expWarnings;
            if (bad) {
                wrong++;
                if (shown++ < 10) {
                    System.out.println("run " + i + ": grand " + grand + " (expected " + expGrand
                            + "), overweight containers " + result.overweightContainers() + " (expected "
                            + expScalar + "), overweight flags " + result.warningCount() + " (expected "
                            + expWarnings + ")");
                }
            }
        }

        System.out.println("--- " + runs + " runs on " + threads + " threads: " + wrong + " wrong, "
                + failedRuns + " worker failures/timeouts, " + (runs - wrong) + " correct");
        System.out.println("--- log readers opened: " + FileManifestRepository.readersOpened()
                + ", closed: " + FileManifestRepository.readersClosed());
    }
}