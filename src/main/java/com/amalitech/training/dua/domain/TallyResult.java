package com.amalitech.training.dua.domain;

import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

public final class TallyResult {

    private final Map<String, Long> totals = new HashMap<>();
    private long overweightContainers;
    private final Set<String> flagMessages = new LinkedHashSet<>();

    // Long.MAX_VALUE is about 9.2e18 kg, far beyond a port's real cargo volume.
    public void merge(ManifestTally tally) {
        tally.weightByVessel().forEach((vessel, kg) -> totals.merge(vessel, kg, Long::sum));
        overweightContainers += tally.overweightContainers();
        tally.flags().forEach(flag -> flagMessages.add(flag.message()));
    }

    public int vesselCount() {
        return totals.size();
    }

    public Map<String, Long> vesselTotals() {
        return Map.copyOf(totals);
    }

    public long grandTotal() {
        long grand = 0;
        for (long vesselTotal : totals.values()) {
            grand += vesselTotal;
        }
        return grand;
    }

    public long overweightContainers() {
        return overweightContainers;
    }

    public int flagCount() {
        return flagMessages.size();
    }

    public Set<String> flagMessages() {
        return Set.copyOf(flagMessages);
    }

    public List<String> firstFlags(int limit) {
        return flagMessages.stream().limit(limit).toList();
    }
}