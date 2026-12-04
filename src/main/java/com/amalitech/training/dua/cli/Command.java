package com.amalitech.training.dua.cli;

public enum Command {
    RUN, GENERATE, STRESS;

    // Same behaviour as the starter: anything that is not recognised means RUN.
    static Command fromName(String name) {
        return switch (name) {
            case "generate" -> GENERATE;
            case "stress" -> STRESS;
            default -> RUN;
        };
    }
}