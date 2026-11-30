package org.example.littleagent.wecom.mail;

public record MailSendResult(boolean success, boolean configured, String message) {

    public static MailSendResult sent(String recipient) {
        return new MailSendResult(true, true, "邮件已发送给 " + recipient + "。");
    }

    public static MailSendResult sent(String recipient, int attachmentCount) {
        if (attachmentCount <= 0) {
            return sent(recipient);
        }
        return new MailSendResult(true, true, "邮件已发送给 " + recipient + "，并附带 " + attachmentCount + " 个附件。");
    }

    public static MailSendResult sent(String recipient, int inlineImageCount, int attachmentCount) {
        if (inlineImageCount <= 0 && attachmentCount <= 0) {
            return sent(recipient);
        }
        if (inlineImageCount > 0 && attachmentCount > 0) {
            return new MailSendResult(
                    true,
                    true,
                    "邮件已发送给 " + recipient + "，正文内展示 " + inlineImageCount + " 张图片，并附带 " + attachmentCount + " 个附件。"
            );
        }
        if (inlineImageCount > 0) {
            return new MailSendResult(true, true, "邮件已发送给 " + recipient + "，正文内展示 " + inlineImageCount + " 张图片。");
        }
        return sent(recipient, attachmentCount);
    }

    public static MailSendResult notConfigured() {
        return new MailSendResult(false, false, "企业微信邮箱 SMTP 还没配置，请先配置 wecom.mail.host、wecom.mail.username、wecom.mail.password 和 wecom.mail.from。");
    }

    public static MailSendResult failed(String message) {
        return new MailSendResult(false, true, message);
    }
}
