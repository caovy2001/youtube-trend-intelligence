package com.example.youtubetrend.media.service;

import com.example.youtubetrend.script.model.VideoScript;
import com.example.youtubetrend.common.exception.ManualAiSupport;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.MediaType;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClient;
import java.util.*;

@Component
public class OpenAiSeoGenerationProvider implements SeoGenerationProvider {
    private final RestClient client;
    private final ObjectMapper mapper;
    private final String apiKey;
    private final String model;

    public OpenAiSeoGenerationProvider(@Value("${app.media.openai.base-url:https://api.openai.com/v1}") String baseUrl,
        @Value("${app.media.openai.api-key:}") String apiKey,
        @Value("${app.seo.openai.model:gpt-4.1-mini}") String model,ObjectMapper mapper) {
        this.apiKey=apiKey;this.model=model;this.mapper=mapper;
        client=RestClient.builder().baseUrl(baseUrl)
            .defaultHeader("Authorization","Bearer "+(apiKey==null?"":apiKey)).build();
    }

    @Override public GeneratedSeoMetadata generate(VideoScript script) {
        String prompt="""
            Create YouTube publishing metadata from the supplied original video script.
            Return JSON only with fields: title, description, tags, hashtags, pinnedComment.
            Requirements:
            - title: compelling, accurate, natural, under 100 characters; do not use misleading clickbait.
            - description: useful opening summary, concise context, and a clear call to action; do not invent sources, facts, links or timestamps.
            - tags: 5 to 15 relevant search phrases, each short, no duplicates.
            - hashtags: 3 to 5 relevant hashtags, each beginning with #.
            - pinnedComment: one natural question or discussion prompt related to the script.
            - Never claim evidence or details that are not present in the script.
            Format: %s
            Script title: %s
            Hook: %s
            Sections JSON: %s
            Closing: %s
            """.formatted(script.getFormat(),script.getTitle(),script.getHook(),script.getSectionsJson(),script.getClosing());
        try {
            String content;
            if(apiKey==null||apiKey.isBlank()){
                content=ManualAiSupport.responseOrRequest(prompt);
            }else{
                String response=client.post().uri("/chat/completions").contentType(MediaType.APPLICATION_JSON)
                    .body(Map.of("model",model,"temperature",0.4,"response_format",Map.of("type","json_object"),
                        "messages",List.of(Map.of("role","system","content","You are a careful YouTube SEO editor. Return valid JSON only."),
                            Map.of("role","user","content",prompt))))
                    .retrieve().body(String.class);
                var root=mapper.readTree(response);
                content=root.path("choices").path(0).path("message").path("content").asText("");
            }
            var json=mapper.readTree(content);
            String title=json.path("title").asText("").trim();
            String description=json.path("description").asText("").trim();
            if(title.isBlank()||title.length()>100||description.isBlank())
                throw new IllegalStateException("OpenAI returned invalid YouTube title or description");
            List<String> tags=mapper.convertValue(json.path("tags"),mapper.getTypeFactory().constructCollectionType(List.class,String.class));
            List<String> hashtags=mapper.convertValue(json.path("hashtags"),mapper.getTypeFactory().constructCollectionType(List.class,String.class));
            String pinned=json.path("pinnedComment").asText("").trim();
            if(tags==null||tags.isEmpty()||hashtags==null||hashtags.isEmpty())
                throw new IllegalStateException("OpenAI returned incomplete YouTube tags or hashtags");
            tags=tags.stream().filter(Objects::nonNull).map(String::trim).filter(s->!s.isBlank()).distinct().limit(15).toList();
            hashtags=hashtags.stream().filter(Objects::nonNull).map(String::trim).filter(s->s.matches("#[\\p{L}\\p{N}_]+")).distinct().limit(5).toList();
            if(hashtags.isEmpty())throw new IllegalStateException("OpenAI returned no valid hashtags");
            if(tags.stream().mapToInt(String::length).sum()+Math.max(0,tags.size()-1)>500)
                throw new IllegalStateException("Generated YouTube tags exceed the 500-character limit");
            return new GeneratedSeoMetadata(title,description,tags,hashtags,pinned);
        } catch(IllegalStateException ex){throw ex;}
        catch(Exception ex){throw new IllegalStateException("OpenAI SEO generation failed",ex);}
    }
    @Override public String modelName(){return model;}
}
