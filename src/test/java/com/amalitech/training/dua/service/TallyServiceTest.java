package com.amalitech.training.dua.service;

import com.amalitech.training.dua.domain.TallyResult;
import com.amalitech.training.dua.exception.MalformedManifestException;
import com.amalitech.training.dua.exception.ManifestReadException;
import com.amalitech.training.dua.exception.NoManifestsFoundException;
import com.amalitech.training.dua.exception.TallyIncompleteException;
import com.amalitech.training.dua.repository.FileManifestRepository;
import com.amalitech.training.dua.repository.ManifestRepository;
import com.amalitech.training.dua.tools.CountingFileManifestRepository;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Set;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.TimeoutException;
import java.util.function.Consumer;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class TallyServiceTest {

    @TempDir
    Path tempDir;

    @Test
    @DisplayName("Rejects thread counts below one")
    void rejectsThreadCountsBelowOne() {
        ManifestRepository repository = new ManifestRepository() {
            @Override
            public List<Path> listManifests() {
                throw new AssertionError("Repository should not be accessed");
            }

            @Override
            public void readLines(Path manifest, Consumer<String> lineConsumer) {
                throw new AssertionError("Repository should not be accessed");
            }
        };

        IllegalArgumentException exception = assertThrows(
                IllegalArgumentException.class,
                () -> new TallyService(repository).tally(0));
        assertEquals("Thread count must be at least 1", exception.getMessage());
    }

    @Test
    @DisplayName("Reports when workers exceed the completion timeout")
    void reportsWhenWorkersDoNotFinishBeforeTheTimeout() {
        CountDownLatch workerBlocker = new CountDownLatch(1);
        ManifestRepository repository = new ManifestRepository() {
            @Override
            public List<Path> listManifests() {
                return List.of(Path.of("blocked.log"));
            }

            @Override
            public void readLines(Path manifest, Consumer<String> lineConsumer) {
                try {
                    workerBlocker.await();
                } catch (InterruptedException e) {
                    Thread.currentThread().interrupt();
                }
            }
        };

        TimeoutException exception = assertThrows(
                TimeoutException.class,
                () -> new TallyService(repository, 0, TimeUnit.MILLISECONDS).tally(1));
        assertTrue(exception.getMessage().contains("0 milliseconds"));
    }

    @Test
    @DisplayName("Rejects a directory with no manifests")
    void rejectsAnEmptyManifestDirectory() {
        NoManifestsFoundException exception = assertThrows(
                NoManifestsFoundException.class,
                () -> new TallyService(new FileManifestRepository(tempDir)).tally(1));
        assertEquals("No manifest files found", exception.getMessage());
    }

    @Test
    @DisplayName("Reports a missing manifest directory")
    void reportsAMissingManifestDirectory() {
        Path missingDirectory = tempDir.resolve("missing");

        assertThrows(IOException.class,
                () -> new TallyService(new FileManifestRepository(missingDirectory)).tally(1));
    }

    @Test
    @DisplayName("Propagates manifest read failures through the worker future")
    void reportsReadFailuresAsAnIncompleteTally() {
        Path manifest = Path.of("unreadable.log");
        ManifestRepository repository = new ManifestRepository() {
            @Override
            public List<Path> listManifests() {
                return List.of(manifest);
            }

            @Override
            public void readLines(Path path, Consumer<String> lineConsumer) throws IOException {
                throw new IOException("read failed");
            }
        };

        TallyIncompleteException exception = assertThrows(
                TallyIncompleteException.class,
                () -> new TallyService(repository).tally(1));

        ManifestReadException cause = assertInstanceOf(
                ManifestReadException.class, exception.failures().get(0));
        assertTrue(cause.getMessage().contains(manifest.toString()));
        assertEquals("read failed", cause.getCause().getMessage());
    }

    @Test
    @DisplayName("Collects failures from every manifest before rejecting the tally")
    void reportsAllWorkerFailures() throws IOException {
        Path firstManifest = tempDir.resolve("a-first.log");
        Path secondManifest = tempDir.resolve("b-second.log");
        Files.writeString(firstManifest, "VESSEL_1,CONT_1,UNKNOWN,100\n");
        Files.writeString(secondManifest, "VESSEL_2,CONT_2,UNKNOWN,100\n");

        TallyIncompleteException exception = assertThrows(
                TallyIncompleteException.class,
                () -> new TallyService(new FileManifestRepository(tempDir)).tally(2));

        assertEquals(2, exception.failures().size());
        assertTrue(exception.failures().stream()
                .anyMatch(failure -> failure.getMessage().contains(firstManifest.toString())));
        assertTrue(exception.failures().stream()
                .anyMatch(failure -> failure.getMessage().contains(secondManifest.toString())));
    }

    @Test
    @DisplayName("Propagates malformed rows with file and line context")
    void propagatesMalformedRowsWithFileAndLineThroughFutureGet() throws IOException {
        Path manifest = tempDir.resolve("bad.log");
        Files.writeString(manifest, "VESSEL_1,CONT_1,DOMESTIC,25000\nVESSEL_1,CONT_2,UNKNOWN,10\n");

        TallyIncompleteException exception = assertThrows(
                TallyIncompleteException.class,
                () -> new TallyService(new FileManifestRepository(tempDir)).tally(1));

        MalformedManifestException cause = assertInstanceOf(
                MalformedManifestException.class, exception.failures().get(0));
        assertTrue(cause.getMessage().contains(manifest + ":2"));
    }

    @Test
    @DisplayName("Flags only weights above each consignment limit")
    void flagsOnlyWeightsAboveEachConsignmentLimit() throws Exception {
        Path manifest = tempDir.resolve("limits.log");
        Files.writeString(manifest, """
                VESSEL_1,DOMESTIC_LIMIT,DOMESTIC,28000
                VESSEL_1,DOMESTIC_OVER,DOMESTIC,28001
                VESSEL_1,EXPORT_LIMIT,EXPORT,26000
                VESSEL_1,EXPORT_OVER,EXPORT,26001
                """);

        TallyResult result = new TallyService(new FileManifestRepository(tempDir)).tally(2);

        assertEquals(108_002, result.grandTotal());
        assertEquals(2, result.overweightContainers());
        assertEquals(2, result.warningCount());
        assertEquals(
                Set.of(
                        "Overweight: DOMESTIC_OVER on VESSEL_1, 28001 kg (domestic limit 28000)",
                        "Overweight: EXPORT_OVER on VESSEL_1, 26001 kg (export limit 26000)"),
                Set.copyOf(result.firstWarnings(5)));
    }

    @Test
    @DisplayName("Returns warning examples in sorted manifest order")
    void returnsWarningsInSortedManifestOrder() throws Exception {
        Files.writeString(
                tempDir.resolve("z-last.log"),
                "VESSEL_1,CONT_Z,DOMESTIC,28001\n");
        Files.writeString(
                tempDir.resolve("a-first.log"),
                "VESSEL_1,CONT_A,DOMESTIC,28001\n");

        TallyResult result = new TallyService(new FileManifestRepository(tempDir)).tally(2);

        assertEquals(
                List.of(
                        "Overweight: CONT_A on VESSEL_1, 28001 kg (domestic limit 28000)",
                        "Overweight: CONT_Z on VESSEL_1, 28001 kg (domestic limit 28000)"),
                result.firstWarnings(5));
    }

    @Test
    @DisplayName("Safely aggregates shared totals and flags across concurrent manifests")
    void aggregatesSharedTotalsCountersAndFlagsAcrossConcurrentManifests() throws Exception {
        int manifestCount = 64;
        int recordsPerManifest = 50;
        int totalRecords = manifestCount * recordsPerManifest;

        for (int fileIndex = 0; fileIndex < manifestCount; fileIndex++) {
            StringBuilder contents = new StringBuilder();
            for (int recordIndex = 0; recordIndex < recordsPerManifest; recordIndex++) {
                boolean domestic = (fileIndex + recordIndex) % 2 == 0;
                long weight = domestic ? 28_001 : 26_001;
                String type = domestic ? "DOMESTIC" : "EXPORT";
                contents.append("VESSEL_SHARED,CONT_")
                        .append(fileIndex).append('_').append(recordIndex).append(',')
                        .append(type).append(',').append(weight).append('\n');
            }
            Files.writeString(tempDir.resolve("manifest_" + fileIndex + ".log"), contents);
        }

        CountingFileManifestRepository repository = new CountingFileManifestRepository(tempDir);
        TallyResult result = new TallyService(repository).tally(12);

        long expectedGrandTotal = 0;
        for (int index = 0; index < totalRecords; index++) {
            expectedGrandTotal += index % 2 == 0 ? 28_001 : 26_001;
        }
        assertEquals(1, result.vesselCount());
        assertEquals(expectedGrandTotal, result.grandTotal());
        assertEquals(totalRecords, result.overweightContainers());
        assertEquals(totalRecords, result.warningCount());
        assertTrue(result.firstWarnings(totalRecords)
                .contains(
                        "Overweight: CONT_0_0 on VESSEL_SHARED, 28001 kg (domestic limit 28000)"));
        assertEquals(manifestCount, repository.readersOpened());
        assertEquals(manifestCount, repository.readersClosed());
    }
}
