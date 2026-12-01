package com.example.youtubetrend.publishing.model;

import jakarta.persistence.*;
import java.time.OffsetDateTime;
import java.util.UUID;

@Entity
@Table(name="youtube_credentials")
public class YouTubeCredential {
    @Id private UUID id;
    @Column(name="refresh_token_encrypted",nullable=false,columnDefinition="text") private String refreshTokenEncrypted;
    @Column(name="connected_at",nullable=false) private OffsetDateTime connectedAt;
    protected YouTubeCredential(){}
    public YouTubeCredential(String token){id=UUID.randomUUID();refreshTokenEncrypted=token;connectedAt=OffsetDateTime.now();}
    public String getRefreshTokenEncrypted(){return refreshTokenEncrypted;} public OffsetDateTime getConnectedAt(){return connectedAt;}
}
