package org.example.littleagent.runtime.dto;

import org.example.littleagent.runtime.session.SessionCheckpoint;

/**
 * Session checkpoint 查询结果。
 */
public class SessionCheckpointResponse {

    private final boolean success;
    private final String message;
    private final String sessionId;
    private final SessionCheckpoint checkpoint;

    public SessionCheckpointResponse(boolean success, String message, String sessionId, SessionCheckpoint checkpoint) {
        this.success = success;
        this.message = message;
        this.sessionId = sessionId;
        this.checkpoint = checkpoint;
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

    public SessionCheckpoint getCheckpoint() {
        return checkpoint;
    }
}
