package com.example.youtubetrend.publishing.service;

import com.example.youtubetrend.media.model.GeneratedMedia;
import com.example.youtubetrend.media.model.VideoPackaging;
import com.example.youtubetrend.media.repository.GeneratedMediaRepository;
import com.example.youtubetrend.media.repository.VideoPackagingRepository;
import com.example.youtubetrend.publishing.dto.YouTubeConnectionResponse;
import com.example.youtubetrend.publishing.dto.YouTubePublicationResponse;
import com.example.youtubetrend.publishing.model.*;
import com.example.youtubetrend.publishing.repository.*;
import com.example.youtubetrend.video.model.VideoProject;
import com.example.youtubetrend.video.repository.VideoProjectRepository;
import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.util.UriComponentsBuilder;
import java.nio.file.*;
import java.security.SecureRandom;
import java.time.OffsetDateTime;
import java.util.*;

@Service
public class YouTubePublishingService {
    private final YouTubeOAuthStateRepository states;
    private final YouTubeCredentialRepository credentials;
    private final YouTubePublicationRepository publications;
    private final VideoProjectRepository projects;
    private final VideoPackagingRepository metadata;
    private final GeneratedMediaRepository media;
    private final YouTubeApiClient client;
    private final YouTubeTokenCipher cipher;
    private final ObjectMapper mapper;
    private final String clientId,clientSecret,redirectUri;
    private final Path videoDirectory,mediaDirectory;
    private final SecureRandom random=new SecureRandom();

    public YouTubePublishingService(YouTubeOAuthStateRepository states,YouTubeCredentialRepository credentials,
        YouTubePublicationRepository publications,VideoProjectRepository projects,VideoPackagingRepository metadata,
        GeneratedMediaRepository media,YouTubeApiClient client,YouTubeTokenCipher cipher,ObjectMapper mapper,
        @Value("${app.youtube.oauth.client-id:}") String clientId,
        @Value("${app.youtube.oauth.client-secret:}") String clientSecret,
        @Value("${app.youtube.oauth.redirect-uri:}") String redirectUri,
        @Value("${app.video.storage-directory:./data/videos}") String videoDirectory,
        @Value("${app.media.storage-directory:./data/generated-media}") String mediaDirectory){
        this.states=states;this.credentials=credentials;this.publications=publications;this.projects=projects;
        this.metadata=metadata;this.media=media;this.client=client;this.cipher=cipher;this.mapper=mapper;
        this.clientId=clientId;this.clientSecret=clientSecret;this.redirectUri=redirectUri;
        this.videoDirectory=Path.of(videoDirectory).toAbsolutePath().normalize();
        this.mediaDirectory=Path.of(mediaDirectory).toAbsolutePath().normalize();
    }

    @Transactional
    public String authorizationUrl(){
        requireOAuthConfiguration();
        byte[] bytes=new byte[32];random.nextBytes(bytes);String state=Base64.getUrlEncoder().withoutPadding().encodeToString(bytes);
        states.deleteAll();
        states.save(new YouTubeOAuthState(state,OffsetDateTime.now().plusMinutes(10)));
        return UriComponentsBuilder.fromUriString("https://accounts.google.com/o/oauth2/v2/auth")
            .queryParam("client_id",clientId).queryParam("redirect_uri",redirectUri)
            .queryParam("response_type","code").queryParam("scope","https://www.googleapis.com/auth/youtube.upload https://www.googleapis.com/auth/yt-analytics.readonly https://www.googleapis.com/auth/youtube.readonly")
            .queryParam("access_type","offline").queryParam("prompt","consent")
            .queryParam("include_granted_scopes","true").queryParam("state",state).build().encode().toUriString();
    }

    @Transactional
    public YouTubeConnectionResponse completeAuthorization(String code,String state){
        if(code==null||code.isBlank()||state==null||state.isBlank())throw new IllegalArgumentException("OAuth code and state are required");
        YouTubeOAuthState saved=states.findByValue(state).orElseThrow(()->new IllegalArgumentException("Invalid or expired YouTube OAuth state"));
        states.delete(saved);
        if(saved.getExpiresAt().isBefore(OffsetDateTime.now()))throw new IllegalArgumentException("YouTube OAuth state has expired");
        String refreshToken=client.exchangeAuthorizationCode(code,redirectUri);
        String encrypted=cipher.encrypt(refreshToken);
        credentials.deleteAll();
        YouTubeCredential credential=credentials.save(new YouTubeCredential(encrypted));
        return new YouTubeConnectionResponse(true,credential.getConnectedAt());
    }

    @Transactional(readOnly=true)
    public YouTubeConnectionResponse connection(){
        return credentials.findAll().stream().findFirst()
            .map(c->new YouTubeConnectionResponse(true,c.getConnectedAt()))
            .orElseGet(()->new YouTubeConnectionResponse(false,null));
    }

    public YouTubePublicationResponse publish(UUID projectId,String metadataId,String privacyStatus){
        if(!Set.of("PRIVATE","UNLISTED").contains(privacyStatus))
            throw new IllegalArgumentException("Initial upload privacy must be PRIVATE or UNLISTED; use the explicit public confirmation endpoint for public publishing");
        return publishInternal(projectId,metadataId,privacyStatus);
    }

