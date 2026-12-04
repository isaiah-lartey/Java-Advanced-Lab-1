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
    @DisplayName("Rejects a nonnumeric positive integer")
    void rejectsNonnumericPositiveInteger() {
        IllegalArgumentException exception = assertThrows(
                IllegalArgumentException.class,
                () -> CommandLine.parsePositiveInteger("zero", "Run count"));
        assertTrue(exception.getMessage().contains("Run count must be a positive integer"));
    }

    @Test
    @DisplayName("Rejects zero and negative positive-integer values")
    void rejectsNonpositiveIntegerValues() {
        IllegalArgumentException zero = assertThrows(
                IllegalArgumentException.class,
                () -> CommandLine.parsePositiveInteger("0", "Thread count"));
        IllegalArgumentException negative = assertThrows(
                IllegalArgumentException.class,
                () -> CommandLine.parsePositiveInteger("-3", "Thread count"));

        assertTrue(zero.getMessage().contains("Thread count must be at least 1"));
        assertTrue(negative.getMessage().contains("Thread count must be at least 1"));
    }

    @Test
    @DisplayName("Parses a positive integer")
    void parsesPositiveInteger() {
        assertEquals(16, CommandLine.parsePositiveInteger("16", "Thread count"));
    }
}
