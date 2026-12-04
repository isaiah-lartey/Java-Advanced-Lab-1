package com.amalitech.training.dua.tools;

import com.amalitech.training.dua.exception.TallyIncompleteException;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.PrintStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Map;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class StressRunnerTest {

    @TempDir
    Path tempDir;

    @Test
    @DisplayName("Passes when summary, vessel totals, and exact flags match")
    void passesWhenSummaryVesselTotalsAndExactFlagsMatch()
            throws IOException, InterruptedException, TallyIncompleteException {
        writeManifest("VESSEL_1,DOMESTIC_OVER,DOMESTIC,28001\n"
                + "VESSEL_1,EXPORT_LIMIT,EXPORT,26000\n");
        writeExpected(new ExpectedAnswer(
                54_001,
                1,
                1,
                Map.of("VESSEL_1", 54_001L),
                Set.of("Overweight: DOMESTIC_OVER on VESSEL_1, 28001 kg (domestic limit 28000)")));
        ByteArrayOutputStream output = new ByteArrayOutputStream();

        StressRunner.run(tempDir, 3, 2, output(output));

        String report = output.toString(StandardCharsets.UTF_8);
        assertTrue(report.contains(
                "3 runs on 2 threads: 0 wrong, 0 worker failures/timeouts, 3 correct"));
        assertTrue(report.contains("--- verification: PASS"));
        assertTrue(report.contains("--- elapsed: "));
        assertTrue(report.contains("log readers opened: 3, closed: 3"));
    }

    @Test
    @DisplayName("Detects incorrect vessel totals when the grand total matches")
    void detectsIncorrectPerVesselTotalsEvenWhenGrandTotalMatches() throws IOException {
        writeManifest("VESSEL_A,CONT_A,DOMESTIC,100\nVESSEL_B,CONT_B,EXPORT,200\n");
        writeExpected(new ExpectedAnswer(
                300,
                0,
                0,
                Map.of("VESSEL_A", 200L, "VESSEL_B", 100L),
                Set.of()));
        ByteArrayOutputStream output = new ByteArrayOutputStream();

        TallyIncompleteException exception = assertThrows(
                TallyIncompleteException.class,
                () -> StressRunner.run(tempDir, 1, 2, output(output)));

        assertTrue(exception.getMessage().contains("1 of 1 runs were wrong"));
        assertTrue(output.toString(StandardCharsets.UTF_8).contains("vessel totals differ"));
        assertTrue(output.toString(StandardCharsets.UTF_8).contains("--- verification: FAIL"));
    }

    @Test
    @DisplayName("Detects incorrect flag text when the flag count matches")
    void detectsDifferentFlagTextEvenWhenFlagCountMatches() throws IOException {
        writeManifest("VESSEL_1,CONT_1,DOMESTIC,28001\n");
        writeExpected(new ExpectedAnswer(
                28_001,
                1,
                1,
                Map.of("VESSEL_1", 28_001L),
                Set.of("incorrect warning text")));
        ByteArrayOutputStream output = new ByteArrayOutputStream();

        assertThrows(TallyIncompleteException.class,
                () -> StressRunner.run(tempDir, 1, 1, output(output)));

        String report = output.toString(StandardCharsets.UTF_8);
        assertTrue(report.contains("flag messages differ"));
        assertTrue(report.contains("missing [incorrect warning text]"));
        assertTrue(report.contains("unexpected [Overweight: CONT_1"));
    }

    @Test
    @DisplayName("Reports worker failure causes and fails verification")
    void reportsWorkerFailureCauseAndFailsVerification() throws IOException {
        writeManifest("VESSEL_1,CONT_1,UNKNOWN,100\n");
        writeExpected(new ExpectedAnswer(0, 0, 0, Map.of("VESSEL_1", 0L), Set.of()));
        ByteArrayOutputStream output = new ByteArrayOutputStream();

        assertThrows(TallyIncompleteException.class,
                () -> StressRunner.run(tempDir, 1, 1, output(output)));

        String report = output.toString(StandardCharsets.UTF_8);
        assertTrue(report.contains("worker task failed: MalformedManifestException"));
        assertTrue(report.contains("Unknown consignment type: UNKNOWN"));
        assertTrue(report.contains("--- verification: FAIL"));
    }

    @Test
    @DisplayName("Rejects invalid run and thread counts")
    void rejectsInvalidRunAndThreadCounts() throws IOException {
        writeExpected(new ExpectedAnswer(0, 0, 0, Map.of("VESSEL_1", 0L), Set.of()));

        assertThrows(IllegalArgumentException.class, () -> StressRunner.run(tempDir, 0, 1, output(
                new ByteArrayOutputStream())));
        assertThrows(IllegalArgumentException.class, () -> StressRunner.run(tempDir, 1, 0, output(
                new ByteArrayOutputStream())));
    }

    private void writeManifest(String contents) throws IOException {
        Files.writeString(tempDir.resolve("manifest.log"), contents);
    }

    private void writeExpected(ExpectedAnswer expected) throws IOException {
        expected.write(tempDir.resolve("EXPECTED.txt"));
    }

    private static PrintStream output(ByteArrayOutputStream output) {
        return new PrintStream(output, true, StandardCharsets.UTF_8);
    }
}
