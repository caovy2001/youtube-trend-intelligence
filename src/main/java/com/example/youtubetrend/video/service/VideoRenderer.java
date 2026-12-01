package com.example.youtubetrend.video.service;

import java.nio.file.Path;
import java.util.List;

public interface VideoRenderer {
    void render(List<VideoClip> clips, Path voiceover, String aspectRatio, Path output) throws Exception;
}
