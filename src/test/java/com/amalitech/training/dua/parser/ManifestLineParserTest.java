package com.amalitech.training.dua.parser;

import com.amalitech.training.dua.domain.DomesticConsignment;
import com.amalitech.training.dua.domain.ExportConsignment;
import com.amalitech.training.dua.domain.ManifestRecord;
import com.amalitech.training.dua.exception.MalformedManifestException;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.nio.file.Path;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class ManifestLineParserTest {

    private static final Path FILE = Path.of("manifest.log");

    @Test
    @DisplayName("Parses a domestic manifest record")
    void parsesDomesticRecord() {
        ManifestRecord record = ManifestLineParser.parse(
                "VESSEL_1,CONT_1,DOMESTIC,25000", FILE, 7);

        assertEquals(
                new ManifestRecord("VESSEL_1", "CONT_1", new DomesticConsignment(), 25_000),
                record);
    }

    @Test
    @DisplayName("Parses an export manifest record")
    void parsesExportRecord() {
        ManifestRecord record = ManifestLineParser.parse(
                "VESSEL_2,CONT_2,EXPORT,24000", FILE, 3);

        assertEquals(
                new ManifestRecord("VESSEL_2", "CONT_2", new ExportConsignment(), 24_000),
                record);
    }

    @Test
    @DisplayName("Rejects incorrect field counts with file and line context")
    void rejectsIncorrectFieldCountsWithFileAndLine() {
        assertMalformed("", 1, "Expected 4 fields, found 1");
        assertMalformed("VESSEL_1,CONT_1,DOMESTIC", 4, "Expected 4 fields, found 3");
        assertMalformed("VESSEL_1,CONT_1,DOMESTIC,25000,extra", 4, "Expected 4 fields, found 5");
    }

    @Test
    @DisplayName("Rejects blank fields with file and line context")
    void rejectsBlankFieldsWithFileAndLine() {
        assertMalformed("VESSEL_1,,DOMESTIC,25000", 5, "Field 'container ID' must not be blank");
    }

    @Test
    @DisplayName("Rejects unregistered TRANSHIPMENT with file and line context")
    void rejectsUnregisteredTranshipmentWithFileLineAndCause() {
        MalformedManifestException exception = assertMalformed(
                "VESSEL_1,CONT_1,TRANSHIPMENT,25000", 9, "Unknown consignment type: TRANSHIPMENT");

        assertInstanceOf(IllegalArgumentException.class, exception.getCause());
    }

    @Test
    @DisplayName("Rejects nonnumeric weights and preserves the cause")
    void rejectsNonNumericWeightAndKeepsCause() {
        MalformedManifestException exception = assertMalformed(
                "VESSEL_1,CONT_1,DOMESTIC,heavy", 2, "Invalid weight: heavy");

        assertInstanceOf(NumberFormatException.class, exception.getCause());
    }

    @Test
    @DisplayName("Rejects zero and negative weights")
    void rejectsZeroAndNegativeWeights() {
        List.of("0", "-1").forEach(weight ->
                assertMalformed("VESSEL_1,CONT_1,DOMESTIC," + weight, 11,
                        "Weight must be greater than zero: " + weight));
    }

    private static MalformedManifestException assertMalformed(
            String line, int lineNumber, String message) {
        MalformedManifestException exception = assertThrows(
                MalformedManifestException.class,
                () -> ManifestLineParser.parse(line, FILE, lineNumber));

        assertTrue(exception.getMessage().contains(FILE + ":" + lineNumber));
        assertTrue(exception.getMessage().contains(message));
        return exception;
    }
}
