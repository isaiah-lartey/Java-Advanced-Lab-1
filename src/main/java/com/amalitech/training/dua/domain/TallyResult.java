package com.amalitech.training.dua.domain;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

// Moved out of BatchTally with no change in behaviour. It is still NOT thread-safe:
// that is defects #1, #6 and #7, fixed one commit at a time.
public final class TallyResult {

    private final Map<String, Long> totals = new HashMap<>();   // kilograms loaded per vessel
    private long overweightContainers = 0;
    private final List<String> warnings = new ArrayList<>();    // one flag per overweight container

    public void addWeight(String vessel, long kg) {
        totals.put(vessel, totals.getOrDefault(vessel, 0L) + kg);
    }

    public void countOverweight() {
        overweightContainers = overweightContainers + 1;
    }

    public void addWarning(String msg) {
        boolean seen = false;
        for (String w : warnings) {
            if (w.equals(msg)) { seen = true; break; }
        }
        if (!seen) warnings.add(msg);
    }

    public int vesselCount() {
        return totals.size();
    }

    public long grandTotal() {
        long grand = 0;
        for (long v : totals.values()) grand += v;
        return grand;
    }

    public long overweightContainers() {
        return overweightContainers;
    }

    public int warningCount() {
        return warnings.size();
    }

    public List<String> firstWarnings(int limit) {
        return warnings.stream().limit(limit).toList();
    }
}