    public YouTubePublicationResponse publishPublic(UUID projectId,String metadataId,boolean confirmed){
        if(!confirmed)throw new IllegalArgumentException("Explicit confirmation is required before public publishing");
        return publishInternal(projectId,metadataId,"PUBLIC");
    }

    private YouTubePublicationResponse publishInternal(UUID projectId,String metadataId,String privacyStatus){
        VideoProject project=projects.findById(projectId).orElseThrow(()->new IllegalArgumentException("Video project not found"));
        if(!"RENDERED".equals(project.getStatus())||project.getOutputKey()==null)
            throw new IllegalStateException("Video must be rendered before uploading");
        VideoPackaging seo=metadata.findById(UUID.fromString(metadataId))
            .orElseThrow(()->new IllegalArgumentException("Approved SEO metadata not found"));
        if(!seo.getAssetPlanId().equals(project.getAssetPlanId()))throw new IllegalArgumentException("SEO metadata does not belong to this video project");
        if(!"APPROVED".equals(seo.getReviewStatus()))throw new IllegalStateException("SEO metadata must be approved before uploading");
        UUID thumbnailId=seo.getThumbnailMediaId();
        if(thumbnailId==null)throw new IllegalStateException("Approved thumbnail must be linked to SEO metadata before uploading");
        GeneratedMedia thumbnail=media.findById(thumbnailId).orElseThrow(()->new IllegalArgumentException("Thumbnail not found"));
        if(!"THUMBNAIL".equals(thumbnail.getMediaType())||!"APPROVED".equals(thumbnail.getReviewStatus()))
            throw new IllegalStateException("Thumbnail must be approved before uploading");
        Path video=videoDirectory.resolve(project.getOutputKey()).normalize();
        Path image=mediaDirectory.resolve(thumbnail.getStorageKey()).normalize();
        if(!video.startsWith(videoDirectory)||!Files.isRegularFile(video)||!image.startsWith(mediaDirectory)||!Files.isRegularFile(image))
            throw new IllegalStateException("Rendered video or approved thumbnail file is unavailable");
        YouTubePublication existing=publications.findByVideoProjectId(projectId).orElse(null);
        if(existing!=null){
            if("UPLOADED".equals(existing.getStatus()))return YouTubePublicationResponse.from(existing);
            if(Set.of("VIDEO_UPLOADED","FAILED").contains(existing.getStatus())&&existing.getYoutubeVideoId()!=null){
                try{
                    String access=accessToken();client.setThumbnail(access,existing.getYoutubeVideoId(),image);
                    existing.uploaded(existing.getYoutubeVideoId());return YouTubePublicationResponse.from(publications.save(existing));
                }catch(Exception ex){existing.failed(safeMessage(ex));return YouTubePublicationResponse.from(publications.save(existing));}
            }
            throw new IllegalStateException("A publication attempt already exists in status "+existing.getStatus()+"; inspect it before retrying to avoid duplicate uploads");
        }
        YouTubeCredential credential=credentials.findAll().stream().findFirst()
            .orElseThrow(()->new IllegalStateException("Connect a YouTube channel with OAuth before uploading"));
        YouTubePublication publication=publications.save(new YouTubePublication(projectId,seo.getId(),privacyStatus));
        try{
            String access=client.refreshAccessToken(cipher.decrypt(credential.getRefreshTokenEncrypted()));
            List<String> tags=mapper.readValue(seo.getTagsJson(),new TypeReference<>(){});
            String videoId=client.uploadVideo(access,seo.getTitle(),seo.getDescription(),tags,privacyStatus,video);
            publication.videoUploaded(videoId);publication=publications.save(publication);
            client.setThumbnail(access,videoId,image);
            publication.uploaded(videoId);
        }catch(Exception ex){publication.failed(safeMessage(ex));}
        return YouTubePublicationResponse.from(publications.save(publication));
    }

    @Transactional(readOnly=true)
    public YouTubePublicationResponse publication(UUID projectId){
        return YouTubePublicationResponse.from(publications.findByVideoProjectId(projectId)
            .orElseThrow(()->new IllegalArgumentException("No YouTube publication found for this video project")));
    }

    private String accessToken(){
        YouTubeCredential credential=credentials.findAll().stream().findFirst()
            .orElseThrow(()->new IllegalStateException("Connect a YouTube channel with OAuth before uploading"));
        return client.refreshAccessToken(cipher.decrypt(credential.getRefreshTokenEncrypted()));
    }
    private void requireOAuthConfiguration(){
        if(clientId.isBlank()||clientSecret.isBlank()||redirectUri.isBlank())
            throw new IllegalStateException("YOUTUBE_OAUTH_CLIENT_ID, YOUTUBE_OAUTH_CLIENT_SECRET and YOUTUBE_OAUTH_REDIRECT_URI must be configured");
    }
    private String safeMessage(Exception ex){
        String message=ex.getMessage()==null?"YouTube upload failed":ex.getMessage();
        return message.length()>500?message.substring(0,500):message;
    }
}
