package com.example.youtubetrend.assets.service;

import com.example.youtubetrend.script.model.VideoScript;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.springframework.stereotype.Component;
import java.util.*;

@Component
public class RuleBasedAssetPlanningProvider implements AssetPlanningProvider {
    private final ObjectMapper mapper;

    public RuleBasedAssetPlanningProvider(ObjectMapper mapper) { this.mapper = mapper; }

    @Override
    public List<AssetItem> createPlan(VideoScript script) {
        try {
            JsonNode sections = mapper.readTree(script.getSectionsJson());
            JsonNode research = mapper.readTree(script.getResearchNotesJson());
            List<String> notes = new ArrayList<>();
            research.forEach(note -> notes.add(note.asText()));
            List<JsonNode> ordered = new ArrayList<>();
            sections.forEach(ordered::add);
            if (ordered.isEmpty()) throw new IllegalArgumentException("Script has no sections to plan assets for");

            String ratio = script.getFormat().name().equals("SHORTS") ? "9:16" : "16:9";
            int perSection = Math.max(3, script.getTargetDurationSeconds() / ordered.size());
            List<AssetItem> items = new ArrayList<>();
            int timeline = 0;
            for (int i = 0; i < ordered.size(); i++) {
                JsonNode section = ordered.get(i);
                String heading = required(section, "heading");
                String visual = required(section, "visualNotes");
                String category = category(visual);
                String method = method(category);
                String title = heading + " — visual " + (i + 1);
                String prompt = "Create a " + ratio + " " + category.toLowerCase(Locale.ROOT)
                    + " based only on this production brief: " + visual
                    + ". Do not add unverified factual details or imply documentary evidence.";
                items.add(new AssetItem(i + 1, heading, category, title,
                    "Support the narration in this script section", visual, prompt,
                    timeline, perSection, ratio, method,
                    "Use original material or verify the stock license, attribution and commercial-use rights before use.",
                    notes, "DRAFT"));
                timeline += perSection;
            }
            return List.copyOf(items);
        } catch (IllegalArgumentException ex) {
            throw ex;
        } catch (Exception ex) {
            throw new IllegalStateException("Could not create asset plan from saved script", ex);
        }
    }

    private String category(String visual) {
        String text = visual.toLowerCase(Locale.ROOT);
        if (contains(text, "diagram", "chart", "graph", "map", "infographic")) return "DIAGRAM";
        if (contains(text, "screen", "software", "website", "app", "interface")) return "SCREEN_RECORDING";
        if (contains(text, "text overlay", "title card", "on-screen text", "subtitle")) return "TEXT_OVERLAY";
        if (contains(text, "photo", "still image", "portrait", "photograph")) return "STILL_IMAGE";
        if (contains(text, "music", "sound effect", "voiceover", "audio")) return "AUDIO";
        return "B_ROLL";
    }

    private String method(String category) {
        return switch (category) {
            case "DIAGRAM", "STILL_IMAGE" -> "GENERATED";
            case "SCREEN_RECORDING" -> "CREATOR_RECORDED";
            case "TEXT_OVERLAY" -> "EDIT_ONLY";
            case "AUDIO" -> "CREATOR_RECORDED";
            default -> "LICENSED_STOCK";
        };
    }

    private boolean contains(String value, String... terms) {
        return Arrays.stream(terms).anyMatch(value::contains);
    }

    private String required(JsonNode node, String field) {
        String value = node.path(field).asText("").trim();
        if (value.isBlank()) throw new IllegalArgumentException("Script section is missing " + field);
        return value;
    }
}