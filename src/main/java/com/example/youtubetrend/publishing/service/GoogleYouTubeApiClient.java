package com.example.youtubetrend.publishing.service;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.MediaType;
import org.springframework.stereotype.Component;
import org.springframework.util.LinkedMultiValueMap;
import org.springframework.util.MultiValueMap;
import org.springframework.web.client.RestClient;
import org.springframework.web.util.UriComponentsBuilder;
import java.net.URI;
import java.net.http.*;
import java.nio.file.*;
import java.util.*;

@Component
public class GoogleYouTubeApiClient implements YouTubeApiClient {
    private final RestClient oauth;
    private final String clientId,clientSecret;
    private final ObjectMapper mapper;
    private final HttpClient http=HttpClient.newBuilder().followRedirects(HttpClient.Redirect.NEVER).build();
    public GoogleYouTubeApiClient(@Value("${app.youtube.oauth.client-id:}") String clientId,
        @Value("${app.youtube.oauth.client-secret:}") String clientSecret,ObjectMapper mapper){
        this.clientId=clientId;this.clientSecret=clientSecret;this.mapper=mapper;
        oauth=RestClient.builder().baseUrl("https://oauth2.googleapis.com").build();
    }
    @Override public String exchangeAuthorizationCode(String code,String redirectUri){
        MultiValueMap<String,String> form=new LinkedMultiValueMap<>();
        form.add("code",code);form.add("client_id",clientId);form.add("client_secret",clientSecret);
        form.add("redirect_uri",redirectUri);form.add("grant_type","authorization_code");
        JsonNode result=oauth.post().uri("/token").contentType(MediaType.APPLICATION_FORM_URLENCODED).body(form).retrieve().body(JsonNode.class);
        String refresh=result==null?"":result.path("refresh_token").asText("");
        if(refresh.isBlank())throw new IllegalStateException("Google did not return a refresh token; reconnect with consent");
        return refresh;
    }
    @Override public String refreshAccessToken(String refreshToken){
        MultiValueMap<String,String> form=new LinkedMultiValueMap<>();
        form.add("client_id",clientId);form.add("client_secret",clientSecret);form.add("refresh_token",refreshToken);form.add("grant_type","refresh_token");
        JsonNode result=oauth.post().uri("/token").contentType(MediaType.APPLICATION_FORM_URLENCODED).body(form).retrieve().body(JsonNode.class);
        String token=result==null?"":result.path("access_token").asText("");
        if(token.isBlank())throw new IllegalStateException("Google access token refresh failed");
        return token;
    }
    @Override public String uploadVideo(String token,String title,String description,List<String> tags,String privacy,Path file){
        try{
            long size=Files.size(file);
            Map<String,Object> snippet=Map.of("title",title,"description",description,"tags",tags,"categoryId","22");
            Map<String,Object> status=Map.of("privacyStatus",privacy,"selfDeclaredMadeForKids",false);
            byte[] metadata=mapper.writeValueAsBytes(Map.of("snippet",snippet,"status",status));
            HttpRequest initiate=HttpRequest.newBuilder(URI.create("https://www.googleapis.com/upload/youtube/v3/videos?uploadType=resumable&part=snippet,status"))
                .header("Authorization","Bearer "+token).header("Content-Type","application/json; charset=UTF-8")
                .header("X-Upload-Content-Type","video/mp4").header("X-Upload-Content-Length",Long.toString(size))
                .POST(HttpRequest.BodyPublishers.ofByteArray(metadata)).build();
            HttpResponse<Void> started=http.send(initiate,HttpResponse.BodyHandlers.discarding());
            if(started.statusCode()<200||started.statusCode()>=300)throw new IllegalStateException("YouTube upload session creation failed: HTTP "+started.statusCode());
            String location=started.headers().firstValue("Location").orElseThrow(()->new IllegalStateException("YouTube did not return an upload session URL"));
            HttpRequest upload=HttpRequest.newBuilder(URI.create(location)).header("Authorization","Bearer "+token)
                .header("Content-Type","video/mp4").PUT(HttpRequest.BodyPublishers.ofFile(file)).build();
            HttpResponse<String> result=http.send(upload,HttpResponse.BodyHandlers.ofString());
            if(result.statusCode()<200||result.statusCode()>=300)throw new IllegalStateException("YouTube video upload failed: HTTP "+result.statusCode());
            String id=mapper.readTree(result.body()).path("id").asText("");
            if(id.isBlank())throw new IllegalStateException("YouTube response did not contain a video ID");
            return id;
        }catch(InterruptedException ex){Thread.currentThread().interrupt();throw new IllegalStateException("YouTube upload was interrupted",ex);}
        catch(Exception ex){if(ex instanceof IllegalStateException state)throw state;throw new IllegalStateException("YouTube video upload failed",ex);}
    }
    @Override public void setThumbnail(String token,String videoId,Path file){
        try{
            URI uri=URI.create("https://www.googleapis.com/upload/youtube/v3/thumbnails/set?videoId="+videoId+"&uploadType=media");
            HttpRequest request=HttpRequest.newBuilder(uri).header("Authorization","Bearer "+token)
                .header("Content-Type","image/png").POST(HttpRequest.BodyPublishers.ofFile(file)).build();
            HttpResponse<String> response=http.send(request,HttpResponse.BodyHandlers.ofString());
            if(response.statusCode()<200||response.statusCode()>=300)throw new IllegalStateException("YouTube thumbnail upload failed: HTTP "+response.statusCode());
        }catch(InterruptedException ex){Thread.currentThread().interrupt();throw new IllegalStateException("Thumbnail upload was interrupted",ex);}
        catch(Exception ex){if(ex instanceof IllegalStateException state)throw state;throw new IllegalStateException("YouTube thumbnail upload failed",ex);}
    }
}
