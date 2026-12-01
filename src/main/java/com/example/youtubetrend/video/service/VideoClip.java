package com.example.youtubetrend.video.service;

import java.nio.file.Path;

public record VideoClip(int sequence, Path source, boolean video, int durationSeconds) {}
