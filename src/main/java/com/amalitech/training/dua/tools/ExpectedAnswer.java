package com.amalitech.training.dua.tools;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;

// The known-correct answer written by the generator and read by the stress runner.
public record ExpectedAnswer(long grandTotal, long overweightContainers, int overweightFlags) {

    public static ExpectedAnswer read(Path file) throws IOException {
        String[] e = Files.readString(file).trim().split(",");
        return new ExpectedAnswer(Long.parseLong(e[0]), Long.parseLong(e[1]), Integer.parseInt(e[2]));
    }

    public void write(Path file) throws IOException {
        Files.writeString(file, grandTotal + "," + overweightContainers + "," + overweightFlags + "\n");
    }
}