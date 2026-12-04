package com.amalitech.training.dua.tools;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Map;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class ExpectedAnswerTest {

    @TempDir
    Path tempDir;

    @Test
    @DisplayName("Round-trips vessel totals and exact flag messages")
    void roundTripsVesselTotalsAndFlagMessages() throws IOException {
        ExpectedAnswer expected = new ExpectedAnswer(
                35_001,
                1,
                1,
                Map.of("VESSEL,1", 35_001L),
                Set.of("Overweight: CONT,1 on VESSEL,1, 35001 kg (domestic limit 28000)"));
        Path file = tempDir.resolve("EXPECTED.txt");

        expected.write(file);

        assertEquals(expected, ExpectedAnswer.read(file));
    }

    @Test
    @DisplayName("Rejects a legacy summary without detailed expected values")
    void rejectsLegacySummaryWithoutDetailedExpectedValues() throws IOException {
        Path file = tempDir.resolve("EXPECTED.txt");
        Files.writeString(file, "35,0,0\n");

        IOException exception = assertThrows(IOException.class, () -> ExpectedAnswer.read(file));

        assertTrue(exception.getMessage().contains("no vessel totals"));
    }
}
