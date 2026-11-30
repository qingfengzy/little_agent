package org.example.littleagent.wecom.attachment;

public record AttachmentInfo(
        String originalFilename,
        String storedFilename,
        String contentType,
        long size,
        String storedPath,
        String extractedText,
        boolean textExtracted
) {
}
