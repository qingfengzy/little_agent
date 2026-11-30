package org.example.littleagent.runtime.step;

import org.example.littleagent.context.AgentContext;
import org.example.littleagent.runtime.core.Step;
import org.example.littleagent.runtime.core.StepResult;
import org.example.littleagent.runtime.llm.LlmExecutor;

import java.util.List;
import java.util.Map;

/**
 * 基于检索到的代码上下文向大模型提问。
 */
public class AskCodingQuestionStep implements Step {

    private final LlmExecutor llmExecutor;
    private final String questionKey;
    private final String searchResultKey;
    private final String fileContentKey;
    private final String answerKey;

    public AskCodingQuestionStep(
            LlmExecutor llmExecutor,
            String questionKey,
            String searchResultKey,
            String fileContentKey,
            String answerKey
    ) {
        this.llmExecutor = llmExecutor;
        this.questionKey = questionKey;
        this.searchResultKey = searchResultKey;
        this.fileContentKey = fileContentKey;
        this.answerKey = answerKey;
    }

    @Override
    public String getName() {
        return "askCodingQuestionStep";
    }

    @Override
    @SuppressWarnings("unchecked")
    public StepResult execute(AgentContext context) {
        String question = context.get(questionKey, String.class);
        if (question == null || question.isBlank()) {
            return StepResult.fail("question is missing");
        }

        Map<String, Object> searchResult = context.get(searchResultKey, Map.class);
        Map<String, Object> fileContent = context.get(fileContentKey, Map.class);
        if (searchResult == null) {
            return StepResult.fail("search result not found: " + searchResultKey);
        }
        if (fileContent == null) {
            return StepResult.fail("file content not found: " + fileContentKey);
        }

        List<?> matches = (List<?>) searchResult.getOrDefault("matches", List.of());
        String path = String.valueOf(fileContent.getOrDefault("path", "unknown"));
        String content = String.valueOf(fileContent.getOrDefault("content", ""));

        String prompt = buildPrompt(question, matches, path, content);
        String answer = llmExecutor.ask(prompt);
        context.set(answerKey, answer);
        return StepResult.end("coding answer generated", answer);
    }

    private String buildPrompt(String question, List<?> matches, String path, String content) {
        StringBuilder prompt = new StringBuilder();
        prompt.append("你是一个资深 Java 代码分析助手。").append(System.lineSeparator());
        prompt.append("请基于给定代码上下文，回答用户问题。").append(System.lineSeparator());
        prompt.append("如果信息不足，请明确指出缺少什么。").append(System.lineSeparator());
        prompt.append(System.lineSeparator());
        prompt.append("用户问题:").append(System.lineSeparator());
        prompt.append(question).append(System.lineSeparator());
        prompt.append(System.lineSeparator());
        prompt.append("搜索命中路径:").append(System.lineSeparator());
        for (Object match : matches) {
            prompt.append("- ").append(match).append(System.lineSeparator());
        }
        prompt.append(System.lineSeparator());
        prompt.append("当前读取文件: ").append(path).append(System.lineSeparator());
        prompt.append("文件内容:").append(System.lineSeparator());
        prompt.append("```").append(System.lineSeparator());
        prompt.append(content).append(System.lineSeparator());
        prompt.append("```").append(System.lineSeparator());
        prompt.append(System.lineSeparator());
        prompt.append("请输出:").append(System.lineSeparator());
        prompt.append("1. 这段代码的主要作用").append(System.lineSeparator());
        prompt.append("2. 和问题最相关的关键点").append(System.lineSeparator());
        prompt.append("3. 如果要修改，建议从哪里下手").append(System.lineSeparator());
        return prompt.toString();
    }
}
