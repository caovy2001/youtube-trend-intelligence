package com.example.youtubetrend.common.exception;

public class ManualAiRequiredException extends IllegalStateException {
    private final String taskId;
    private final String prompt;
    public ManualAiRequiredException(String taskId, String prompt) {
        super("Manual ChatGPT response is required");
        this.taskId = taskId; this.prompt = prompt;
    }
    public String getTaskId() { return taskId; }
    public String getPrompt() { return prompt; }
}
