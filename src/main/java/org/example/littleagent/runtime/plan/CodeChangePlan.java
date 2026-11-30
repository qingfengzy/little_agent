package org.example.littleagent.runtime.plan;

import java.util.List;
import java.util.Objects;

/**
 * 表示一次功能实现的多文件变更计划。
 */
public record CodeChangePlan(List<FileChange> changes) {

    public CodeChangePlan {
        Objects.requireNonNull(changes, "changes 不能为空");
        if (changes.isEmpty()) {
            throw new IllegalArgumentException("changes 不能为空");
        }
        changes = List.copyOf(changes);
    }

    public int size() {
        return changes.size();
    }
}
