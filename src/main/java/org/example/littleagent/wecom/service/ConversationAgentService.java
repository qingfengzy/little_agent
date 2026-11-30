package org.example.littleagent.wecom.service;

import org.example.littleagent.runtime.llm.LlmExecutor;
import org.example.littleagent.wecom.attachment.AttachmentProcessingResult;
import org.example.littleagent.wecom.attachment.AttachmentPromptFormatter;
import org.example.littleagent.wecom.business.BusinessQueryService;
import org.example.littleagent.wecom.mail.MailCommand;
import org.example.littleagent.wecom.mail.MailCommandParser;
import org.example.littleagent.wecom.mail.MailDeliveryService;
import org.example.littleagent.wecom.mail.MailSendResult;
import org.example.littleagent.wecom.reminder.MeetingReminderService;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import org.springframework.util.StringUtils;

@Service
public class ConversationAgentService {

    private static final Logger log = LoggerFactory.getLogger(ConversationAgentService.class);

    private static final String SYSTEM_PROMPT = """
            你是一个在企业微信里工作的技术助理。

            回答方式：
            - 用简体中文直接说结论，不要寒暄，不要复述我的问题。
            - 结论在前、理由在后；理由不重要时只说结论。
            - 需要动手时给有序步骤，需要代码时给最小可用的片段。
            - 信息不足就直接指出缺什么，不要猜；不确定就说不确定。
            - 不要编造文件、接口、日志、数据库结果或执行结果。
            - 能给建议就直接给建议，不要把决定原样丢回给我。
            - 篇幅尽量短，长段落没人看。
            """;

    private final LlmExecutor llmExecutor;
    private final AttachmentPromptFormatter attachmentPromptFormatter;
    private final BusinessQueryService businessQueryService;
    private final MailCommandParser mailCommandParser;
    private final MailDeliveryService mailDeliveryService;
    private final MeetingReminderService meetingReminderService;

    public ConversationAgentService(
            LlmExecutor llmExecutor,
            AttachmentPromptFormatter attachmentPromptFormatter,
            BusinessQueryService businessQueryService,
            MailCommandParser mailCommandParser,
            MailDeliveryService mailDeliveryService,
            MeetingReminderService meetingReminderService
    ) {
        this.llmExecutor = llmExecutor;
        this.attachmentPromptFormatter = attachmentPromptFormatter;
        this.businessQueryService = businessQueryService;
        this.mailCommandParser = mailCommandParser;
        this.mailDeliveryService = mailDeliveryService;
        this.meetingReminderService = meetingReminderService;
    }

    public String chat(String userId, String conversationId, String message) {
        return chatInternal(userId, conversationId, message, null);
    }

    public String chatWithAttachments(
            String userId,
            String conversationId,
            String message,
            AttachmentProcessingResult attachmentResult
    ) {
        return chatInternal(userId, conversationId, message, attachmentResult);
    }

    private String chatInternal(
            String userId,
            String conversationId,
            String message,
            AttachmentProcessingResult attachmentResult
    ) {
        if (!StringUtils.hasText(message)) {
            return AgentService.FALLBACK_MESSAGE;
        }

        try {
            String businessReply = businessQueryService.handleBusinessQuery(message).orElse(null);
            if (businessReply != null) {
                return businessReply;
            }
            MailCommand mailCommand = mailCommandParser.parse(message).orElse(null);
            if (mailCommand != null) {
                MailSendResult result = mailDeliveryService.send(mailCommand, attachmentResult);
                return result.message();
            }
            if (mailCommandParser.needsMailDetails(message)) {
                return "要发邮件的话，请给我完整收件人邮箱（例如 name@example.com）和邮件正文。";
            }
            String reminderReply = meetingReminderService.handleReminderCommand(userId, conversationId, message)
                    .orElse(null);
            if (reminderReply != null) {
                return reminderReply;
            }

            String promptMessage = attachmentPromptFormatter.appendAttachmentContext(message, attachmentResult);
            String answer = llmExecutor.ask(buildPrompt(promptMessage));
            if (!StringUtils.hasText(answer)) {
                return AgentService.FALLBACK_MESSAGE;
            }
            return answer.trim();
        } catch (Exception ex) {
            log.error("conversation agent chat failed, userId={}, conversationId={}", userId, conversationId, ex);
            return AgentService.FALLBACK_MESSAGE;
        }
    }

    private String buildPrompt(String message) {
        return SYSTEM_PROMPT
                + System.lineSeparator()
                + "用户消息：" + message + System.lineSeparator()
                + System.lineSeparator()
                + "直接输出回复内容，不要加“以下是回答”这类前缀。";
    }
}
