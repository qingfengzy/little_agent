package org.example.littleagent.wecom.mail;

import jakarta.mail.internet.MimeMessage;
import org.example.littleagent.wecom.attachment.AttachmentInfo;
import org.example.littleagent.wecom.attachment.AttachmentProcessingResult;
import org.example.littleagent.wecom.config.WeComMailProperties;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.mail.MailException;
import org.springframework.mail.SimpleMailMessage;
import org.springframework.mail.javamail.JavaMailSenderImpl;
import org.springframework.mail.javamail.MimeMessageHelper;
import org.springframework.stereotype.Service;
import org.springframework.util.StringUtils;
import org.springframework.web.util.HtmlUtils;

import java.io.File;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Properties;

@Service
public class MailDeliveryService {

    private static final Logger log = LoggerFactory.getLogger(MailDeliveryService.class);

    private final WeComMailProperties properties;
    private final JavaMailSenderImpl mailSender;

    public MailDeliveryService(WeComMailProperties properties) {
        this.properties = properties;
        this.mailSender = buildMailSender(properties);
        logMailConfig(properties);
    }

    public MailSendResult send(MailCommand command) {
        return send(command, null);
    }

    public MailSendResult send(MailCommand command, AttachmentProcessingResult attachmentResult) {
        if (!properties.isConfigured()) {
            return MailSendResult.notConfigured();
        }
        if (command == null || !StringUtils.hasText(command.recipient())) {
            return MailSendResult.failed("缺少收件人邮箱。");
        }
        boolean hasAttachments = attachmentResult != null && !attachmentResult.attachments().isEmpty();
        log.info("preparing wecom mail send, recipient={}, subject={}, hasAttachments={}, attachmentCount={}",
                command.recipient(),
                command.subject(),
                hasAttachments,
                attachmentResult == null ? 0 : attachmentResult.attachments().size());
        if (!StringUtils.hasText(command.content()) && !hasAttachments) {
            return MailSendResult.failed("缺少邮件正文，请告诉我要发什么内容。");
        }

        if (hasAttachments) {
            return sendWithAttachments(command, attachmentResult);
        }

        SimpleMailMessage message = new SimpleMailMessage();
        message.setFrom(properties.resolveFrom());
        message.setTo(command.recipient());
        message.setSubject(command.subject());
        message.setText(command.content());

        try {
            mailSender.send(message);
            return MailSendResult.sent(command.recipient());
        } catch (MailException ex) {
            log.error("failed to send wecom mail, recipient={}", command.recipient(), ex);
            return MailSendResult.failed("邮件发送失败：" + ex.getMessage());
        }
    }

    private MailSendResult sendWithAttachments(MailCommand command, AttachmentProcessingResult attachmentResult) {
        MimeMessage mimeMessage = mailSender.createMimeMessage();
        try {
            MimeMessageHelper helper = new MimeMessageHelper(mimeMessage, true, "UTF-8");
            helper.setFrom(properties.resolveFrom());
            helper.setTo(command.recipient());
            helper.setSubject(command.subject());
            AttachmentBuckets buckets = splitAttachments(attachmentResult);
            boolean hasInlineImages = !buckets.inlineImages().isEmpty();
            helper.setText(resolveMailBody(command, hasInlineImages, buckets.inlineImages().size()), hasInlineImages);

            int attachmentCount = 0;
            int inlineImageCount = 0;
            for (AttachmentInfo attachment : buckets.inlineImages()) {
                if (attachment == null || !StringUtils.hasText(attachment.storedPath())) {
                    log.warn("skip invalid inline image when sending mail, recipient={}, attachment={}",
                            command.recipient(), attachment);
                    continue;
                }
                File file = new File(attachment.storedPath());
                if (!file.exists()) {
                    log.warn("skip missing inline image file when sending mail, path={}", attachment.storedPath());
                    continue;
                }
                String contentId = buildInlineContentId(inlineImageCount);
                helper.addInline(contentId, file);
                inlineImageCount++;
            }

            for (AttachmentInfo attachment : buckets.regularAttachments()) {
                if (attachment == null || !StringUtils.hasText(attachment.storedPath())) {
                    log.warn("skip invalid attachment info when sending mail, recipient={}, attachment={}",
                            command.recipient(), attachment);
                    continue;
                }
                File file = new File(attachment.storedPath());
                if (!file.exists()) {
                    log.warn("skip missing attachment file when sending mail, path={}", attachment.storedPath());
                    continue;
                }
                String attachmentName = StringUtils.hasText(attachment.originalFilename())
                        ? attachment.originalFilename()
                        : file.getName();
                helper.addAttachment(attachmentName, file);
                attachmentCount++;
            }

            log.info("sending wecom mail with inline images and attachments, recipient={}, inlineImageCount={}, attachmentCount={}",
                    command.recipient(), inlineImageCount, attachmentCount);
            mailSender.send(mimeMessage);
            return MailSendResult.sent(command.recipient(), inlineImageCount, attachmentCount);
        } catch (Exception ex) {
            log.error("failed to send wecom mail with attachments, recipient={}", command.recipient(), ex);
            return MailSendResult.failed("邮件发送失败：" + ex.getMessage());
        }
    }

