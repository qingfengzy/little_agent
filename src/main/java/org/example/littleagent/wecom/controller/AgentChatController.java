package org.example.littleagent.wecom.controller;

import org.example.littleagent.wecom.attachment.AttachmentProcessingResult;
import org.example.littleagent.wecom.attachment.AttachmentService;
import org.example.littleagent.wecom.dto.AgentChatRequest;
import org.example.littleagent.wecom.dto.AgentChatResponse;
import org.example.littleagent.wecom.service.AgentService;
import org.example.littleagent.wecom.service.ConversationAgentService;
import org.springframework.util.StringUtils;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;

@RestController
@RequestMapping("/agent")
public class AgentChatController {

    private final ConversationAgentService conversationAgentService;
    private final AttachmentService attachmentService;

    public AgentChatController(
            ConversationAgentService conversationAgentService,
            AttachmentService attachmentService
    ) {
        this.conversationAgentService = conversationAgentService;
        this.attachmentService = attachmentService;
    }

    @PostMapping("/chat")
    public AgentChatResponse chat(@RequestBody AgentChatRequest request) {
        String message = request == null ? null : request.getMessage();
        String userId = request == null ? null : request.getUserId();
        String conversationId = request == null ? null : request.getConversationId();
        if (!StringUtils.hasText(message)) {
            return new AgentChatResponse(AgentService.FALLBACK_MESSAGE);
        }

        String answer = conversationAgentService.chat(
                userId,
                conversationId,
                message
        );
        return new AgentChatResponse(answer);
    }

    @PostMapping("/chat-with-attachments")
    public AgentChatResponse chatWithAttachments(
            @RequestParam(value = "userId", required = false) String userId,
            @RequestParam(value = "conversationId", required = false) String conversationId,
            @RequestParam(value = "message", required = false) String message,
            @RequestParam(value = "files", required = false) MultipartFile[] files
    ) {
        boolean hasFiles = files != null && files.length > 0;
        if (!StringUtils.hasText(message) && !hasFiles) {
            return new AgentChatResponse(AgentService.FALLBACK_MESSAGE);
        }

        AttachmentProcessingResult attachmentResult = attachmentService.processAttachments(conversationId, files);
        String answer = conversationAgentService.chatWithAttachments(
                userId,
                conversationId,
                message,
                attachmentResult
        );
        return new AgentChatResponse(answer);
    }
}
