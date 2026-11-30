package org.example.littleagent.wecom.attachment;

import org.apache.tika.Tika;
import org.apache.tika.exception.TikaException;
import org.example.littleagent.wecom.config.AttachmentProperties;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import org.springframework.util.StringUtils;
import org.springframework.web.multipart.MultipartFile;

import java.io.IOException;
import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.UUID;

@Service
public class AttachmentService {

    private static final Logger log = LoggerFactory.getLogger(AttachmentService.class);
    private static final DateTimeFormatter DIRECTORY_FORMATTER = DateTimeFormatter.ofPattern("yyyyMMdd-HHmmss");

    private final AttachmentProperties properties;
    private final Tika tika = new Tika();

    public AttachmentService(AttachmentProperties properties) {
        this.properties = properties;
    }

    public AttachmentProcessingResult processAttachments(String conversationId, MultipartFile[] files) {
        if (files == null || files.length == 0) {
            return new AttachmentProcessingResult(List.of());
        }
        if (files.length > properties.getMaxFiles()) {
            throw new IllegalArgumentException("单次最多上传 " + properties.getMaxFiles() + " 个附件。");
        }

        List<AttachmentInfo> attachments = new ArrayList<>();
        int totalChars = 0;
        Path targetDir = resolveTargetDir(conversationId);

        for (MultipartFile file : files) {
            if (file == null || file.isEmpty()) {
                continue;
            }
            AttachmentInfo attachment = storeAndExtract(file, targetDir, totalChars);
            attachments.add(attachment);
            if (attachment.extractedText() != null) {
                totalChars += attachment.extractedText().length();
            }
        }
        return new AttachmentProcessingResult(attachments);
    }

    public AttachmentProcessingResult processDownloadedAttachment(
            String conversationId,
            String originalFilename,
            String contentType,
            byte[] content
    ) {
        if (content == null || content.length == 0) {
            return new AttachmentProcessingResult(List.of());
        }
        Path targetDir = resolveTargetDir(conversationId);
        AttachmentInfo attachment = storeAndExtract(originalFilename, contentType, content, targetDir, 0);
        return new AttachmentProcessingResult(List.of(attachment));
    }

    private AttachmentInfo storeAndExtract(MultipartFile file, Path targetDir, int consumedChars) {
        try {
            byte[] content;
            try (InputStream inputStream = file.getInputStream()) {
                content = inputStream.readAllBytes();
            }
            return storeAndExtract(
                    file.getOriginalFilename(),
                    file.getContentType(),
                    content,
                    targetDir,
                    consumedChars
            );
        } catch (IOException exception) {
            throw new IllegalStateException("保存附件失败: " + file.getOriginalFilename(), exception);
        }
    }

    private AttachmentInfo storeAndExtract(
            String originalFilename,
            String contentType,
            byte[] content,
            Path targetDir,
            int consumedChars
    ) {
        try {
            Files.createDirectories(targetDir);
            String safeOriginalFilename = sanitizeFilename(originalFilename);
            String storedFilename = UUID.randomUUID() + "-" + safeOriginalFilename;
            Path storedPath = targetDir.resolve(storedFilename);
            Files.write(storedPath, content);

            String extractedText = extractText(storedPath, consumedChars);
            return new AttachmentInfo(
                    safeOriginalFilename,
                    storedFilename,
                    detectContentType(contentType, storedPath),
                    content.length,
                    storedPath.toAbsolutePath().normalize().toString(),
                    extractedText,
                    StringUtils.hasText(extractedText)
            );
        } catch (IOException exception) {
            throw new IllegalStateException("保存附件失败: " + originalFilename, exception);
        }
    }

    private String extractText(Path storedPath, int consumedChars) {
        int remainingChars = properties.getMaxTotalExtractedChars() - consumedChars;
        if (remainingChars <= 0) {
            return null;
        }
        int maxChars = Math.min(properties.getMaxExtractedCharsPerFile(), remainingChars);
        try {
            String text = tika.parseToString(storedPath);
            if (!StringUtils.hasText(text)) {
                return null;
            }
            text = text.replace("\r", " ").replace("\n", " ").trim();
            if (text.length() > maxChars) {
                return text.substring(0, maxChars) + "...";
            }
            return text;
        } catch (IOException | TikaException exception) {
            log.warn("failed to extract attachment text, path={}", storedPath, exception);
            return null;
        }
    }

    private String detectContentType(String contentType, Path storedPath) {
        if (StringUtils.hasText(contentType)) {
            return contentType;
        }
        try {
            return tika.detect(storedPath);
        } catch (IOException exception) {
            return "application/octet-stream";
        }
    }

    private Path resolveTargetDir(String conversationId) {
        String folderName = StringUtils.hasText(conversationId)
                ? sanitizeFilename(conversationId)
                : LocalDateTime.now().format(DIRECTORY_FORMATTER);
        return Path.of(properties.getStoragePath(), LocalDate.now().toString(), folderName);
    }

    private String sanitizeFilename(String value) {
        String fallback = "attachment";
        if (!StringUtils.hasText(value)) {
            return fallback;
        }
        return Objects.requireNonNullElse(value.replaceAll("[\\\\/:*?\"<>|\\s]+", "_"), fallback);
    }
}
