package org.example.littleagent.runtime.core;

import org.example.littleagent.runtime.tool.ToolCall;

import java.util.Objects;

/**
 * 表示单个 Step 的执行结果。
 * <p>
 * 这个对象只关心最小闭环：
 * 是否成功、是否继续执行、结果说明，以及附带的数据。
 */
public class StepResult {

    private final StepResultType type;
    private final String message;
    private final Object data;
    private final ToolCall toolCall;

    private StepResult(StepResultType type, String message, Object data, ToolCall toolCall) {
        this.type = Objects.requireNonNull(type, "type must not be null");
        this.message = normalizeMessage(message);
        this.data = data;
        this.toolCall = toolCall;
    }

    /**
     * 当前 Step 执行成功，并继续执行下一个 Step。
     *
     * @param message 结果说明
     * @param data 附带数据
     * @return 成功结果
     */
    public static StepResult success(String message, Object data) {
        return new StepResult(StepResultType.SUCCESS, message, data, null);
    }

    public static StepResult success(String message) {
        return success(message, null);
    }

    /**
     * 当前 Step 执行成功，但不再继续后续 Step。
     *
     * @param message 结果说明
     * @param data 附带数据
     * @return 结束结果
     */
    public static StepResult end(String message, Object data) {
        return new StepResult(StepResultType.END, message, data, null);
    }

    public static StepResult end(String message) {
        return end(message, null);
    }

    /**
     * 当前 Step 执行失败，并停止后续执行。
     *
     * @param message 失败说明
     * @return 失败结果
     */
    public static StepResult fail(String message) {
        return new StepResult(StepResultType.FAIL, message, null, null);
    }

    public static StepResult tool(ToolCall toolCall) {
        Objects.requireNonNull(toolCall, "toolCall must not be null");
        return new StepResult(
                StepResultType.TOOL,
                "tool call requested: " + toolCall.getToolName(),
                null,
                toolCall
        );
    }

    public boolean isSuccess() {
        return type == StepResultType.SUCCESS || type == StepResultType.END;
    }

    public boolean isFailed() {
        return type == StepResultType.FAIL;
    }

    public boolean isToolCall() {
        return type == StepResultType.TOOL;
    }

    public boolean isContinueNext() {
        return type == StepResultType.SUCCESS;
    }

    public boolean shouldStop() {
        return type == StepResultType.END || type == StepResultType.FAIL;
    }

    public String getMessage() {
        return message;
    }

    public Object getData() {
        return data;
    }

    public ToolCall getToolCall() {
        return toolCall;
    }

    public StepResultType getType() {
        return type;
    }

    private static String normalizeMessage(String message) {
        Objects.requireNonNull(message, "message must not be null");
        if (message.isBlank()) {
            throw new IllegalArgumentException("message must not be blank");
        }
        return message;
    }

    @Override
    public String toString() {
        return "StepResult{"
                + "type=" + type
                + ", message='" + message + '\''
                + ", data=" + data
                + ", toolCall=" + toolCall
                + '}';
    }

    public enum StepResultType {
        SUCCESS,
        END,
        FAIL,
        TOOL
    }
}
