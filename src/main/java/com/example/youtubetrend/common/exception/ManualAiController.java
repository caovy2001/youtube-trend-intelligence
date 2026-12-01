package com.example.youtubetrend.common.exception;

import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/ai/manual")
public class ManualAiController {
    @PostMapping("/{taskId}")
    public void submit(@PathVariable String taskId, @RequestBody ManualAnswer request) {
        ManualAiSupport.complete(taskId, request.response());
    }
    public record ManualAnswer(String response) {}
}
