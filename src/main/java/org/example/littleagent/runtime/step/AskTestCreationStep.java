package org.example.littleagent.runtime.step;

import org.example.littleagent.context.AgentContext;
import org.example.littleagent.runtime.core.Step;
import org.example.littleagent.runtime.core.StepResult;
import org.example.littleagent.runtime.llm.LlmExecutor;

import java.util.Map;

/**
 * 基于源代码让 LLM 生成测试类。
 */
public class AskTestCreationStep implements Step {

    private final LlmExecutor llmExecutor;
    private final String questionKey;
    private final String fileContentKey;
    private final String targetPathKey;
    private final String generatedContentKey;

    public AskTestCreationStep(
            LlmExecutor llmExecutor,
            String questionKey,
            String fileContentKey,
            String targetPathKey,
            String generatedContentKey
    ) {
        this.llmExecutor = llmExecutor;
        this.questionKey = questionKey;
        this.fileContentKey = fileContentKey;
        this.targetPathKey = targetPathKey;
        this.generatedContentKey = generatedContentKey;
    }

    @Override
    public String getName() {
        return "askTestCreationStep";
    }

    @Override
    @SuppressWarnings("unchecked")
    public StepResult execute(AgentContext context) {
        String question = context.get(questionKey, String.class);
        Map<String, Object> fileContent = context.get(fileContentKey, Map.class);
        String targetPath = context.get(targetPathKey, String.class);
        if (question == null || question.isBlank()) {
            return StepResult.fail("question is missing");
        }
        if (fileContent == null) {
            return StepResult.fail("file content not found: " + fileContentKey);
        }
        if (targetPath == null || targetPath.isBlank()) {
            return StepResult.fail("target test path not found: " + targetPathKey);
        }

        String sourcePath = String.valueOf(fileContent.getOrDefault("path", "unknown"));
        String sourceContent = String.valueOf(fileContent.getOrDefault("content", ""));
        String prompt = buildPrompt(question, sourcePath, targetPath, sourceContent);
        String generatedContent = llmExecutor.ask(prompt);
        context.set(generatedContentKey, generatedContent);
        return StepResult.success("test class generated", generatedContent);
    }

    private String buildPrompt(String question, String sourcePath, String targetPath, String sourceContent) {
        StringBuilder prompt = new StringBuilder();
        prompt.append("你是一个资深 Java 测试开发助手。").append(System.lineSeparator());
        prompt.append("请基于给定源码和用户要求，生成一个完整可运行的 JUnit 5 测试类。").append(System.lineSeparator());
        prompt.append("不要输出解释，不要输出 Markdown 代码块，只输出最终完整测试类内容，输出的内容需要日志。").append(System.lineSeparator());
        prompt.append(System.lineSeparator());
        prompt.append("源文件路径: ").append(sourcePath).append(System.lineSeparator());
        prompt.append("目标测试文件路径: ").append(targetPath).append(System.lineSeparator());
        prompt.append("用户要求: ").append(question).append(System.lineSeparator());
        prompt.append(System.lineSeparator());
        prompt.append("源文件内容:").append(System.lineSeparator());
        prompt.append(sourceContent).append(System.lineSeparator());
        return prompt.toString();
    }
}
