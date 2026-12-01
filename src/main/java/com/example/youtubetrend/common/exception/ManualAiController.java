package com.example.youtubetrend.common.exception;

import org.springframework.http.MediaType;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;

@RestController
@RequestMapping("/api/ai/manual")
public class ManualAiController {
    @PostMapping("/{taskId}")
    public void submit(@PathVariable String taskId, @RequestBody ManualAnswer request) {
        ManualAiSupport.complete(taskId, request.response());
    }

    @PostMapping(value = "/{taskId}/image", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    public void submitImage(@PathVariable String taskId, @RequestPart("file") MultipartFile file) {
        if (!MediaType.IMAGE_PNG_VALUE.equalsIgnoreCase(file.getContentType())) {
            throw new IllegalArgumentException("Please upload the ChatGPT image as PNG");
        }
        try { ManualAiSupport.completeImage(taskId, file.getBytes()); }
        catch (java.io.IOException ex) { throw new IllegalArgumentException("Could not read uploaded image", ex); }
    }

    public record ManualAnswer(String response) {}
}
