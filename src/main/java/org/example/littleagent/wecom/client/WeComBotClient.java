package org.example.littleagent.wecom.client;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.node.ObjectNode;
import jakarta.annotation.PreDestroy;
import org.example.littleagent.wecom.attachment.AttachmentProcessingResult;
import org.example.littleagent.wecom.attachment.AttachmentService;
import org.example.littleagent.wecom.attachment.PendingAttachmentService;
import org.example.littleagent.wecom.attachment.WeComFileCrypto;
import org.example.littleagent.wecom.config.WeComBotProperties;
import org.example.littleagent.wecom.model.WeComIncomingMessage;
import org.example.littleagent.wecom.service.AgentService;
import org.example.littleagent.wecom.service.ConversationAgentService;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.context.annotation.Lazy;
import org.springframework.context.SmartLifecycle;
import org.springframework.core.task.TaskExecutor;
import org.springframework.stereotype.Component;
import org.springframework.util.StringUtils;

import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpHeaders;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.net.http.WebSocket;
import java.time.Duration;
import java.util.Locale;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.CompletionStage;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ConcurrentLinkedQueue;
import java.util.concurrent.ConcurrentMap;
import java.util.concurrent.Executors;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.atomic.AtomicLong;
import java.util.concurrent.atomic.AtomicReference;

@Component
public class WeComBotClient implements SmartLifecycle {

    private static final Logger log = LoggerFactory.getLogger(WeComBotClient.class);

    private static final URI DEFAULT_GATEWAY_URI = URI.create("wss://openws.work.weixin.qq.com");
    private static final Duration CONNECT_TIMEOUT = Duration.ofSeconds(15);
    private static final Duration ATTACHMENT_WAIT_TIMEOUT = Duration.ofSeconds(3);
    private static final long HEARTBEAT_INTERVAL_SECONDS = 30L;
    private static final long INITIAL_RECONNECT_DELAY_SECONDS = 2L;
    private static final long MAX_RECONNECT_DELAY_SECONDS = 60L;
    private static final int DEDUP_CACHE_LIMIT = 10_000;
    private static final int DEDUP_EVICT_TO = 5_000;

    private final WeComBotProperties properties;
    private final ConversationAgentService conversationAgentService;
    private final AttachmentService attachmentService;
    private final PendingAttachmentService pendingAttachmentService;
    private final ObjectMapper objectMapper;
    private final TaskExecutor taskExecutor;
    private final HttpClient httpClient;
    private final ScheduledExecutorService scheduler;
    private final ConcurrentMap<String, Boolean> processedMessageIds = new ConcurrentHashMap<>();
    private final ConcurrentLinkedQueue<String> processedOrder = new ConcurrentLinkedQueue<>();
    private final AtomicBoolean running = new AtomicBoolean(false);
    private final AtomicBoolean connectInProgress = new AtomicBoolean(false);
    private final AtomicBoolean reconnectScheduled = new AtomicBoolean(false);
    private final AtomicLong reconnectDelaySeconds = new AtomicLong(INITIAL_RECONNECT_DELAY_SECONDS);
    private final AtomicReference<CompletableFuture<Void>> sendChain =
            new AtomicReference<>(CompletableFuture.completedFuture(null));

    private volatile WebSocket webSocket;
    private volatile boolean heartbeatStarted;

    public WeComBotClient(
            WeComBotProperties properties,
            @Lazy ConversationAgentService conversationAgentService,
            AttachmentService attachmentService,
            PendingAttachmentService pendingAttachmentService,
            ObjectMapper objectMapper,
            @Qualifier("weComBotTaskExecutor") TaskExecutor taskExecutor
    ) {
        this.properties = properties;
        this.conversationAgentService = conversationAgentService;
        this.attachmentService = attachmentService;
        this.pendingAttachmentService = pendingAttachmentService;
        this.objectMapper = objectMapper;
        this.taskExecutor = taskExecutor;
        this.httpClient = HttpClient.newBuilder()
                .connectTimeout(CONNECT_TIMEOUT)
                .build();
        this.scheduler = Executors.newSingleThreadScheduledExecutor(runnable -> {
            Thread thread = new Thread(runnable);
            thread.setName("wecom-bot-scheduler");
            thread.setDaemon(true);
            return thread;
        });
    }

