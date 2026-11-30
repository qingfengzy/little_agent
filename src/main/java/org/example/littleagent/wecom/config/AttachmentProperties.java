package org.example.littleagent.wecom.config;

import org.springframework.boot.context.properties.ConfigurationProperties;

@ConfigurationProperties(prefix = "wecom.attachment")
public class AttachmentProperties {

    private String storagePath = ".agent-attachments";
    private int maxFiles = 10;
    private int maxExtractedCharsPerFile = 4000;
    private int maxTotalExtractedChars = 12000;

    public String getStoragePath() {
        return storagePath;
    }

    public void setStoragePath(String storagePath) {
        this.storagePath = storagePath;
    }

    public int getMaxFiles() {
        return maxFiles;
    }

    public void setMaxFiles(int maxFiles) {
        this.maxFiles = maxFiles;
    }

    public int getMaxExtractedCharsPerFile() {
        return maxExtractedCharsPerFile;
    }

    public void setMaxExtractedCharsPerFile(int maxExtractedCharsPerFile) {
        this.maxExtractedCharsPerFile = maxExtractedCharsPerFile;
    }

    public int getMaxTotalExtractedChars() {
        return maxTotalExtractedChars;
    }

    public void setMaxTotalExtractedChars(int maxTotalExtractedChars) {
        this.maxTotalExtractedChars = maxTotalExtractedChars;
    }
}
