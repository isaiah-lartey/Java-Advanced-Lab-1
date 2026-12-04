package com.amalitech.training.dua.cli;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class CommandTest {

    @Test
    void mapsSupportedNamesToCommands() {
        assertEquals(Command.RUN, Command.fromName("run"));
        assertEquals(Command.GENERATE, Command.fromName("generate"));
        assertEquals(Command.STRESS, Command.fromName("stress"));
    }

    @Test
    void rejectsUnknownCommandNames() {
        IllegalArgumentException exception = assertThrows(
                IllegalArgumentException.class,
                () -> Command.fromName("stres"));

        assertTrue(exception.getMessage().contains("Unknown command: stres"));
    }
}
