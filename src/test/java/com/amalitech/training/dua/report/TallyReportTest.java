package com.amalitech.training.dua.report;

import com.amalitech.training.dua.domain.TallyResult;
import com.amalitech.training.dua.domain.DomesticConsignment;
import com.amalitech.training.dua.domain.ManifestTally;
import com.amalitech.training.dua.domain.OverweightFlag;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.io.ByteArrayOutputStream;
import java.io.PrintStream;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;

class TallyReportTest {

    @Test
    @DisplayName("Preserves the tally summary and warning format")
    void preservesTheReportSummaryAndWarningFormat() {
        TallyResult result = new TallyResult();
        result.merge(new ManifestTally(
                Map.of("VESSEL_1", 35_000L),
                1,
                List.of(new OverweightFlag(
                        "CONT_1", "VESSEL_1", 35_000, new DomesticConsignment()))));

        PrintStream originalOut = System.out;
        ByteArrayOutputStream output = new ByteArrayOutputStream();
        try (PrintStream capturedOut = new PrintStream(output, true, StandardCharsets.UTF_8)) {
            System.setOut(capturedOut);
            TallyReport.print(result);
        } finally {
            System.setOut(originalOut);
        }

        String newline = System.lineSeparator();
        assertEquals("1 vessels loaded, 35000 kg in total." + newline
                        + "1 containers over their legal limit, for example:" + newline
                        + "  Overweight: CONT_1 on VESSEL_1, 35000 kg (domestic limit 28000)"
                        + newline,
                output.toString(StandardCharsets.UTF_8));
    }
}