    private String resolveMailBody(MailCommand command, boolean htmlMode, int inlineImageCount) {
        String body = StringUtils.hasText(command.content())
                ? command.content()
                : (inlineImageCount > 0 ? "见下图。" : "见附件。");
        if (!htmlMode) {
            return body;
        }
        String escapedBody = HtmlUtils.htmlEscape(body).replace("\r\n", "\n").replace("\n", "<br/>");
        StringBuilder html = new StringBuilder();
        html.append("<html><body>");
        html.append("<div>").append(escapedBody).append("</div>");
        if (inlineImageCount > 0) {
            html.append("<div style=\"margin-top: 12px;\">");
            for (int i = 0; i < inlineImageCount; i++) {
                html.append("<div style=\"margin-bottom: 12px;\">")
                        .append("<img src=\"cid:")
                        .append(buildInlineContentId(i))
                        .append("\" style=\"max-width: 100%; height: auto;\"/>")
                        .append("</div>");
            }
            html.append("</div>");
        }
        html.append("</body></html>");
        return html.toString();
    }

    private AttachmentBuckets splitAttachments(AttachmentProcessingResult attachmentResult) {
        List<AttachmentInfo> inlineImages = new ArrayList<>();
        List<AttachmentInfo> regularAttachments = new ArrayList<>();
        if (attachmentResult == null || attachmentResult.attachments().isEmpty()) {
            return new AttachmentBuckets(inlineImages, regularAttachments);
        }
        for (AttachmentInfo attachment : attachmentResult.attachments()) {
            if (isInlineImage(attachment)) {
                inlineImages.add(attachment);
            } else {
                regularAttachments.add(attachment);
            }
        }
        return new AttachmentBuckets(inlineImages, regularAttachments);
    }

    private boolean isInlineImage(AttachmentInfo attachment) {
        if (attachment == null) {
            return false;
        }
        if (StringUtils.hasText(attachment.contentType())
                && attachment.contentType().toLowerCase(Locale.ROOT).startsWith("image/")) {
            return true;
        }
        String filename = attachment.originalFilename();
        if (!StringUtils.hasText(filename)) {
            return false;
        }
        String lower = filename.toLowerCase(Locale.ROOT);
        return lower.endsWith(".png")
                || lower.endsWith(".jpg")
                || lower.endsWith(".jpeg")
                || lower.endsWith(".gif")
                || lower.endsWith(".bmp")
                || lower.endsWith(".webp");
    }

    private String buildInlineContentId(int index) {
        return "wecom-inline-image-" + index;
    }

    private JavaMailSenderImpl buildMailSender(WeComMailProperties properties) {
        JavaMailSenderImpl sender = new JavaMailSenderImpl();
        sender.setHost(properties.getHost());
        sender.setPort(properties.getPort());
        sender.setUsername(properties.getUsername());
        sender.setPassword(properties.getPassword());

        Properties javaMailProperties = sender.getJavaMailProperties();
        javaMailProperties.put("mail.smtp.auth", "true");
        javaMailProperties.put("mail.smtp.starttls.enable", "true");
        properties.getProperties().forEach((key, value) -> {
            if (StringUtils.hasText(key) && StringUtils.hasText(value)) {
                javaMailProperties.put(key, value);
            }
        });
        return sender;
    }

    private void logMailConfig(WeComMailProperties properties) {
        log.info(
                "wecom mail config loaded, enabled={}, configured={}, host={}, port={}, username={}, from={}, passwordPresent={}, passwordLength={}, passwordHasEdgeWhitespace={}, smtpProperties={}",
                properties.isEnabled(),
                properties.isConfigured(),
                properties.getHost(),
                properties.getPort(),
                properties.getUsername(),
                properties.resolveFrom(),
                StringUtils.hasText(properties.getPassword()),
                properties.getPassword() == null ? 0 : properties.getPassword().length(),
                hasEdgeWhitespace(properties.getPassword()),
                properties.getProperties()
        );
    }

    private boolean hasEdgeWhitespace(String value) {
        return value != null && !value.equals(value.trim());
    }

    private record AttachmentBuckets(List<AttachmentInfo> inlineImages, List<AttachmentInfo> regularAttachments) {
    }
}
