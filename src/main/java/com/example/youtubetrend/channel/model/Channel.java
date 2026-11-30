package com.example.youtubetrend.channel.model;

import jakarta.persistence.*;
import java.time.OffsetDateTime;
import java.util.*;

@Entity
@Table(name = "channels")
public class Channel {
    @Id private UUID id;
    @Column(nullable = false, length = 160) private String name;
    @Column(nullable = false, length = 200) private String niche;
    @Column(columnDefinition = "text") private String description;
    private Integer targetAgeMin;
    private Integer targetAgeMax;
    @Column(nullable = false, length = 40) private String targetLanguage;
    @Column(nullable = false, length = 100) private String targetMarket;
    private Integer targetDurationMin;
    private Integer targetDurationMax;

    @ElementCollection(fetch = FetchType.EAGER)
    @CollectionTable(name = "channel_content_pillars", joinColumns = @JoinColumn(name = "channel_id"))
    @Column(name = "pillar", nullable = false, length = 120)
    private Set<String> contentPillars = new LinkedHashSet<>();

    @ElementCollection(fetch = FetchType.EAGER)
    @CollectionTable(name = "channel_video_formats", joinColumns = @JoinColumn(name = "channel_id"))
    @Enumerated(EnumType.STRING)
    @Column(name = "video_format", nullable = false, length = 40)
    private Set<VideoFormat> videoFormats = new LinkedHashSet<>();

    @Column(nullable = false) private OffsetDateTime createdAt;
    @Column(nullable = false) private OffsetDateTime updatedAt;

    protected Channel() {}

    public Channel(String name, String niche, String description, Integer ageMin, Integer ageMax,
                   String language, String market, Integer durationMin, Integer durationMax,
                   Set<String> pillars, Set<VideoFormat> formats) {
        this.id = UUID.randomUUID();
        apply(name, niche, description, ageMin, ageMax, language, market, durationMin,
              durationMax, pillars, formats);
        this.createdAt = OffsetDateTime.now();
        this.updatedAt = this.createdAt;
    }

    public void update(String name, String niche, String description, Integer ageMin, Integer ageMax,
                       String language, String market, Integer durationMin, Integer durationMax,
                       Set<String> pillars, Set<VideoFormat> formats) {
        apply(name, niche, description, ageMin, ageMax, language, market, durationMin,
              durationMax, pillars, formats);
        this.updatedAt = OffsetDateTime.now();
    }

    private void apply(String name, String niche, String description, Integer ageMin, Integer ageMax,
                       String language, String market, Integer durationMin, Integer durationMax,
                       Set<String> pillars, Set<VideoFormat> formats) {
        this.name = name; this.niche = niche; this.description = description;
        this.targetAgeMin = ageMin; this.targetAgeMax = ageMax;
        this.targetLanguage = language; this.targetMarket = market;
        this.targetDurationMin = durationMin; this.targetDurationMax = durationMax;
        this.contentPillars = new LinkedHashSet<>(pillars == null ? Set.of() : pillars);
        this.videoFormats = new LinkedHashSet<>(formats == null ? Set.of() : formats);
    }

    public UUID getId() { return id; }
    public String getName() { return name; }
    public String getNiche() { return niche; }
    public String getDescription() { return description; }
    public Integer getTargetAgeMin() { return targetAgeMin; }
    public Integer getTargetAgeMax() { return targetAgeMax; }
    public String getTargetLanguage() { return targetLanguage; }
    public String getTargetMarket() { return targetMarket; }
    public Integer getTargetDurationMin() { return targetDurationMin; }
    public Integer getTargetDurationMax() { return targetDurationMax; }
    public Set<String> getContentPillars() { return Set.copyOf(contentPillars); }
    public Set<VideoFormat> getVideoFormats() { return Set.copyOf(videoFormats); }
    public OffsetDateTime getCreatedAt() { return createdAt; }
    public OffsetDateTime getUpdatedAt() { return updatedAt; }
}
