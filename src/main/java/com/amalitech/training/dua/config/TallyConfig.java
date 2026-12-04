package com.amalitech.training.dua.config;

import java.nio.file.Path;
import java.nio.file.Paths;

public final class TallyConfig {

    public static final Path DATA_DIR = Paths.get("data");
    public static final String EXPECTED_FILE = "EXPECTED.txt";

    public static final int FILES = 150;
    public static final int RECORDS_PER_FILE = 60;
    public static final int MIN_GENERATED_WEIGHT_KG = 16_000;
    public static final int GENERATED_WEIGHT_RANGE_KG = 10_600;

    public static final int DEFAULT_THREADS = 8;
    public static final int DEFAULT_STRESS_RUNS = 200;
    public static final int DEFAULT_STRESS_THREADS = 16;
    public static final long TIMEOUT_MINUTES = 1;

    private TallyConfig() {
    }
}