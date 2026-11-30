package org.example.littleagent.wecom.attachment;

import org.springframework.stereotype.Component;

@Component
public class AttachmentPromptFormatter {

    public String appendAttachmentContext(String message, AttachmentProcessingResult result) {
        if (result == null || result.attachments().isEmpty()) {
            return message;
        }

        StringBuilder prompt = new StringBuilder();
        prompt.append(message == null ? "" : message.trim());
        prompt.append(System.lineSeparator()).append(System.lineSeparator());
        prompt.append("附件信息如下：");
        int index = 1;
        for (AttachmentInfo attachment : result.attachments()) {
            prompt.append(System.lineSeparator())
                    .append(index++)
                    .append(". 文件名: ").append(attachment.originalFilename())
                    .append("，类型: ").append(attachment.contentType() == null ? "unknown" : attachment.contentType())
                    .append("，大小: ").append(attachment.size()).append(" bytes");
            prompt.append(System.lineSeparator())
                    .append("   存储位置: ").append(attachment.storedPath());
            if (attachment.textExtracted() && attachment.extractedText() != null && !attachment.extractedText().isBlank()) {
                prompt.append(System.lineSeparator())
                        .append("   提取内容: ").append(attachment.extractedText());
            } else {
                prompt.append(System.lineSeparator())
                        .append("   提取内容: 当前未提取出可用文本，请结合文件名和类型理解。");
            }
        }
        return prompt.toString();
    }
}