    @Override
    public void start() {
        if (!properties.isEnabled()) {
            log.info("wecom bot long connection is disabled");
            return;
        }
        if (!hasCredentials()) {
            log.warn("wecom bot credentials are missing, skip websocket startup");
            return;
        }
        if (!running.compareAndSet(false, true)) {
            return;
        }
        ensureHeartbeatTask();
        connectAsync();
    }

    @Override
    public void stop() {
        running.set(false);
        WebSocket socket = this.webSocket;
        this.webSocket = null;
        sendChain.set(CompletableFuture.completedFuture(null));
        if (socket != null) {
            socket.sendClose(WebSocket.NORMAL_CLOSURE, "application shutdown")
                    .exceptionally(ex -> {
                        log.debug("failed to close wecom websocket cleanly", ex);
                        return null;
                    });
        }
    }

    @Override
    public void stop(Runnable callback) {
        stop();
        callback.run();
    }

    @Override
    public boolean isRunning() {
        return running.get();
    }

    @Override
    public boolean isAutoStartup() {
        return true;
    }

    @Override
    public int getPhase() {
        return 0;
    }

    @PreDestroy
    public void destroy() {
        stop();
        scheduler.shutdownNow();
    }

    private void ensureHeartbeatTask() {
        if (heartbeatStarted) {
            return;
        }
        synchronized (this) {
            if (heartbeatStarted) {
                return;
            }
            scheduler.scheduleWithFixedDelay(
                    this::sendHeartbeatIfConnected,
                    HEARTBEAT_INTERVAL_SECONDS,
                    HEARTBEAT_INTERVAL_SECONDS,
                    TimeUnit.SECONDS
            );
            heartbeatStarted = true;
        }
    }

    private void connectAsync() {
        if (!running.get()) {
            return;
        }
        if (!connectInProgress.compareAndSet(false, true)) {
            return;
        }

        log.info("connecting to wecom long connection gateway, uri={}", DEFAULT_GATEWAY_URI);
        httpClient.newWebSocketBuilder()
                .connectTimeout(CONNECT_TIMEOUT)
                .buildAsync(DEFAULT_GATEWAY_URI, new WeComListener())
                .whenComplete((socket, error) -> {
                    connectInProgress.set(false);
                    if (error != null) {
                        log.error("failed to connect wecom websocket", error);
                        scheduleReconnect();
                        return;
                    }
                    this.webSocket = socket;
                    this.reconnectDelaySeconds.set(INITIAL_RECONNECT_DELAY_SECONDS);
                    this.reconnectScheduled.set(false);
                    this.sendChain.set(CompletableFuture.completedFuture(null));
                });
    }

    private void sendSubscribeFrame(WebSocket socket) {
        ObjectNode frame = objectMapper.createObjectNode();
        frame.put("cmd", "aibot_subscribe");

        ObjectNode body = frame.putObject("body");
        body.put("bot_id", properties.getBotId());
        body.put("secret", properties.getSecret());

        // TODO Replace this frame builder with the official WeCom SDK subscribe call once the SDK is wired in.
        sendFrame(socket, frame, "subscribe");
    }

    private void sendHeartbeatIfConnected() {
        if (!running.get() || webSocket == null) {
            return;
        }
        ObjectNode frame = objectMapper.createObjectNode();
        frame.put("cmd", "ping");

        // TODO Confirm whether the official SDK prefers an application-level ping frame or websocket ping.
        sendFrame(frame, "heartbeat");
    }

    private void handleIncomingPayload(String payload) {
        try {
            JsonNode frame = objectMapper.readTree(payload);
            String cmd = textOf(frame, "cmd");

            if ("aibot_msg_callback".equals(cmd)) {
                handleMessageCallback(frame);
                return;
            }
            if ("aibot_event_callback".equals(cmd)) {
                log.info("received wecom event callback, payload={}", payload);
                return;
            }
            if ("pong".equalsIgnoreCase(cmd) || "ping".equalsIgnoreCase(cmd)) {
                log.debug("received wecom heartbeat ack, cmd={}", cmd);
                return;
            }
            if (StringUtils.hasText(cmd) && cmd.contains("subscribe")) {
                log.info("received wecom subscribe response, payload={}", payload);
                return;
            }

            log.info("received unhandled wecom frame, payload={}", payload);
        } catch (Exception ex) {
            log.error("failed to parse wecom frame, payload={}", payload, ex);
        }
    }

