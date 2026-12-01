package com.example.youtubetrend.publishing.model;

import jakarta.persistence.*;
import java.time.OffsetDateTime;
import java.util.UUID;

@Entity
@Table(name="youtube_oauth_states")
public class YouTubeOAuthState {
    @Id private UUID id;
    @Column(name="state_value",nullable=false,unique=true,length=100) private String value;
    @Column(name="expires_at",nullable=false) private OffsetDateTime expiresAt;
    protected YouTubeOAuthState(){}
    public YouTubeOAuthState(String value,OffsetDateTime expiresAt){this.id=UUID.randomUUID();this.value=value;this.expiresAt=expiresAt;}
    public String getValue(){return value;} public OffsetDateTime getExpiresAt(){return expiresAt;}
}
