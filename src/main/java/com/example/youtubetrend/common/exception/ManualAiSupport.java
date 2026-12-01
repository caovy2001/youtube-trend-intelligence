package com.example.youtubetrend.common.exception;

import jakarta.servlet.http.HttpServletRequest;
import org.springframework.web.context.request.RequestContextHolder;
import org.springframework.web.context.request.ServletRequestAttributes;

import java.time.Instant;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

public final class ManualAiSupport {
    private record Task(String prompt, String response, Instant expiresAt) {}
    private static final ConcurrentHashMap<String, Task> TASKS = new ConcurrentHashMap<>();
    private ManualAiSupport() {}

    public static String responseOrRequest(String prompt) {
        HttpServletRequest request = currentRequest();
        String taskId = request == null ? null : request.getHeader("X-Manual-AI-Task");
        if (taskId != null && !taskId.isBlank()) {
            Task task = TASKS.get(taskId);
            if (task != null && task.expiresAt().isAfter(Instant.now()) && task.response() != null) {
                TASKS.remove(taskId);
                return task.response();
            }
        }
        String id = UUID.randomUUID().toString();
        TASKS.put(id, new Task(prompt, null, Instant.now().plusSeconds(1800)));
        TASKS.entrySet().removeIf(entry -> entry.getValue().expiresAt().isBefore(Instant.now()));
        throw new ManualAiRequiredException(id, prompt);
    }

    public static void complete(String taskId, String response) {
        Task task = TASKS.get(taskId);
        if (task == null || !task.expiresAt().isAfter(Instant.now())) {
            TASKS.remove(taskId);
            throw new IllegalArgumentException("Manual AI task expired. Start the operation again.");
        }
        if (response == null || response.isBlank()) throw new IllegalArgumentException("ChatGPT response is required");
        TASKS.put(taskId, new Task(task.prompt(), response, task.expiresAt()));
    }

    private static HttpServletRequest currentRequest() {
        var attributes = RequestContextHolder.getRequestAttributes();
        return attributes instanceof ServletRequestAttributes servlet ? servlet.getRequest() : null;
    }
}
