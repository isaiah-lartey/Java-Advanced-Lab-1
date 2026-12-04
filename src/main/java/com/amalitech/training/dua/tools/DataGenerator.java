package com.amalitech.training.dua.tools;

import com.amalitech.training.dua.config.TallyConfig;

import java.io.IOException;
import java.nio.file.DirectoryStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.HashSet;
import java.util.Random;
import java.util.Set;

// Development tool: rewrites data/ and the expected answer. Never on the production path.
public final class DataGenerator {

    private DataGenerator() {
    }

    public static void generate() throws IOException {
        Path data = TallyConfig.DATA_DIR;
        Files.createDirectories(data);
        try (DirectoryStream<Path> ds = Files.newDirectoryStream(data, "*.log")) {
            for (Path p : ds) Files.delete(p);
        }
        Random rnd = new Random(42);
        long expectedGrand = 0, expectedScalar = 0;
        Set<String> expectedWarnings = new HashSet<>();
        for (int i = 0; i < TallyConfig.FILES; i++) {
            StringBuilder sb = new StringBuilder();
            String vessel = String.format("VESSEL_%03d", i + 1);
            for (int j = 0; j < TallyConfig.RECORDS_PER_FILE; j++) {
                String container = String.format("DUA%03d-%02d", i + 1, j + 1);
                boolean export = rnd.nextBoolean();
                long kg = 16000 + rnd.nextInt(10600);
                long limit = export ? 26000 : 28000;
                sb.append(vessel).append(',').append(container).append(export ? ",EXPORT," : ",DOMESTIC,").append(kg).append('\n');
                expectedGrand += kg;
                if (kg > limit) {
                    expectedScalar++;
                    expectedWarnings.add("Overweight: " + container + " on " + vessel + ", " + kg + " kg ("
                            + (export ? "export limit 26000" : "domestic limit 28000") + ")");
                }
            }
            Files.writeString(data.resolve(vessel + "_manifest.log"), sb.toString());
        }
        new ExpectedAnswer(expectedGrand, expectedScalar, expectedWarnings.size())
                .write(data.resolve(TallyConfig.EXPECTED_FILE));
        System.out.println("Generated " + TallyConfig.FILES + " files. Expected: grand total " + expectedGrand
                + ", overweight containers " + expectedScalar + ", " + expectedWarnings.size() + " overweight flags.");
    }
}