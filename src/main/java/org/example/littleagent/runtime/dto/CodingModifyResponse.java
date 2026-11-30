package org.example.littleagent.runtime.dto;

import java.util.Map;

/**
 * Coding Agent 修改代码的返回结果。
 */
public class CodingModifyResponse {

    private final boolean success;
    private final String message;
    private final String sessionId;
    private final String question;
    private final String modifiedPath;
    private final String generatedContent;
    private final Map<String, Object> writeResult;

    public CodingModifyResponse(
            boolean success,
            String message,
            String sessionId,
            String question,
            String modifiedPath,
            String generatedContent,
            Map<String, Object> writeResult
    ) {
        this.success = success;
        this.message = message;
        this.sessionId = sessionId;
        this.question = question;
        this.modifiedPath = modifiedPath;
        this.generatedContent = generatedContent;
        this.writeResult = writeResult;
    }

    public boolean isSuccess() {
        return success;
    }

    public String getMessage() {
        return message;
    }

    public String getSessionId() {
        return sessionId;
    }

    public String getQuestion() {
        return question;
    }

    public String getModifiedPath() {
        return modifiedPath;
    }

    public String getGeneratedContent() {
        return generatedContent;
    }

    public Map<String, Object> getWriteResult() {
        return writeResult;
    }
}
