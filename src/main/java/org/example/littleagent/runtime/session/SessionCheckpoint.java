package org.example.littleagent.runtime.session;

import com.fasterxml.jackson.databind.PropertyNamingStrategies;
import com.fasterxml.jackson.databind.annotation.JsonNaming;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;

/**
 * Agent 的断点快照。
 */
@JsonNaming(PropertyNamingStrategies.SnakeCaseStrategy.class)
public record SessionCheckpoint(
        String sessionId,
        String repo,
        String branch,
        String task,
        List<String> currentFiles,
        List<String> findings,
        List<String> plannedPatch,
        String lastAction,
        String nextAction,
        SessionStatus status,
        String lastError,
        Map<String, Object> context,
        String updatedAt
) {

    public SessionCheckpoint {
        sessionId = normalize(sessionId, "sessionId");
        currentFiles = List.copyOf(Objects.requireNonNullElse(currentFiles, List.of()));
        findings = List.copyOf(Objects.requireNonNullElse(findings, List.of()));
        plannedPatch = List.copyOf(Objects.requireNonNullElse(plannedPatch, List.of()));
        context = Map.copyOf(new LinkedHashMap<>(Objects.requireNonNullElse(context, Map.of())));
        status = Objects.requireNonNull(status, "status 不能为空");
        updatedAt = normalize(updatedAt, "updatedAt");
    }

    private static String normalize(String value, String fieldName) {
        Objects.requireNonNull(value, fieldName + " 不能为空");
        if (value.isBlank()) {
            throw new IllegalArgumentException(fieldName + " 不能为空白");
        }
        return value;
    }
}
