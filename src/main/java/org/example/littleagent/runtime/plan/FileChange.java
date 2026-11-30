package org.example.littleagent.runtime.plan;

import java.util.Objects;

/**
 * 表示计划中的单个文件变更。
 */
public record FileChange(
        ChangeAction action,
        String path,
        String description
) {

    public FileChange {
        action = Objects.requireNonNull(action, "action 不能为空");
        path = normalize(path, "path");
        description = normalize(description, "description");
    }

    private static String normalize(String value, String fieldName) {
        Objects.requireNonNull(value, fieldName + " 不能为空");
        if (value.isBlank()) {
            throw new IllegalArgumentException(fieldName + " 不能为空白");
        }
        return value;
    }
}
