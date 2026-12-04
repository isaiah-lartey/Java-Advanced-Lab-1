package com.amalitech.training.dua.repository;

import java.io.BufferedReader;
import java.io.IOException;
import java.nio.file.Path;
import java.util.List;

public interface ManifestRepository {

    List<Path> listManifests() throws IOException;

    // The caller gets an open reader and is responsible for closing it (defect #8).
    BufferedReader open(Path manifest) throws IOException;
}