package com.example.youtubetrend.script.service;

import java.util.List;

public record GeneratedScript(String title, String hook, List<Section> sections,
                              String closing, List<String> researchNotes) {
    public record Section(String heading, String narration, String visualNotes, String transition) {}
}