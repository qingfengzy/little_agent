package org.example.littleagent.runtime.tool;

import org.example.littleagent.context.AgentContext;

import java.util.Map;
import java.util.Objects;

/**
 * 一个最小的 ToolExecutor 实现。
 * <p>
 * 当前版本不执行任何真实工具，只在被调用时快速失败，
 * 用来保证 Runtime 可以先完整组装起来。
 */
public class NoOpToolExecutor implements ToolExecutor {

    @Override
    public Object execute(String toolName, Map<String, Object> input, AgentContext context) {
        Objects.requireNonNull(toolName, "toolName must not be null");
        Objects.requireNonNull(input, "input must not be null");
        Objects.requireNonNull(context, "context must not be null");

        throw new UnsupportedOperationException("tool execution is not implemented yet: " + toolName);
    }
}
