package com.amalitech.training.dua.cli;

import com.amalitech.training.dua.config.TallyConfig;
import com.amalitech.training.dua.tools.ExpectedAnswer;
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
    @DisplayName("Generates files only in the specified directory")
    void generatesDataAndExpectedAnswerOnlyInTheSpecifiedDirectory() throws Exception {
        Path targetDirectory = Files.createDirectory(tempDir.resolve("generated"));
        Path oldManifest = Files.createFile(targetDirectory.resolve("old.log"));
        Path keepFile = Files.writeString(targetDirectory.resolve("keep.txt"), "keep");

        CommandLine.execute(new String[] {"generate", targetDirectory.toString()});

        assertFalse(Files.exists(oldManifest));
        assertTrue(Files.exists(keepFile));
        try (Stream<Path> files = Files.list(targetDirectory)) {
            assertEquals(TallyConfig.FILES,
                    files.filter(path -> path.getFileName().toString().endsWith(".log")).count());
        }

        ExpectedAnswer expected = ExpectedAnswer.read(targetDirectory.resolve(TallyConfig.EXPECTED_FILE));
        assertEquals(TallyConfig.FILES, expected.vesselTotals().size());
        assertEquals(191_802_923L, expected.grandTotal());
    }
}
