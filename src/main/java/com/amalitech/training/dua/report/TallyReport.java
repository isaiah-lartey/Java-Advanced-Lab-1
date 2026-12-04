package com.amalitech.training.dua.report;

import com.amalitech.training.dua.domain.TallyResult;

import java.io.PrintStream;

// The only class that prints the report, in exactly the format the clerks know.
public final class TallyReport {

    private TallyReport() {
    }

    public static void print(TallyResult result) {
        print(result, System.out);
    }

    static void print(TallyResult result, PrintStream output) {
        output.println(
                result.vesselCount() + " vessels loaded, " + result.grandTotal() + " kg in total.");
        output.println(
                result.overweightContainers() + " containers over their legal limit, for example:");
        result.firstFlags(5).forEach(flag -> output.println("  " + flag));
    }
}