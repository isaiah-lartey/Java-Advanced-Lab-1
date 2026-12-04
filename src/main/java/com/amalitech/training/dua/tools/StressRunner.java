package com.amalitech.training.dua.tools;

import com.amalitech.training.dua.config.TallyConfig;
import com.amalitech.training.dua.domain.TallyResult;
import com.amalitech.training.dua.exception.NoManifestsFoundException;
import com.amalitech.training.dua.exception.TallyIncompleteException;
import com.amalitech.training.dua.repository.FileManifestRepository;
import com.amalitech.training.dua.service.TallyService;

import java.io.IOException;
import java.io.PrintStream;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.TreeSet;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.TimeoutException;

// Development tool: repeatedly compares concurrent tallies with the generated answer key.
public final class StressRunner {

    private static final int MAX_FAILURES_TO_PRINT = 10;

    private StressRunner() {
    }

    public static void run(int runs, int threads) throws IOException, InterruptedException {
        run(TallyConfig.DATA_DIR, runs, threads, System.out);
    }

    static void run(Path dataDir, int runs, int threads, PrintStream output)
            throws IOException, InterruptedException {
        if (runs < 1) {
            throw new IllegalArgumentException("Run count must be at least 1");
        }
        if (threads < 1) {
            throw new IllegalArgumentException("Thread count must be at least 1");
        }

        ExpectedAnswer expected = ExpectedAnswer.read(dataDir.resolve(TallyConfig.EXPECTED_FILE));
        FileManifestRepository.resetReaderCounts();
        TallyService service = new TallyService(new FileManifestRepository(dataDir));
        int wrongRuns = 0;
        int failedRuns = 0;
        int failureMessagesShown = 0;
        long startTime = System.nanoTime();

        for (int runIndex = 0; runIndex < runs; runIndex++) {
            try {
                TallyResult result = service.tally(threads);
                String mismatch = describeMismatch(expected, result);
                if (!mismatch.isEmpty()) {
                    wrongRuns++;
                    if (failureMessagesShown++ < MAX_FAILURES_TO_PRINT) {
                        output.println("run " + (runIndex + 1) + ": " + mismatch);
                    }
                }
            } catch (ExecutionException e) {
                wrongRuns++;
                failedRuns++;
                if (failureMessagesShown++ < MAX_FAILURES_TO_PRINT) {
                    output.println("run " + (runIndex + 1) + ": worker task failed: " + describeCause(e));
                }
            } catch (TimeoutException e) {
                wrongRuns++;
                failedRuns++;
                if (failureMessagesShown++ < MAX_FAILURES_TO_PRINT) {
                    output.println("run " + (runIndex + 1) + ": " + e.getMessage());
                }
            } catch (IOException | NoManifestsFoundException e) {
                wrongRuns++;
                failedRuns++;
                if (failureMessagesShown++ < MAX_FAILURES_TO_PRINT) {
                    output.println("run " + (runIndex + 1) + ": " + describeCause(e));
                }
            }
        }

        long elapsedMillis = TimeUnit.NANOSECONDS.toMillis(System.nanoTime() - startTime);
        int readersOpened = FileManifestRepository.readersOpened();
        int readersClosed = FileManifestRepository.readersClosed();
        boolean readersBalanced = readersOpened == readersClosed;
        boolean passed = wrongRuns == 0 && readersBalanced;

        output.println("--- " + runs + " runs on " + threads + " threads: " + wrongRuns + " wrong, "
                + failedRuns + " worker failures/timeouts, " + (runs - wrongRuns) + " correct");
        output.println("--- verification: " + (passed ? "PASS" : "FAIL"));
        output.println("--- elapsed: " + elapsedMillis + " ms");
        output.println("--- log readers opened: " + readersOpened + ", closed: " + readersClosed);

        if (!passed) {
            String readerStatus = readersBalanced
                    ? ""
                    : "; reader count mismatch (opened " + readersOpened + ", closed " + readersClosed + ")";
            throw new TallyIncompleteException(
                    "Stress verification failed: " + wrongRuns + " of " + runs + " runs were wrong" + readerStatus);
        }
    }

    private static String describeMismatch(ExpectedAnswer expected, TallyResult actual) {
        List<String> differences = new ArrayList<>();
        if (actual.grandTotal() != expected.grandTotal()) {
            differences.add("grand total " + actual.grandTotal() + " (expected " + expected.grandTotal() + ")");
        }
        if (actual.overweightContainers() != expected.overweightContainers()) {
            differences.add("overweight containers " + actual.overweightContainers()
                    + " (expected " + expected.overweightContainers() + ")");
        }
        if (actual.warningCount() != expected.overweightFlags()) {
            differences.add("overweight flags " + actual.warningCount()
                    + " (expected " + expected.overweightFlags() + ")");
        }

        Map<String, Long> actualVesselTotals = actual.vesselTotals();
        if (!actualVesselTotals.equals(expected.vesselTotals())) {
            differences.add("vessel totals differ: " + describeVesselDifferences(
                    expected.vesselTotals(), actualVesselTotals));
        }

        Set<String> actualWarnings = actual.warningMessages();
        if (!actualWarnings.equals(expected.warningMessages())) {
            differences.add("flag messages differ: " + describeWarningDifferences(
                    expected.warningMessages(), actualWarnings));
        }
        return String.join("; ", differences);
    }

    private static String describeVesselDifferences(
            Map<String, Long> expectedTotals,
            Map<String, Long> actualTotals) {
        Set<String> vesselNames = new TreeSet<>(expectedTotals.keySet());
        vesselNames.addAll(actualTotals.keySet());
        List<String> examples = vesselNames.stream()
                .filter(name -> !Objects.equals(expectedTotals.get(name), actualTotals.get(name)))
                .limit(5)
                .map(name -> name + " expected " + expectedTotals.get(name) + " but was " + actualTotals.get(name))
                .toList();
        return examples.toString();
    }

    private static String describeWarningDifferences(Set<String> expectedWarnings, Set<String> actualWarnings) {
        Set<String> missing = new TreeSet<>(expectedWarnings);
        missing.removeAll(actualWarnings);
        Set<String> unexpected = new TreeSet<>(actualWarnings);
        unexpected.removeAll(expectedWarnings);
        return "missing " + preview(missing) + ", unexpected " + preview(unexpected);
    }

    private static List<String> preview(Set<String> values) {
        return values.stream().limit(3).toList();
    }

    private static String describeCause(ExecutionException exception) {
        Throwable cause = exception.getCause();
        return describeCause(cause == null ? exception : cause);
    }

    private static String describeCause(Throwable cause) {
        return cause.getClass().getSimpleName() + ": " + cause.getMessage();
    }
}