    private void handleMessageCallback(JsonNode frame) {
        WeComIncomingMessage message = extractMessage(frame);
        if (message == null) {
            log.warn("skip message because required fields are missing, frame={}", frame);
            return;
        }

        String dedupKey = StringUtils.hasText(message.getMessageId())
                ? message.getMessageId()
                : message.getRequestId();
        if (markDuplicate(dedupKey)) {
            log.info("skip duplicate wecom message, dedupKey={}", dedupKey);
            return;
        }

        String msgType = defaultValue(message.getMsgType(), "unknown").toLowerCase(Locale.ROOT);
        if (isSupportedAttachmentType(msgType)) {
            log.info("received wecom attachment message, messageId={}, requestId={}, userId={}, conversationId={}, msgType={}",
                    message.getMessageId(),
                    message.getRequestId(),
                    message.getUserId(),
                    message.getConversationId(),
                    msgType);
            taskExecutor.execute(() -> processAttachmentMessage(message));
            return;
        }
        if ("text".equalsIgnoreCase(msgType)) {
            log.info("received wecom text message, messageId={}, requestId={}, userId={}, conversationId={}, content={}",
                    message.getMessageId(),
                    message.getRequestId(),
                    message.getUserId(),
                    message.getConversationId(),
                    truncateForLog(message.getContent()));
            taskExecutor.execute(() -> processMessage(message));
            return;
        }

        log.info("skip unsupported wecom msgType={}, messageId={}",
                message.getMsgType(), message.getMessageId());
    }

    private void processMessage(WeComIncomingMessage message) {
        try {
            String userId = defaultValue(message.getUserId(), "unknown-user");
            String attachmentScope = resolveAttachmentScope(message);
            String conversationId = resolveConversationId(message);
            AttachmentProcessingResult pendingAttachments = consumePendingAttachments(userId, attachmentScope, message);
            log.info("processing wecom text message with pending attachments, messageId={}, userId={}, attachmentScope={}, attachmentCount={}",
                    message.getMessageId(),
                    userId,
                    attachmentScope,
                    pendingAttachments.attachments().size());
            String answer;
            if (pendingAttachments.attachments().isEmpty()) {
                answer = conversationAgentService.chat(
                        userId,
                        conversationId,
                        defaultValue(message.getContent(), "")
                );
            } else {
                answer = conversationAgentService.chatWithAttachments(
                        userId,
                        conversationId,
                        defaultValue(message.getContent(), ""),
                        pendingAttachments
                );
            }
            sendReply(message, answer);
        } catch (Exception ex) {
            log.error("failed to process wecom message, messageId={}", message.getMessageId(), ex);
            sendReply(message, AgentService.FALLBACK_MESSAGE);
        }
    }

    private void processAttachmentMessage(WeComIncomingMessage message) {
        try {
            String userId = defaultValue(message.getUserId(), "unknown-user");
            String attachmentScope = resolveAttachmentScope(message);
            AttachmentProcessingResult attachmentResult = downloadAttachment(message);
            pendingAttachmentService.add(
                    userId,
                    attachmentScope,
                    attachmentResult
            );
            log.info("cached wecom attachments, messageId={}, userId={}, attachmentScope={}, attachmentCount={}",
                    message.getMessageId(),
                    userId,
                    attachmentScope,
                    attachmentResult.attachments().size());
            sendReply(message, buildAttachmentReceivedMessage(attachmentResult));
        } catch (Exception ex) {
            log.error("failed to process wecom attachment message, messageId={}", message.getMessageId(), ex);
            sendReply(message, "文件我收到了，但下载或解析失败了。你可以重新发送一次，或者直接告诉我你想怎么处理这个文件。");
        }
    }

    private void sendReply(WeComIncomingMessage message, String answer) {
        if (!StringUtils.hasText(answer)) {
            answer = AgentService.FALLBACK_MESSAGE;
        }

        ObjectNode frame;
        if (StringUtils.hasText(message.getRequestId())) {
            frame = buildRespondFrame(message, answer);
        } else if (StringUtils.hasText(message.getConversationId())) {
            frame = buildSendFrame(message, answer);
        } else {
            log.warn("skip reply because requestId and conversationId are both missing, messageId={}",
                    message.getMessageId());
            return;
        }

        sendFrame(frame, "reply messageId=" + message.getMessageId());
    }

