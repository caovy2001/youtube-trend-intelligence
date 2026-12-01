package com.example.youtubetrend.common.exception;

import org.springframework.http.HttpStatus;
import com.example.youtubetrend.common.exception.ManualAiRequiredException;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.annotation.*;
import java.time.OffsetDateTime;
import java.util.*;

@RestControllerAdvice
public class ApiExceptionHandler {
    @ExceptionHandler(ManualAiRequiredException.class)
    @ResponseStatus(HttpStatus.PRECONDITION_REQUIRED)
    public Map<String, Object> manualAiRequired(ManualAiRequiredException ex) {
        Map<String, Object> result = body(428, "Manual AI Required", ex.getMessage());
        result.put("taskId", ex.getTaskId());
        result.put("prompt", ex.getPrompt());
        result.put("kind", ex.getKind());
        return result;
    }

    @ExceptionHandler(ResourceNotFoundException.class)
    @ResponseStatus(HttpStatus.NOT_FOUND)
    public Map<String, Object> notFound(ResourceNotFoundException ex) {
        return body(404, "Not Found", ex.getMessage());
    }

    @ExceptionHandler(ConflictException.class)
    @ResponseStatus(HttpStatus.CONFLICT)
    public Map<String, Object> conflict(ConflictException ex) {
        return body(409, "Conflict", ex.getMessage());
    }

    @ExceptionHandler(IllegalArgumentException.class)
    @ResponseStatus(HttpStatus.BAD_REQUEST)
    public Map<String, Object> badRequest(IllegalArgumentException ex) {
        return body(400, "Bad Request", ex.getMessage());
    }

    @ExceptionHandler(IllegalStateException.class)
    @ResponseStatus(HttpStatus.SERVICE_UNAVAILABLE)
    public Map<String, Object> unavailable(IllegalStateException ex) {
        return body(503, "Service Unavailable", ex.getMessage());
    }

    @ExceptionHandler(MethodArgumentNotValidException.class)
    @ResponseStatus(HttpStatus.BAD_REQUEST)
    public Map<String, Object> validation(MethodArgumentNotValidException ex) {
        Map<String, Object> result = body(400, "Bad Request", "Validation failed");
        Map<String, String> fields = new LinkedHashMap<>();
        ex.getBindingResult().getFieldErrors().forEach(e -> fields.put(e.getField(), e.getDefaultMessage()));
        ex.getBindingResult().getGlobalErrors().forEach(e -> fields.put(e.getObjectName(), e.getDefaultMessage()));
        result.put("fields", fields);
        return result;
    }

    private Map<String, Object> body(int status, String error, String message) {
        Map<String, Object> result = new LinkedHashMap<>();
        result.put("timestamp", OffsetDateTime.now());
        result.put("status", status);
        result.put("error", error);
        result.put("message", message);
        return result;
    }
}
