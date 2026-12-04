package com.amalitech.training.dua.tools;

import com.amalitech.training.dua.config.TallyConfig;
import com.amalitech.training.dua.domain.ConsignmentType;
import com.amalitech.training.dua.domain.DomesticConsignment;
import com.amalitech.training.dua.domain.ExportConsignment;

import java.io.IOException;
import java.nio.file.DirectoryStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Random;
import java.util.Set;

public final class DataGenerator {

    private DataGenerator() {
    }

    public static void generate() throws IOException {
        generate(TallyConfig.DATA_DIR);
    }

    public static void generate(Path data) throws IOException {
        Files.createDirectories(data);
        try (DirectoryStream<Path> ds = Files.newDirectoryStream(data, "*.log")) {
            for (Path path : ds) {
                Files.delete(path);
            }
        }

        Random random = new Random(42);
        long expectedGrand = 0;
        long expectedOverweight = 0;
        Map<String, Long> expectedVesselTotals = new HashMap<>();
        Set<String> expectedWarnings = new HashSet<>();

        for (int i = 0; i < TallyConfig.FILES; i++) {
            StringBuilder contents = new StringBuilder();
            String vessel = String.format("VESSEL_%03d", i + 1);

            for (int j = 0; j < TallyConfig.RECORDS_PER_FILE; j++) {
                String container = String.format("DUA%03d-%02d", i + 1, j + 1);
                ConsignmentType type = random.nextBoolean()
                        ? new ExportConsignment()
                        : new DomesticConsignment();
                long weightKg = TallyConfig.MIN_GENERATED_WEIGHT_KG
                        + random.nextInt(TallyConfig.GENERATED_WEIGHT_RANGE_KG);

                contents.append(vessel).append(',').append(container).append(',')
                        .append(type.code()).append(',').append(weightKg).append('\n');
                expectedGrand += weightKg;
                expectedVesselTotals.merge(vessel, weightKg, Long::sum);

                if (weightKg > type.limitKg()) {
                    expectedOverweight++;
                    expectedWarnings.add("Overweight: " + container + " on " + vessel + ", " + weightKg
                            + " kg (" + type.limitLabel() + " limit " + type.limitKg() + ")");
                }
            }

            Files.writeString(data.resolve(vessel + "_manifest.log"), contents.toString());
        }

        new ExpectedAnswer(
                expectedGrand, expectedOverweight, expectedWarnings.size(), expectedVesselTotals, expectedWarnings)
                .write(data.resolve(TallyConfig.EXPECTED_FILE));
        System.out.println("Generated " + TallyConfig.FILES + " files. Expected: grand total " + expectedGrand
                + ", overweight containers " + expectedOverweight + ", " + expectedWarnings.size()
                + " overweight flags.");
    }
}