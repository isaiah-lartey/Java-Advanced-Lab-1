package com.amalitech.training.dua.domain;

import java.util.List;
import java.util.Map;

public record ManifestTally(
        Map<String, Long> weightByVessel,
        long overweightContainers,
        List<OverweightFlag> flags) {

    public ManifestTally {
        weightByVessel = Map.copyOf(weightByVessel);
        flags = List.copyOf(flags);
    }
}
