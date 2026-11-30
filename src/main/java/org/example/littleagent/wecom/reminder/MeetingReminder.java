package org.example.littleagent.wecom.reminder;

import java.time.LocalDateTime;

public class MeetingReminder {

    private String id;
    private String userId;
    private String conversationId;
    private String title;
    private String sourceMessage;
    private LocalDateTime meetingTime;
    private LocalDateTime remindAt;
    private int remindMinutes;
    private boolean delivered;
    private LocalDateTime createdAt;
    private LocalDateTime deliveredAt;

    public MeetingReminder() {
    }

    public MeetingReminder(
            String id,
            String userId,
            String conversationId,
            String title,
            String sourceMessage,
            LocalDateTime meetingTime,
            LocalDateTime remindAt,
            int remindMinutes,
            boolean delivered,
            LocalDateTime createdAt,
            LocalDateTime deliveredAt
    ) {
        this.id = id;
        this.userId = userId;
        this.conversationId = conversationId;
        this.title = title;
        this.sourceMessage = sourceMessage;
        this.meetingTime = meetingTime;
        this.remindAt = remindAt;
        this.remindMinutes = remindMinutes;
        this.delivered = delivered;
        this.createdAt = createdAt;
        this.deliveredAt = deliveredAt;
    }

    public String getId() {
        return id;
    }

    public void setId(String id) {
        this.id = id;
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

    public String getTitle() {
        return title;
    }

    public void setTitle(String title) {
        this.title = title;
    }

    public String getSourceMessage() {
        return sourceMessage;
    }

    public void setSourceMessage(String sourceMessage) {
        this.sourceMessage = sourceMessage;
    }

    public LocalDateTime getMeetingTime() {
        return meetingTime;
    }

    public void setMeetingTime(LocalDateTime meetingTime) {
        this.meetingTime = meetingTime;
    }

    public LocalDateTime getRemindAt() {
        return remindAt;
    }

    public void setRemindAt(LocalDateTime remindAt) {
        this.remindAt = remindAt;
    }

    public int getRemindMinutes() {
        return remindMinutes;
    }

    public void setRemindMinutes(int remindMinutes) {
        this.remindMinutes = remindMinutes;
    }

    public boolean isDelivered() {
        return delivered;
    }

    public void setDelivered(boolean delivered) {
        this.delivered = delivered;
    }

    public LocalDateTime getCreatedAt() {
        return createdAt;
    }

    public void setCreatedAt(LocalDateTime createdAt) {
        this.createdAt = createdAt;
    }

    public LocalDateTime getDeliveredAt() {
        return deliveredAt;
    }

    public void setDeliveredAt(LocalDateTime deliveredAt) {
        this.deliveredAt = deliveredAt;
    }
}
