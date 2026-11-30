package org.example.littleagent.runtime.dto;

import org.example.littleagent.runtime.plan.CodeChangePlan;

/**
 * Coding Agent 多文件规划结果。
 */
public class CodingPlanResponse {

    private final boolean success;
    private final String message;
    private final String sessionId;
    private final String question;
    private final CodeChangePlan plan;

    public CodingPlanResponse(boolean success, String message, String sessionId, String question, CodeChangePlan plan) {
        this.success = success;
        this.message = message;
        this.sessionId = sessionId;
        this.question = question;
        this.plan = plan;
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

    public CodeChangePlan getPlan() {
        return plan;
    }
}
