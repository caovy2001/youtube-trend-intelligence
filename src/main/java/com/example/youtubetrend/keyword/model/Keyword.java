package com.example.youtubetrend.keyword.model;

import jakarta.persistence.*;
import java.text.Normalizer;
import java.time.OffsetDateTime;
import java.util.Locale;
import java.util.UUID;

@Entity
@Table(name = "keywords")
public class Keyword {
    @Id private UUID id;
    @Column(name = "channel_id", nullable = false) private UUID channelId;
    @Column(nullable = false, length = 300) private String text;
    @Column(name = "normalized_text", nullable = false, length = 300) private String normalizedText;
    @Enumerated(EnumType.STRING)
    @Column(name = "keyword_type", nullable = false, length = 40) private KeywordType type;
    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 40) private KeywordSource source;
    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 40) private KeywordStatus status;
    @Column(nullable = false) private OffsetDateTime createdAt;

    protected Keyword() {}

    public Keyword(UUID channelId, String text, KeywordType type, KeywordSource source) {
        this.id = UUID.randomUUID();
        this.channelId = channelId;
        this.text = text.trim();
        this.normalizedText = normalize(text);
        this.type = type;
        this.source = source;
        this.status = KeywordStatus.ACTIVE;
        this.createdAt = OffsetDateTime.now();
    }

    public static String normalize(String value) {
        String lowerCase = value.trim().toLowerCase(Locale.ROOT).replace('đ', 'd');
        String decomposed = Normalizer.normalize(lowerCase, Normalizer.Form.NFD);
        String normalized = decomposed.replaceAll("\\p{M}", "")
            .replaceAll("[^\\p{L}\\p{N}]+", " ")
            .replaceAll("\\s+", " ")
            .trim();
        return Normalizer.normalize(normalized, Normalizer.Form.NFC);
    }

    public UUID getId() { return id; }
    public UUID getChannelId() { return channelId; }
    public String getText() { return text; }
    public KeywordType getType() { return type; }
    public KeywordSource getSource() { return source; }
    public KeywordStatus getStatus() { return status; }
    public OffsetDateTime getCreatedAt() { return createdAt; }
}
