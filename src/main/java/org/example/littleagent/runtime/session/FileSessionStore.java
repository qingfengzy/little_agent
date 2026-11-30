package org.example.littleagent.runtime.session;

import com.fasterxml.jackson.databind.ObjectMapper;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Component;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Objects;
import java.util.Optional;

/**
 * 基于本地文件的 session checkpoint 存储。
 */
@Component
public class FileSessionStore implements SessionStore {

    private final ObjectMapper objectMapper;
    private final Path rootPath;

    @Autowired
    public FileSessionStore(ObjectMapper objectMapper) {
        this(objectMapper, Path.of(".agent-sessions"));
    }

    public FileSessionStore(ObjectMapper objectMapper, Path rootPath) {
        this.objectMapper = Objects.requireNonNull(objectMapper, "objectMapper 不能为空");
        this.rootPath = Objects.requireNonNull(rootPath, "rootPath 不能为空").toAbsolutePath().normalize();
    }

    @Override
    public void save(SessionCheckpoint checkpoint) {
        try {
            Files.createDirectories(rootPath);
            objectMapper.writerWithDefaultPrettyPrinter()
                    .writeValue(resolveCheckpointPath(checkpoint.sessionId()).toFile(), checkpoint);
        } catch (IOException exception) {
            throw new IllegalStateException("保存 session checkpoint 失败: " + checkpoint.sessionId(), exception);
        }
    }

    @Override
    public Optional<SessionCheckpoint> findBySessionId(String sessionId) {
        Path checkpointPath = resolveCheckpointPath(sessionId);
        if (!Files.exists(checkpointPath)) {
            return Optional.empty();
        }
        try {
            return Optional.of(objectMapper.readValue(checkpointPath.toFile(), SessionCheckpoint.class));
        } catch (IOException exception) {
            throw new IllegalStateException("加载 session checkpoint 失败: " + sessionId, exception);
        }
    }

    private Path resolveCheckpointPath(String sessionId) {
        Objects.requireNonNull(sessionId, "sessionId 不能为空");
        if (sessionId.isBlank()) {
            throw new IllegalArgumentException("sessionId 不能为空白");
        }
        return rootPath.resolve(sessionId + ".json");
    }
}
