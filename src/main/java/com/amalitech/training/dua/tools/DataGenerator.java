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

    private static final int SEED = 42;
    private static final int MIN_WEIGHT_KG = 16_000;
    private static final int WEIGHT_RANGE_KG = 10_600;

    private DataGenerator() {
    }

    public static void generate() throws IOException {
        generate(TallyConfig.DATA_DIR);
    }

    public static void generate(Path data) throws IOException {
        Files.createDirectories(data);
        try (DirectoryStream<Path> ds = Files.newDirectoryStream(data, "VESSEL_*_manifest.log")) {
            for (Path path : ds) {
                Files.delete(path);
            }
        }

        Random random = new Random(SEED);
        long expectedTotalKg = 0;
        long expectedOverweightContainers = 0;
        Map<String, Long> expectedVesselTotals = new HashMap<>();
        // Keep answer formatting independent so the stress oracle catches text regressions.
        Set<String> expectedFlagMessages = new HashSet<>();

        for (int vesselIndex = 0; vesselIndex < GeneratorConfig.FILES; vesselIndex++) {
            StringBuilder contents = new StringBuilder();
            String vessel = String.format("VESSEL_%03d", vesselIndex + 1);

            for (int recordIndex = 0;
                    recordIndex < GeneratorConfig.RECORDS_PER_FILE;
                    recordIndex++) {
                String container = String.format(
                        "DUA%03d-%02d", vesselIndex + 1, recordIndex + 1);
                ConsignmentType type = random.nextBoolean()
                        ? new ExportConsignment()
                        : new DomesticConsignment();
                long weightKg = MIN_WEIGHT_KG + random.nextInt(WEIGHT_RANGE_KG);

                contents.append(vessel).append(',').append(container).append(',')
                        .append(type.code()).append(',').append(weightKg).append('\n');
                expectedTotalKg += weightKg;
                expectedVesselTotals.merge(vessel, weightKg, Long::sum);

                if (weightKg > type.limitKg()) {
                    expectedOverweightContainers++;
                    expectedFlagMessages.add(
                            "Overweight: " + container + " on " + vessel + ", " + weightKg
                                    + " kg (" + type.limitLabel()
                                    + " limit " + type.limitKg() + ")");
                }
            }

            Files.writeString(data.resolve(vessel + "_manifest.log"), contents.toString());
        }

        new ExpectedAnswer(
                expectedTotalKg,
                expectedOverweightContainers,
                expectedFlagMessages.size(),
                expectedVesselTotals,
                expectedFlagMessages)
                .write(data.resolve(GeneratorConfig.EXPECTED_FILE));
        System.out.println("Generated " + GeneratorConfig.FILES + " files. Expected: grand total "
                + expectedTotalKg + ", overweight containers " + expectedOverweightContainers + ", "
                + expectedFlagMessages.size() + " overweight flags.");
    }
}