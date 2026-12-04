package com.amalitech.training.dua.config;

import java.nio.file.Path;
import java.nio.file.Paths;

public final class TallyConfig {

    public static final Path DATA_DIR = Paths.get("data");

    public static final int DEFAULT_THREADS = 8;
    public static final int DEFAULT_STRESS_RUNS = 200;
    public static final int DEFAULT_STRESS_THREADS = 16;
    public static final long TIMEOUT_MINUTES = Long.getLong("dua.timeout.minutes", 1L);

    private TallyConfig() {
    }
}