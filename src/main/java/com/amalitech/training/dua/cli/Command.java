package com.amalitech.training.dua.cli;

public enum Command {
    RUN, GENERATE, STRESS;

    static Command fromName(String name) {
        return switch (name) {
            case "generate" -> GENERATE;
            case "stress" -> STRESS;
            case "run" -> RUN;
            default -> throw new IllegalArgumentException(
                    "Unknown command: " + name + "; use run, stress or generate");
        };
    }
}