package com.amalitech.training.dua.cli;

import com.amalitech.training.dua.tools.ExpectedAnswer;
import com.amalitech.training.dua.tools.GeneratorConfig;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.stream.Stream;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class GenerateCommandTest {

    @TempDir
    Path tempDir;

    @Test
    @DisplayName("Replaces only generated manifests in the specified directory")
    void generatesDataAndExpectedAnswerOnlyInTheSpecifiedDirectory() throws Exception {
        Path targetDirectory = Files.createDirectory(tempDir.resolve("generated"));
        Path oldGeneratedManifest = Files.createFile(
                targetDirectory.resolve("VESSEL_999_manifest.log"));
        Path unrelatedLog = Files.createFile(targetDirectory.resolve("other.log"));
        Path keepFile = Files.writeString(targetDirectory.resolve("keep.txt"), "keep");

        CommandLine.execute(new String[] {"generate", targetDirectory.toString()});

        assertFalse(Files.exists(oldGeneratedManifest));
        assertTrue(Files.exists(unrelatedLog));
        assertTrue(Files.exists(keepFile));
        try (Stream<Path> files = Files.list(targetDirectory)) {
            assertEquals(GeneratorConfig.FILES,
                    files.filter(path -> path.getFileName().toString().startsWith("VESSEL_")
                            && path.getFileName().toString().endsWith("_manifest.log"))
                            .count());
        }

        ExpectedAnswer expected = ExpectedAnswer.read(
                targetDirectory.resolve(GeneratorConfig.EXPECTED_FILE));
        assertEquals(GeneratorConfig.FILES, expected.vesselTotals().size());
        assertEquals(191_802_923L, expected.grandTotal());
    }
}
