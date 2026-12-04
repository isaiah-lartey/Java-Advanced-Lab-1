package com.amalitech.training.dua.tools;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Base64;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

// The known-correct answer written by the generator and read by the stress runner.
public record ExpectedAnswer(
        long grandTotal,
        long overweightContainers,
        int overweightFlags,
        Map<String, Long> vesselTotals,
        Set<String> warningMessages) {

    public ExpectedAnswer {
        vesselTotals = Map.copyOf(vesselTotals);
        warningMessages = Set.copyOf(warningMessages);
        if (overweightFlags != warningMessages.size()) {
            throw new IllegalArgumentException(
                    "Expected flag count does not match expected flag messages");
        }
    }

    public static ExpectedAnswer read(Path file) throws IOException {
        List<String> lines = Files.readAllLines(file, StandardCharsets.UTF_8);
        if (lines.isEmpty()) {
            throw new IOException("Expected answer file is empty: " + file);
        }

        String[] summary = lines.get(0).split(",", -1);
        if (summary.length != 3) {
            throw new IOException("Invalid expected answer summary at " + file + ":1");
        }

        try {
            long grandTotal = Long.parseLong(summary[0]);
            long overweightContainers = Long.parseLong(summary[1]);
            int overweightFlags = Integer.parseInt(summary[2]);
            Map<String, Long> vesselTotals = new HashMap<>();
            Set<String> warningMessages = new HashSet<>();

            for (int index = 1; index < lines.size(); index++) {
                readDetailLine(lines.get(index), index + 1, file, vesselTotals, warningMessages);
            }

            if (vesselTotals.isEmpty()) {
                throw new IOException(
                        "Expected answer has no vessel totals; run generate: " + file);
            }
            if (warningMessages.size() != overweightFlags) {
                throw new IOException(
                        "Expected answer flag count does not match its messages: " + file);
            }
            if (vesselTotals.values().stream().mapToLong(Long::longValue).sum() != grandTotal) {
                throw new IOException(
                        "Expected answer vessel totals do not match grand total: " + file);
            }

            return new ExpectedAnswer(
                    grandTotal,
                    overweightContainers,
                    overweightFlags,
                    vesselTotals,
                    warningMessages);
        } catch (NumberFormatException exception) {
            throw new IOException(
                    "Invalid numeric value in expected answer file: " + file, exception);
        }
    }

    public void write(Path file) throws IOException {
        StringBuilder content = new StringBuilder()
                .append(grandTotal)
                .append(',')
                .append(overweightContainers)
                .append(',')
                .append(overweightFlags)
                .append('\n');

        vesselTotals.entrySet().stream()
                .sorted(Map.Entry.comparingByKey())
                .forEach(entry -> content.append("V,")
                        .append(encode(entry.getKey()))
                        .append(',')
                        .append(entry.getValue())
                        .append('\n'));
        warningMessages.stream()
                .sorted()
                .forEach(message -> content.append("F,")
                        .append(encode(message))
                        .append('\n'));

        Files.writeString(file, content, StandardCharsets.UTF_8);
    }

    private static void readDetailLine(
            String line,
            int lineNumber,
            Path file,
            Map<String, Long> vesselTotals,
            Set<String> warningMessages) throws IOException {
        String[] fields = line.split(",", -1);
        try {
            if (fields.length == 3 && fields[0].equals("V")) {
                String vessel = decode(fields[1]);
                long total = Long.parseLong(fields[2]);
                if (vesselTotals.putIfAbsent(vessel, total) != null) {
                    throw new IOException("Duplicate vessel entry at " + file + ":" + lineNumber);
                }
            } else if (fields.length == 2 && fields[0].equals("F")) {
                if (!warningMessages.add(decode(fields[1]))) {
                    throw new IOException("Duplicate flag entry at " + file + ":" + lineNumber);
                }
            } else {
                throw new IOException(
                        "Invalid expected answer entry at " + file + ":" + lineNumber);
            }
        } catch (IllegalArgumentException exception) {
            throw new IOException(
                    "Invalid expected answer entry at " + file + ":" + lineNumber, exception);
        }
    }

    private static String encode(String value) {
        return Base64.getEncoder().encodeToString(value.getBytes(StandardCharsets.UTF_8));
    }

    private static String decode(String value) {
        return new String(Base64.getDecoder().decode(value), StandardCharsets.UTF_8);
    }
}