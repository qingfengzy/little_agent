package org.example.littleagent.wecom.mail;

public record MailCommand(String recipient, String subject, String content) {
}
