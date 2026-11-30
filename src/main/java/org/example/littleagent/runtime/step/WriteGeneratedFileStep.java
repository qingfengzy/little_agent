package org.example.littleagent.runtime.step;

import org.example.littleagent.context.AgentContext;
import org.example.littleagent.runtime.core.Step;
import org.example.littleagent.runtime.core.StepResult;
import org.example.littleagent.runtime.tool.ToolCall;

import java.util.LinkedHashMap;
import java.util.Map;

/**
 * 将 LLM 生成的新文件内容写回目标文件。
 */
public class WriteGeneratedFileStep implements Step {

    private final String fileContentKey;
    private final String generatedContentKey;
    private final String outputKey;

    public WriteGeneratedFileStep(String fileContentKey, String generatedContentKey, String outputKey) {
        this.fileContentKey = fileContentKey;
        this.generatedContentKey = generatedContentKey;
        this.outputKey = outputKey;
    }

    @Override
    public String getName() {
        return "writeGeneratedFileStep";
    }

    @Override
    @SuppressWarnings("unchecked")
    public StepResult execute(AgentContext context) {
        Map<String, Object> fileContent = context.get(fileContentKey, Map.class);
        if (fileContent == null) {
            return StepResult.fail("file content not found: " + fileContentKey);
        }

        String path = String.valueOf(fileContent.getOrDefault("path", ""));
        String generatedContent = context.get(generatedContentKey, String.class);
        if (path.isBlank()) {
            return StepResult.fail("target path is missing");
        }
        if (generatedContent == null || generatedContent.isBlank()) {
            return StepResult.fail("generated content is missing");
        }

        Map<String, Object> input = new LinkedHashMap<>();
        input.put("path", path);
        input.put("content", generatedContent);

        return StepResult.tool(
                ToolCall.of("write_file")
                        .setInput(input)
                        .setOutputKey(outputKey)
        );
    }
}
