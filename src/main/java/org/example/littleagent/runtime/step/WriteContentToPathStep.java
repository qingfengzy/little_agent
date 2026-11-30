package org.example.littleagent.runtime.step;

import org.example.littleagent.context.AgentContext;
import org.example.littleagent.runtime.core.Step;
import org.example.littleagent.runtime.core.StepResult;
import org.example.littleagent.runtime.tool.ToolCall;

import java.util.LinkedHashMap;
import java.util.Map;

/**
 * 将生成内容写入上下文指定的目标路径。
 */
public class   WriteContentToPathStep implements Step {

    private final String targetPathKey;
    private final String contentKey;
    private final String outputKey;

    public WriteContentToPathStep(String targetPathKey, String contentKey, String outputKey) {
        this.targetPathKey = targetPathKey;
        this.contentKey = contentKey;
        this.outputKey = outputKey;
    }

    @Override
    public String getName() {
        return "writeContentToPathStep";
    }

    @Override
    public StepResult execute(AgentContext context) {
        String path = context.get(targetPathKey, String.class);
        String content = context.get(contentKey, String.class);
        if (path == null || path.isBlank()) {
            return StepResult.fail("target path not found: " + targetPathKey);
        }
        if (content == null || content.isBlank()) {
            return StepResult.fail("generated content not found: " + contentKey);
        }

        Map<String, Object> input = new LinkedHashMap<>();
        input.put("path", path);
        input.put("content", content);

        return StepResult.tool(
                ToolCall.of("write_file")
                        .setInput(input)
                        .setOutputKey(outputKey)
        );
    }
}
