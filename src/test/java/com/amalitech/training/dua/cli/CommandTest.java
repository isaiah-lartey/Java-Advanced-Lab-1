package com.amalitech.training.dua.cli;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class CommandTest {

    @Test
    @DisplayName("Maps supported command names")
    void mapsSupportedNamesToCommands() {
        assertEquals(Command.RUN, Command.fromName("run"));
        assertEquals(Command.GENERATE, Command.fromName("generate"));
        assertEquals(Command.STRESS, Command.fromName("stress"));
    }

    @Test
    @DisplayName("Rejects unknown command names")
    void rejectsUnknownCommandNames() {
        IllegalArgumentException exception = assertThrows(
                IllegalArgumentException.class,
                () -> Command.fromName("stres"));

        assertTrue(exception.getMessage().contains("Unknown command: stres"));
    }

    @Test
    @DisplayName("Rejects non-positive or non-numeric stress arguments")
    void rejectsInvalidStressArguments() throws Exception {
        IllegalArgumentException invalidRunCount = assertThrows(
                IllegalArgumentException.class,
                () -> CommandLine.execute(new String[] {"stress", "zero", "16"}));
        assertTrue(invalidRunCount.getMessage().contains("Run count must be a positive integer"));

        IllegalArgumentException invalidThreadCount = assertThrows(
                IllegalArgumentException.class,
                () -> CommandLine.execute(new String[] {"stress", "10", "0"}));
        assertTrue(invalidThreadCount.getMessage().contains("Thread count must be at least 1"));
    }
}