    public boolean sendTextToConversation(String conversationId, String answer) {
        if (!StringUtils.hasText(conversationId)) {
            log.warn("skip proactive wecom message because conversationId is blank");
            return false;
        }
        if (this.webSocket == null) {
            log.warn("skip proactive wecom message because websocket is not connected, conversationId={}", conversationId);
            return false;
        }

        WeComIncomingMessage message = new WeComIncomingMessage(
                null,
                "scheduled-" + System.currentTimeMillis(),
                null,
                conversationId,
                null,
                "text",
                null,
                null,
                null
        );
        sendFrame(buildSendFrame(message, answer), "scheduled reminder conversationId=" + conversationId);
        return true;
    }

    private ObjectNode buildRespondFrame(WeComIncomingMessage message, String answer) {
        ObjectNode frame = objectMapper.createObjectNode();
        frame.put("cmd", "aibot_respond_msg");
        frame.putObject("headers").put("req_id", message.getRequestId());

        ObjectNode body = frame.putObject("body");
        body.put("msgtype", "markdown");
        body.putObject("markdown").put("content", normalizeReplyContent(answer));

        // TODO Verify against the official WeCom SDK whether passive reply should switch to stream in this scenario.
        return frame;
    }

    private ObjectNode buildSendFrame(WeComIncomingMessage message, String answer) {
        ObjectNode frame = objectMapper.createObjectNode();
        frame.put("cmd", "aibot_send_msg");

        ObjectNode body = frame.putObject("body");
        body.put("chatid", message.getConversationId());
        body.put("msgtype", "markdown");
        body.putObject("markdown").put("content", normalizeReplyContent(answer));

        // TODO Verify this proactive send frame with the official WeCom SDK if reply-mode req_id is unavailable.
        return frame;
    }

    private void sendFrame(ObjectNode frame, String purpose) {
        sendFrame(this.webSocket, frame, purpose);
    }

    private void sendFrame(WebSocket socket, ObjectNode frame, String purpose) {
        if (socket == null) {
            log.warn("skip wecom frame send because websocket is not connected, purpose={}", purpose);
            return;
        }

        String payload;
        try {
            payload = objectMapper.writeValueAsString(frame);
        } catch (Exception ex) {
            log.error("failed to serialize wecom frame, purpose={}", purpose, ex);
            return;
        }

        CompletableFuture<Void> next = sendChain.updateAndGet(previous ->
                previous.exceptionally(ex -> null)
                        .thenCompose(unused -> socket.sendText(payload, true))
                        .thenAccept(ignored -> logSendSuccess(purpose))
                        .exceptionally(ex -> {
                            log.error("failed to send wecom frame, purpose={}, payload={}", purpose, payload, ex);
                            scheduleReconnect();
                            return null;
                        })
        );

        next.exceptionally(ex -> null);
    }

    private boolean markDuplicate(String dedupKey) {
        if (!StringUtils.hasText(dedupKey)) {
            return false;
        }
        Boolean previous = processedMessageIds.putIfAbsent(dedupKey, Boolean.TRUE);
        if (previous != null) {
            return true;
        }
        processedOrder.offer(dedupKey);
        trimDedupCache();
        return false;
    }

    private void trimDedupCache() {
        if (processedMessageIds.size() <= DEDUP_CACHE_LIMIT) {
            return;
        }
        while (processedMessageIds.size() > DEDUP_EVICT_TO) {
            String oldestKey = processedOrder.poll();
            if (oldestKey == null) {
                return;
            }
            processedMessageIds.remove(oldestKey);
        }
    }

    private void scheduleReconnect() {
        if (!running.get()) {
            return;
        }
        if (!reconnectScheduled.compareAndSet(false, true)) {
            return;
        }

        long delay = reconnectDelaySeconds.getAndUpdate(current ->
                Math.min(current * 2, MAX_RECONNECT_DELAY_SECONDS));
        log.warn("wecom websocket disconnected, schedule reconnect in {} seconds", delay);

        scheduler.schedule(() -> {
            reconnectScheduled.set(false);
            connectAsync();
        }, delay, TimeUnit.SECONDS);
    }

