package org.example.littleagent.runtime.step;

import org.example.littleagent.context.AgentContext;
import org.example.littleagent.runtime.core.Step;
import org.example.littleagent.runtime.core.StepResult;
import org.example.littleagent.runtime.llm.LlmExecutor;

import java.util.Map;

/**
 * 基于当前文件内容请求 LLM 生成新的完整文件内容。
 */
public class AskCodeModificationStep implements Step {

    private final LlmExecutor llmExecutor;
    private final String questionKey;
    private final String fileContentKey;
    private final String generatedContentKey;

    public AskCodeModificationStep(
            LlmExecutor llmExecutor,
            String questionKey,
            String fileContentKey,
            String generatedContentKey
    ) {
        this.llmExecutor = llmExecutor;
        this.questionKey = questionKey;
        this.fileContentKey = fileContentKey;
        this.generatedContentKey = generatedContentKey;
    }

    @Override
    public String getName() {
        return "askCodeModificationStep";
    }

    @Override
    @SuppressWarnings("unchecked")
    public StepResult execute(AgentContext context) {
        String question = context.get(questionKey, String.class);
        if (question == null || question.isBlank()) {
            return StepResult.fail("question is missing");
        }

        Map<String, Object> fileContent = context.get(fileContentKey, Map.class);
        if (fileContent == null) {
            return StepResult.fail("file content not found: " + fileContentKey);
        }

        String path = String.valueOf(fileContent.getOrDefault("path", "unknown"));
        String content = String.valueOf(fileContent.getOrDefault("content", ""));
        String prompt = buildPrompt(question, path, content);
        String updatedContent = llmExecutor.ask(prompt);

        context.set(generatedContentKey, updatedContent);
        return StepResult.success("code modification generated", updatedContent);
    }

    private String buildPrompt(String question, String path, String content) {
        StringBuilder prompt = new StringBuilder();
        prompt.append("你是一个资深 Java 代码修改助手。").append(System.lineSeparator());
        prompt.append("请根据用户要求，直接输出修改后的完整文件内容。").append(System.lineSeparator());
        prompt.append("不要输出解释，不要输出 Markdown 代码块，只输出最终完整文件内容。").append(System.lineSeparator());
        prompt.append(System.lineSeparator());
        prompt.append("目标文件: ").append(path).append(System.lineSeparator());
        prompt.append("用户修改要求: ").append(question).append(System.lineSeparator());
        prompt.append(System.lineSeparator());
        prompt.append("当前文件内容:").append(System.lineSeparator());
        prompt.append(content).append(System.lineSeparator());
        return prompt.toString();
    }
}
