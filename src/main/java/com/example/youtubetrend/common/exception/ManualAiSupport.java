package com.example.youtubetrend.common.exception;

import jakarta.servlet.http.HttpServletRequest;
import org.springframework.web.context.request.RequestContextHolder;
import org.springframework.web.context.request.ServletRequestAttributes;
import javax.imageio.ImageIO;
import java.io.ByteArrayInputStream;
import java.time.Instant;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

public final class ManualAiSupport {
    private record Task(String prompt, String response, byte[] image, String kind, Instant expiresAt) {}
    private static final ConcurrentHashMap<String, Task> TASKS = new ConcurrentHashMap<>();
    private static final int MAX_IMAGE_BYTES = 15 * 1024 * 1024;
    private ManualAiSupport() {}

    public static String responseOrRequest(String prompt) {
        String id = taskId();
        Task task = id == null ? null : requireTask(id);
        if (task != null && "TEXT".equals(task.kind()) && task.response() != null) {
            TASKS.remove(id);
            return task.response();
        }
        throw createTask(prompt, "TEXT");
    }

    public static byte[] imageOrRequest(String prompt) {
        String id = taskId();
        Task task = id == null ? null : requireTask(id);
        if (task != null && "IMAGE".equals(task.kind()) && task.image() != null) {
            TASKS.remove(id);
            return task.image();
        }
        throw createTask(prompt, "IMAGE");
    }

    public static void complete(String id, String response) {
        Task task = requireTask(id);
        if (!"TEXT".equals(task.kind())) throw new IllegalArgumentException("This task requires an image upload");
        if (response == null || response.isBlank()) throw new IllegalArgumentException("ChatGPT response is required");
        TASKS.put(id, new Task(task.prompt(), response, null, task.kind(), task.expiresAt()));
    }

    public static void completeImage(String id, byte[] bytes) {
        Task task = requireTask(id);
        if (!"IMAGE".equals(task.kind())) throw new IllegalArgumentException("This task requires a text response");
        if (bytes == null || bytes.length < 8 || bytes.length > MAX_IMAGE_BYTES)
            throw new IllegalArgumentException("Upload a valid PNG image smaller than 15 MB");
        byte[] pngSignature = {(byte) 0x89, 0x50, 0x4E, 0x47, 0x0D, 0x0A, 0x1A, 0x0A};
        for (int i = 0; i < pngSignature.length; i++) {
            if (bytes[i] != pngSignature[i]) {
                throw new IllegalArgumentException("Uploaded image must be a PNG file");
            }
        }
        try {
            if (ImageIO.read(new ByteArrayInputStream(bytes)) == null)
                throw new IllegalArgumentException("The uploaded file is not a valid image");
        } catch (IllegalArgumentException ex) { throw ex; }
        catch (Exception ex) { throw new IllegalArgumentException("Could not read the uploaded image", ex); }
        TASKS.put(id, new Task(task.prompt(), null, bytes, task.kind(), task.expiresAt()));
    }

    private static Task requireTask(String id) {
        Task task = TASKS.get(id);
        if (task == null || !task.expiresAt().isAfter(Instant.now())) {
            TASKS.remove(id);
            throw new IllegalArgumentException("Manual AI task expired. Start the operation again.");
        }
        return task;
    }

    private static ManualAiRequiredException createTask(String prompt, String kind) {
        String id = UUID.randomUUID().toString();
        TASKS.put(id, new Task(prompt, null, null, kind, Instant.now().plusSeconds(1800)));
        TASKS.entrySet().removeIf(entry -> entry.getValue().expiresAt().isBefore(Instant.now()));
        return new ManualAiRequiredException(id, prompt, kind);
    }

    private static String taskId() {
        var attributes = RequestContextHolder.getRequestAttributes();
        HttpServletRequest request = attributes instanceof ServletRequestAttributes servlet ? servlet.getRequest() : null;
        String id = request == null ? null : request.getHeader("X-Manual-AI-Task");
        return id == null || id.isBlank() ? null : id;
    }
}
