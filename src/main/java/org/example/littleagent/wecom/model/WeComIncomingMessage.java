package org.example.littleagent.wecom.model;

public class WeComIncomingMessage {

    private final String requestId;
    private final String messageId;
    private final String userId;
    private final String conversationId;
    private final String content;
    private final String msgType;
    private final String mediaUrl;
    private final String mediaAesKey;
    private final String fileName;

    public WeComIncomingMessage(
            String requestId,
            String messageId,
            String userId,
            String conversationId,
            String content,
            String msgType,
            String mediaUrl,
            String mediaAesKey,
            String fileName
    ) {
        this.requestId = requestId;
        this.messageId = messageId;
        this.userId = userId;
        this.conversationId = conversationId;
        this.content = content;
        this.msgType = msgType;
        this.mediaUrl = mediaUrl;
        this.mediaAesKey = mediaAesKey;
        this.fileName = fileName;
    }

    public String getRequestId() {
        return requestId;
    }

    public String getMessageId() {
        return messageId;
    }

    public String getUserId() {
        return userId;
    }

    public String getConversationId() {
        return conversationId;
    }

    public String getContent() {
        return content;
    }

    public String getMsgType() {
        return msgType;
    }

    public String getMediaUrl() {
        return mediaUrl;
    }

    public String getMediaAesKey() {
        return mediaAesKey;
    }

    public String getFileName() {
        return fileName;
    }
}