    private WeComIncomingMessage extractMessage(JsonNode frame) {
        JsonNode body = frame.path("body");
        String requestId = textAt(frame, "headers.req_id", "headers.reqId");
        String messageId = textAt(body, "msgid", "messageId", "id");
        String conversationId = textAt(body, "chatid", "chatId", "conversation_id", "conversationId");
        String userId = textAt(body,
                "userid",
                "from.userid",
                "from.userId",
                "sender.userid",
                "sender.userId",
                "from_userid",
                "external_userid");
        String msgType = textAt(body, "msgtype", "messageType");
        String content = textAt(body, "text.content", "content", "message");

        if (!StringUtils.hasText(messageId)
                && !StringUtils.hasText(requestId)
                && !StringUtils.hasText(content)) {
            return null;
        }

        return new WeComIncomingMessage(
                requestId,
                messageId,
                userId,
                conversationId,
                content,
                defaultValue(msgType, "unknown"),
                textAt(body, "file.url", "image.url", "video.url"),
                textAt(body, "file.aeskey", "image.aeskey", "video.aeskey"),
                textAt(body, "file.filename", "file.name", "image.filename", "video.filename")
        );
    }

    private AttachmentProcessingResult downloadAttachment(WeComIncomingMessage message) {
        if (!StringUtils.hasText(message.getMediaUrl())) {
            throw new IllegalStateException("企业微信文件消息缺少下载地址");
        }

        HttpRequest request = HttpRequest.newBuilder(URI.create(message.getMediaUrl()))
                .timeout(Duration.ofSeconds(30))
                .GET()
                .build();
        HttpResponse<byte[]> response;
        try {
            response = httpClient.send(request, HttpResponse.BodyHandlers.ofByteArray());
        } catch (Exception exception) {
            throw new IllegalStateException("下载企业微信附件失败", exception);
        }

        byte[] content = response.body();
        if (StringUtils.hasText(message.getMediaAesKey())) {
            content = WeComFileCrypto.decrypt(content, message.getMediaAesKey());
        }

        String fileName = resolveFilename(message, response.headers());
        String contentType = response.headers().firstValue("Content-Type").orElse(null);
        return attachmentService.processDownloadedAttachment(
                defaultValue(message.getConversationId(), defaultValue(message.getRequestId(), "unknown-conversation")),
                fileName,
                contentType,
                content
        );
    }

    private String buildAttachmentReceivedMessage(AttachmentProcessingResult result) {
        int count = result.attachments().size();
        return "文件已收到，共 " + count + " 个。接下来直接告诉我你想怎么处理，比如：总结这个文件、提取重点、根据这个文件发邮件。";
    }

    private String resolveFilename(WeComIncomingMessage message, HttpHeaders headers) {
        if (StringUtils.hasText(message.getFileName())) {
            return message.getFileName();
        }
        String disposition = headers.firstValue("Content-Disposition").orElse(null);
        if (!StringUtils.hasText(disposition)) {
            return "wecom-file";
        }
        String[] parts = disposition.split(";");
        for (String part : parts) {
            String trimmed = part.trim();
            if (trimmed.startsWith("filename*=")) {
                int index = trimmed.indexOf("''");
                if (index >= 0 && index + 2 < trimmed.length()) {
                    return trimmed.substring(index + 2);
                }
            }
            if (trimmed.startsWith("filename=")) {
                return trimmed.substring("filename=".length()).replace("\"", "");
            }
        }
        return "wecom-file";
    }

    private boolean isSupportedAttachmentType(String msgType) {
        return "file".equalsIgnoreCase(msgType)
                || "image".equalsIgnoreCase(msgType)
                || "video".equalsIgnoreCase(msgType);
    }

    private AttachmentProcessingResult consumePendingAttachments(
            String userId,
            String attachmentScope,
            WeComIncomingMessage message
    ) {
        boolean shouldWait = refersToAttachment(message.getContent());
        if (shouldWait) {
            return pendingAttachmentService.awaitConsume(userId, attachmentScope, ATTACHMENT_WAIT_TIMEOUT);
        }
        return pendingAttachmentService.consume(userId, attachmentScope);
    }

