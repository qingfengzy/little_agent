package org.example.littleagent.runtime.dto;

import java.util.Map;

/**
 * Coding Agent 对外返回结果。
 */
public class CodingAgentResponse {

    private final boolean success;
    private final String message;
    private final String sessionId;
    private final String question;
    private final String answer;
    private final Map<String, Object> searchResult;
    private final Map<String, Object> fileContent;

    public CodingAgentResponse(
            boolean success,
            String message,
            String sessionId,
            String question,
            String answer,
            Map<String, Object> searchResult,
            Map<String, Object> fileContent
    ) {
        this.success = success;
        this.message = message;
        this.sessionId = sessionId;
        this.question = question;
        this.answer = answer;
        this.searchResult = searchResult;
        this.fileContent = fileContent;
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

    public String getAnswer() {
        return answer;
    }

    public Map<String, Object> getSearchResult() {
        return searchResult;
    }

    public Map<String, Object> getFileContent() {
        return fileContent;
    }
}
