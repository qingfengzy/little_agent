package org.example.littleagent.wecom.dto;

public class AgentChatRequest {

    private String userId;
    private String conversationId;
    private String message;

    public AgentChatRequest() {
    }

    public AgentChatRequest(String userId, String conversationId, String message) {
        this.userId = userId;
        this.conversationId = conversationId;
        this.message = message;
    }

    public String getUserId() {
        return userId;
    }

    public void setUserId(String userId) {
        this.userId = userId;
    }

    public String getConversationId() {
        return conversationId;
    }

    public void setConversationId(String conversationId) {
        this.conversationId = conversationId;
    }

    public String getMessage() {
        return message;
    }

    public void setMessage(String message) {
        this.message = message;
    }
}