    private String resolveAttachmentScope(WeComIncomingMessage message) {
        return StringUtils.hasText(message.getConversationId()) ? message.getConversationId() : null;
    }

    private String resolveConversationId(WeComIncomingMessage message) {
        return defaultValue(message.getConversationId(), defaultValue(message.getRequestId(), "unknown-conversation"));
    }

    private boolean refersToAttachment(String content) {
        if (!StringUtils.hasText(content)) {
            return false;
        }
        String normalized = content.trim();
        return normalized.contains("这个文件")
                || normalized.contains("这个附件")
                || normalized.contains("附件")
                || normalized.contains("文件");
    }

    private String textAt(JsonNode root, String... paths) {
        for (String path : paths) {
            JsonNode node = getByPath(root, path);
            if (node != null && !node.isMissingNode() && !node.isNull()) {
                String value = node.asText();
                if (StringUtils.hasText(value)) {
                    return value;
                }
            }
        }
        return null;
    }

    private JsonNode getByPath(JsonNode root, String path) {
        JsonNode current = root;
        for (String part : path.split("\\.")) {
            if (current == null) {
                return null;
            }
            current = current.path(part);
        }
        return current;
    }

    private String textOf(JsonNode node, String field) {
        if (node == null) {
            return null;
        }
        JsonNode child = node.path(field);
        if (child.isMissingNode() || child.isNull()) {
            return null;
        }
        return child.asText();
    }

    private boolean hasCredentials() {
        return StringUtils.hasText(properties.getBotId())
                && StringUtils.hasText(properties.getSecret());
    }

    private String truncateForLog(String content) {
        if (!StringUtils.hasText(content)) {
            return content;
        }
        int maxLength = 200;
        return content.length() <= maxLength
                ? content
                : content.substring(0, maxLength) + "...";
    }

    private String defaultValue(String value, String fallback) {
        return StringUtils.hasText(value) ? value : fallback;
    }

    private String normalizeReplyContent(String answer) {
        if (!StringUtils.hasText(answer)) {
            return AgentService.FALLBACK_MESSAGE;
        }
        return answer.replace("\r\n", "\n");
    }

    private void logSendSuccess(String purpose) {
        if ("heartbeat".equals(purpose)) {
            log.debug("wecom frame sent successfully, purpose={}", purpose);
            return;
        }
        log.info("wecom frame sent successfully, purpose={}", purpose);
    }

    private final class WeComListener implements WebSocket.Listener {

        private final StringBuilder buffer = new StringBuilder();

        @Override
        public void onOpen(WebSocket webSocket) {
            log.info("wecom websocket connected");
            WeComBotClient.this.webSocket = webSocket;
            webSocket.request(1);
            sendSubscribeFrame(webSocket);
            WebSocket.Listener.super.onOpen(webSocket);
        }

        @Override
        public CompletionStage<?> onText(WebSocket webSocket, CharSequence data, boolean last) {
            buffer.append(data);
            if (last) {
                String payload = buffer.toString();
                buffer.setLength(0);
                handleIncomingPayload(payload);
            }
            webSocket.request(1);
            return CompletableFuture.completedFuture(null);
        }

        @Override
        public CompletionStage<?> onPing(WebSocket webSocket, java.nio.ByteBuffer message) {
            log.debug("received websocket ping from wecom gateway");
            webSocket.request(1);
            return WebSocket.Listener.super.onPing(webSocket, message);
        }

        @Override
        public CompletionStage<?> onPong(WebSocket webSocket, java.nio.ByteBuffer message) {
            log.debug("received websocket pong from wecom gateway");
            webSocket.request(1);
            return WebSocket.Listener.super.onPong(webSocket, message);
        }

        @Override
        public CompletionStage<?> onClose(WebSocket webSocket, int statusCode, String reason) {
            log.warn("wecom websocket closed, statusCode={}, reason={}", statusCode, reason);
            WeComBotClient.this.webSocket = null;
            scheduleReconnect();
            return CompletableFuture.completedFuture(null);
        }

        @Override
        public void onError(WebSocket webSocket, Throwable error) {
            log.error("wecom websocket error", error);
            WeComBotClient.this.webSocket = null;
            scheduleReconnect();
        }
    }
}
