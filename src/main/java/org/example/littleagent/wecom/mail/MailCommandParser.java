package org.example.littleagent.wecom.mail;

import org.example.littleagent.wecom.config.WeComMailProperties;
import org.springframework.stereotype.Component;
import org.springframework.util.StringUtils;

import java.util.Locale;
import java.util.Optional;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

@Component
public class MailCommandParser {

    private static final Pattern EMAIL_PATTERN = Pattern.compile(
            "(?i)([a-z0-9._%+-]+@[a-z0-9.-]+\\.[a-z]{2,})"
    );

    private static final Pattern DOMAIN_PATTERN = Pattern.compile(
            "(?i)([a-z0-9.-]+\\.[a-z]{2,})"
    );

    private static final Pattern LEADING_SEND_WORDS = Pattern.compile(
            "^(请|帮我|麻烦你|麻烦)?\\s*(把)?\\s*(发企业微信邮件|发送企业微信邮件|发企业微信邮箱|发送企业微信邮箱|发邮件|发送邮件|发个邮件|send\\s+mail|send\\s+email|email|mail|发送|转发|发)\\s*",
            Pattern.CASE_INSENSITIVE
    );

    private static final Pattern TRAILING_TARGET_WORDS = Pattern.compile(
            "(给那个|给这个|发送给|发给|收件人是|给|到|至|to)\\s*$",
            Pattern.CASE_INSENSITIVE
    );

    private static final Pattern LEADING_CONTENT_WORDS = Pattern.compile(
            "^(邮件内容是|内容是|正文是|说|告诉他|告诉她|告诉对方)\\s*"
    );

    private final WeComMailProperties properties;

    public MailCommandParser(WeComMailProperties properties) {
        this.properties = properties;
    }

    public Optional<MailCommand> parse(String message) {
        if (!StringUtils.hasText(message)) {
            return Optional.empty();
        }

        Matcher emailMatcher = EMAIL_PATTERN.matcher(message);
        if (!emailMatcher.find()) {
            return Optional.empty();
        }

        if (!hasMailIntent(message)) {
            return Optional.empty();
        }

        String recipient = emailMatcher.group(1);
        String content = extractContent(message, emailMatcher.start(), emailMatcher.end());
        if (!StringUtils.hasText(content)) {
            return Optional.of(new MailCommand(recipient, buildSubject(null), ""));
        }

        return Optional.of(new MailCommand(recipient, buildSubject(content), content));
    }

    public boolean needsMailDetails(String message) {
        if (!StringUtils.hasText(message) || EMAIL_PATTERN.matcher(message).find()) {
            return false;
        }
        String lower = message.toLowerCase(Locale.ROOT);
        boolean explicitMailIntent = lower.contains("发邮件")
                || lower.contains("发送邮件")
                || lower.contains("发个邮件")
                || lower.contains("发企业微信邮件")
                || lower.contains("发送企业微信邮件")
                || lower.contains("发企业微信邮箱")
                || lower.contains("发送企业微信邮箱")
                || lower.contains("send email")
                || lower.contains("send mail");
        boolean sendToDomain = hasMailIntent(message) && DOMAIN_PATTERN.matcher(message).find();
        return explicitMailIntent || sendToDomain;
    }

    private boolean hasMailIntent(String message) {
        String lower = message.toLowerCase(Locale.ROOT);
        return lower.contains("发邮件")
                || lower.contains("发送邮件")
                || lower.contains("发个邮件")
                || lower.contains("发企业微信邮件")
                || lower.contains("发送企业微信邮件")
                || lower.contains("发企业微信邮箱")
                || lower.contains("发送企业微信邮箱")
                || lower.contains("邮件发给")
                || lower.contains("邮件发送给")
                || lower.contains("send email")
                || lower.contains("send mail")
                || lower.contains("发给")
                || lower.contains("发送给")
                || lower.contains("转发")
                || lower.startsWith("发")
                || lower.startsWith("发送")
                || lower.startsWith("请发")
                || lower.startsWith("请把")
                || lower.startsWith("帮我发")
                || lower.startsWith("帮我把")
                || lower.startsWith("麻烦发")
                || lower.startsWith("麻烦你发")
                || lower.startsWith("麻烦把")
                || lower.startsWith("麻烦你把");
    }

    private String extractContent(String message, int emailStart, int emailEnd) {
        String beforeEmail = message.substring(0, emailStart);
        String afterEmail = message.substring(emailEnd);

        String content = cleanBeforeEmail(beforeEmail);
        if (!StringUtils.hasText(content)) {
            content = cleanAfterEmail(afterEmail);
        }
        return content.trim();
    }

    private String cleanBeforeEmail(String value) {
        String content = value.trim();
        content = content.replaceFirst("^(请|帮我|麻烦你|麻烦)\\s*", "");
        content = content.replaceFirst("^把\\s*", "");
        content = LEADING_SEND_WORDS.matcher(content).replaceFirst("");
        content = TRAILING_TARGET_WORDS.matcher(content).replaceFirst("");
        content = content.replaceFirst("^把\\s*", "");
        content = LEADING_CONTENT_WORDS.matcher(content.trim()).replaceFirst("");
        return stripPunctuation(content);
    }

    private String cleanAfterEmail(String value) {
        String content = value.trim();
        content = LEADING_SEND_WORDS.matcher(content).replaceFirst("");
        content = LEADING_CONTENT_WORDS.matcher(content.trim()).replaceFirst("");
        return stripPunctuation(content);
    }

    private String stripPunctuation(String value) {
        return value.replaceAll("^[，,。.:：\\s]+", "")
                .replaceAll("[，,。.:：\\s]+$", "")
                .trim();
    }

    private String buildSubject(String content) {
        String defaultSubject = StringUtils.hasText(properties.getDefaultSubject())
                ? properties.getDefaultSubject()
                : "来自企业微信 AI 的邮件";
        if (!StringUtils.hasText(content)) {
            return defaultSubject;
        }

        String trimmed = content.trim();
        int maxLength = Math.min(24, trimmed.length());
        return defaultSubject + " - " + trimmed.substring(0, maxLength);
    }
}
