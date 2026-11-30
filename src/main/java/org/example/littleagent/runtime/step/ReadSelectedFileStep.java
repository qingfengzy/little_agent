package org.example.littleagent.runtime.step;

import org.example.littleagent.context.AgentContext;
import org.example.littleagent.runtime.core.Step;
import org.example.littleagent.runtime.core.StepResult;
import org.example.littleagent.runtime.tool.ToolCall;

import java.util.LinkedHashMap;
import java.util.Map;

/**
 * 读取已经选中的目标文件。
 */
public class ReadSelectedFileStep implements Step {

    private final String selectedPathKey;
    private final String outputKey;
    private final Integer startLine;
    private final Integer endLine;

    public ReadSelectedFileStep(String selectedPathKey, String outputKey) {
        this(selectedPathKey, outputKey, null, null);
    }

    public ReadSelectedFileStep(String selectedPathKey, String outputKey, int startLine, int endLine) {
        this(selectedPathKey, outputKey, Integer.valueOf(startLine), Integer.valueOf(endLine));
    }

    private ReadSelectedFileStep(String selectedPathKey, String outputKey, Integer startLine, Integer endLine) {
        this.selectedPathKey = selectedPathKey;
        this.outputKey = outputKey;
        this.startLine = startLine;
        this.endLine = endLine;
    }

    @Override
    public String getName() {
        return "readSelectedFileStep";
    }

    @Override
    public StepResult execute(AgentContext context) {
        String path = context.get(selectedPathKey, String.class);
        if (path == null || path.isBlank()) {
            return StepResult.fail("selected path not found: " + selectedPathKey);
        }

        Map<String, Object> input = new LinkedHashMap<>();
        input.put("path", path);
        if (startLine != null) {
            input.put("startLine", startLine);
        }
        if (endLine != null) {
            input.put("endLine", endLine);
        }

        return StepResult.tool(
                ToolCall.of("read_file")
                        .setInput(input)
                        .setOutputKey(outputKey)
        );
    }
}
