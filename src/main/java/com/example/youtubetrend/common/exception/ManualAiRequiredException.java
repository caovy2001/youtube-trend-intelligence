package com.example.youtubetrend.common.exception;

public class ManualAiRequiredException extends IllegalStateException {
    private final String taskId;
    private final String prompt;
    private final String kind;
    public ManualAiRequiredException(String taskId, String prompt) { this(taskId, prompt, "TEXT"); }
    public ManualAiRequiredException(String taskId, String prompt, String kind) {
        super("Manual ChatGPT response is required");
        this.taskId = taskId; this.prompt = prompt; this.kind = kind;
    }
    public String getTaskId() { return taskId; }
    public String getPrompt() { return prompt; }
    public String getKind() { return kind; }
}
