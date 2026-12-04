package com.amalitech.training.dua.domain;

import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

public final class TallyResult {

    private final Map<String, Long> totals = new HashMap<>();
    private long overweightContainers;
    private final Map<String, OverweightFlag> flagsByMessage = new LinkedHashMap<>();

    public void merge(ManifestTally tally) {
        tally.weightByVessel().forEach((vessel, kg) -> totals.merge(vessel, kg, Long::sum));
        overweightContainers += tally.overweightContainers();
        tally.flags().forEach(flag -> flagsByMessage.putIfAbsent(flag.message(), flag));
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

    public int warningCount() {
        return flagsByMessage.size();
    }

    public Set<String> warningMessages() {
        return Set.copyOf(flagsByMessage.keySet());
    }

    public List<String> firstWarnings(int limit) {
        return flagsByMessage.keySet().stream().limit(limit).toList();
    }
}