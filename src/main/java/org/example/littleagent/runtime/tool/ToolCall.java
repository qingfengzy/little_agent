package org.example.littleagent.runtime.tool;

import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Objects;

/**
 * 表示一次待执行的工具调用意图。
 */
public class ToolCall {

    private String toolName;
    private Map<String, Object> input = new LinkedHashMap<>();
    private String outputKey;

    public static ToolCall of(String toolName) {
        return new ToolCall().setToolName(toolName);
    }

    public String getToolName() {
        return toolName;
    }

    public ToolCall setToolName(String toolName) {
        Objects.requireNonNull(toolName, "toolName must not be null");
        if (toolName.isBlank()) {
            throw new IllegalArgumentException("toolName must not be blank");
        }
        this.toolName = toolName;
        return this;
    }

    public Map<String, Object> getInput() {
        return Collections.unmodifiableMap(input);
    }

    public ToolCall setInput(Map<String, Object> input) {
        Objects.requireNonNull(input, "input must not be null");
        this.input = new LinkedHashMap<>(input);
        return this;
    }

    public String getOutputKey() {
        return outputKey;
    }

    public ToolCall setOutputKey(String outputKey) {
        if (outputKey != null && outputKey.isBlank()) {
            throw new IllegalArgumentException("outputKey must not be blank");
        }
        this.outputKey = outputKey;
        return this;
    }

    @Override
    public String toString() {
        return "ToolCall{"
                + "toolName='" + toolName + '\''
                + ", input=" + input
                + ", outputKey='" + outputKey + '\''
                + '}';
    }
}
