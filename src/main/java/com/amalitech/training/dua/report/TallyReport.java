package com.amalitech.training.dua.report;

import com.amalitech.training.dua.domain.TallyResult;

// The only class that prints the report, in exactly the format the clerks know.
public final class TallyReport {

    private TallyReport() {
    }

    public static void print(TallyResult result) {
        System.out.println(
                result.vesselCount() + " vessels loaded, " + result.grandTotal() + " kg in total.");
        System.out.println(
                result.overweightContainers() + " containers over their legal limit, for example:");
        result.firstWarnings(5).forEach(warning -> System.out.println("  " + warning));
    }
}