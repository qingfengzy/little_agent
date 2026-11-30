package org.example.littleagent.wecom.attachment;

import org.springframework.stereotype.Service;
import org.springframework.util.StringUtils;

import java.time.Duration;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ConcurrentMap;

@Service
public class PendingAttachmentService {

    private static final Duration EXPIRE_AFTER = Duration.ofMinutes(15);
    private static final String DIRECT_CONVERSATION_KEY = "direct-message";

    private final ConcurrentMap<String, PendingAttachments> pendingMap = new ConcurrentHashMap<>();

    public void add(String userId, String conversationId, AttachmentProcessingResult result) {
        if (result == null || result.attachments().isEmpty()) {
            return;
        }
        String key = buildKey(userId, conversationId);
        pendingMap.compute(key, (unused, existing) -> {
            List<AttachmentInfo> merged = new ArrayList<>();
            if (existing != null && !isExpired(existing.updatedAt())) {
                merged.addAll(existing.attachments());
            }
            merged.addAll(result.attachments());
            return new PendingAttachments(List.copyOf(merged), LocalDateTime.now());
        });
    }

    public AttachmentProcessingResult consume(String userId, String conversationId) {
        String key = buildKey(userId, conversationId);
        PendingAttachments pending = pendingMap.remove(key);
        if (pending == null || isExpired(pending.updatedAt())) {
            return new AttachmentProcessingResult(List.of());
        }
        return new AttachmentProcessingResult(pending.attachments());
    }

    public boolean hasPending(String userId, String conversationId) {
        cleanupExpired();
        PendingAttachments pending = pendingMap.get(buildKey(userId, conversationId));
        return pending != null && !pending.attachments().isEmpty();
    }

    public AttachmentProcessingResult awaitConsume(String userId, String conversationId, Duration waitTimeout) {
        Duration timeout = waitTimeout == null || waitTimeout.isNegative() ? Duration.ZERO : waitTimeout;
        LocalDateTime deadline = LocalDateTime.now().plus(timeout);
        AttachmentProcessingResult result = consume(userId, conversationId);
        while (result.attachments().isEmpty() && LocalDateTime.now().isBefore(deadline)) {
            try {
                Thread.sleep(200L);
            } catch (InterruptedException exception) {
                Thread.currentThread().interrupt();
                return result;
            }
            result = consume(userId, conversationId);
        }
        return result;
    }

    private void cleanupExpired() {
        pendingMap.entrySet().removeIf(entry -> isExpired(entry.getValue().updatedAt()));
    }

    private boolean isExpired(LocalDateTime updatedAt) {
        return updatedAt == null || updatedAt.plus(EXPIRE_AFTER).isBefore(LocalDateTime.now());
    }

    private String buildKey(String userId, String conversationId) {
        String safeUserId = StringUtils.hasText(userId) ? userId : "unknown-user";
        String safeConversationId = StringUtils.hasText(conversationId) ? conversationId : DIRECT_CONVERSATION_KEY;
        return safeUserId + "::" + safeConversationId;
    }

    private record PendingAttachments(List<AttachmentInfo> attachments, LocalDateTime updatedAt) {
        private PendingAttachments {
            Objects.requireNonNull(attachments, "attachments 不能为空");
        }
    }
}
