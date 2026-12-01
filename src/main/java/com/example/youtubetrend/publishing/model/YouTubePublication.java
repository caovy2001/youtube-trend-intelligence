package com.example.youtubetrend.publishing.model;

import jakarta.persistence.*;
import java.time.OffsetDateTime;
import java.util.UUID;

@Entity
@Table(name="youtube_publications",uniqueConstraints=@UniqueConstraint(name="uq_youtube_publication_project",columnNames="video_project_id"))
public class YouTubePublication {
    @Id private UUID id;
    @Column(name="video_project_id",nullable=false,unique=true) private UUID videoProjectId;
    @Column(name="metadata_id",nullable=false) private UUID metadataId;
    @Column(name="youtube_video_id",length=40) private String youtubeVideoId;
    @Column(name="privacy_status",nullable=false,length=20) private String privacyStatus;
    @Column(nullable=false,length=20) private String status;
    @Column(name="error_message",columnDefinition="text") private String errorMessage;
    @Column(name="created_at",nullable=false) private OffsetDateTime createdAt;
    @Column(name="uploaded_at") private OffsetDateTime uploadedAt;
    protected YouTubePublication(){}
    public YouTubePublication(UUID projectId,UUID metadataId,String privacy){
        id=UUID.randomUUID();videoProjectId=projectId;this.metadataId=metadataId;privacyStatus=privacy;status="UPLOADING";createdAt=OffsetDateTime.now();
    }
    public UUID getId(){return id;} public UUID getVideoProjectId(){return videoProjectId;}
    public UUID getMetadataId(){return metadataId;} public String getYoutubeVideoId(){return youtubeVideoId;}
    public String getPrivacyStatus(){return privacyStatus;} public String getStatus(){return status;}
    public String getErrorMessage(){return errorMessage;} public OffsetDateTime getCreatedAt(){return createdAt;}
    public OffsetDateTime getUploadedAt(){return uploadedAt;}
    public void videoUploaded(String videoId){youtubeVideoId=videoId;status="VIDEO_UPLOADED";errorMessage=null;}
    public void uploaded(String videoId){youtubeVideoId=videoId;status="UPLOADED";uploadedAt=OffsetDateTime.now();errorMessage=null;}
    public void failed(String message){status="FAILED";errorMessage=message;}
}
