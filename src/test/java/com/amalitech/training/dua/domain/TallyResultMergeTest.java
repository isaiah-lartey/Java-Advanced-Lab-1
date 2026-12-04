package com.amalitech.training.dua.domain;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;

class TallyResultMergeTest {

    @Test
    @DisplayName("Merges vessel totals and counts duplicate flags only once")
    void mergesTotalsAndDeduplicatesFlagsWithoutLosingContainerCount() {
        OverweightFlag flag = new OverweightFlag(
                "CONT_1", "VESSEL_1", 30_000, new DomesticConsignment());
        TallyResult result = new TallyResult();

        result.merge(new ManifestTally(Map.of("VESSEL_1", 30_000L), 1, List.of(flag)));
        result.merge(new ManifestTally(Map.of("VESSEL_1", 30_000L), 1, List.of(flag)));

        assertEquals(60_000, result.grandTotal());
        assertEquals(2, result.overweightContainers());
        assertEquals(1, result.warningCount());
        assertEquals(
                List.of("Overweight: CONT_1 on VESSEL_1, 30000 kg (domestic limit 28000)"),
                result.firstWarnings(5));
    }
}
