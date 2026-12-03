package de.solvex.instasave.download;

import de.solvex.instasave.parse.MediaPlatform;

public record DownloadEntry(
    long id,
    String name,
    String mime,
    MediaPlatform platform,
    int status,
    long received,
    long total,
    long updatedAt,
    boolean available) {}
