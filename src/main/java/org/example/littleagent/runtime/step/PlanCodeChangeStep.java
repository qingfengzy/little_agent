package org.example.littleagent.runtime.step;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.example.littleagent.context.AgentContext;
import org.example.littleagent.runtime.core.Step;
import org.example.littleagent.runtime.core.StepResult;
import org.example.littleagent.runtime.llm.LlmExecutor;
import org.example.littleagent.runtime.plan.CodeChangePlan;

import java.util.List;
import java.util.Map;
import java.util.Objects;

/**
 * 先让 LLM 产出结构化的多文件变更计划。
 */
public class PlanCodeChangeStep implements Step {

    private final LlmExecutor llmExecutor;
    private final ObjectMapper objectMapper;
    private final String questionKey;
    private final String searchResultKey;
    private final String outputKey;

    public PlanCodeChangeStep(
            LlmExecutor llmExecutor,
            ObjectMapper objectMapper,
            String questionKey,
            String searchResultKey,
            String outputKey
    ) {
        this.llmExecutor = Objects.requireNonNull(llmExecutor, "llmExecutor must not be null");
        this.objectMapper = Objects.requireNonNull(objectMapper, "objectMapper must not be null");
        this.questionKey = Objects.requireNonNull(questionKey, "questionKey must not be null");
        this.searchResultKey = Objects.requireNonNull(searchResultKey, "searchResultKey must not be null");
        this.outputKey = Objects.requireNonNull(outputKey, "outputKey must not be null");
    }

    @Override
    public String getName() {
        return "planCodeChangeStep";
    }

    @Override
    @SuppressWarnings("unchecked")
    public StepResult execute(AgentContext context) {
        String question = context.get(questionKey, String.class);
        if (question == null || question.isBlank()) {
            return StepResult.fail("question is missing");
        }

        Map<String, Object> searchResult = context.get(searchResultKey, Map.class);
        List<?> matches = searchResult == null
                ? List.of()
                : (List<?>) searchResult.getOrDefault("matches", List.of());

        String prompt = buildPrompt(question, matches);
        String rawAnswer = llmExecutor.ask(prompt);

        try {
            CodeChangePlan plan = objectMapper.readValue(stripMarkdownFence(rawAnswer), CodeChangePlan.class);
            context.set(outputKey, plan);
            return StepResult.end("code change plan generated", plan);
        } catch (JsonProcessingException exception) {
            return StepResult.fail("failed to parse code change plan: " + exception.getOriginalMessage());
        }
    }

    private String buildPrompt(String question, List<?> matches) {
        StringBuilder prompt = new StringBuilder();
        prompt.append("你是一个资深 Java 架构师和编码助手。").append(System.lineSeparator());
        prompt.append("请先为用户需求生成一个最小可行的多文件变更计划。").append(System.lineSeparator());
        prompt.append("只输出 JSON，不要输出解释，不要输出 Markdown 代码块。").append(System.lineSeparator());
        prompt.append("输出格式必须严格如下:").append(System.lineSeparator());
        prompt.append("{\"changes\":[{\"action\":\"CREATE|MODIFY\",\"path\":\"src/.../*.java\",\"description\":\"...\"}]}").append(System.lineSeparator());
        prompt.append("path 必须是项目内相对路径，description 用一句中文描述该文件要做什么。").append(System.lineSeparator());
        prompt.append("如果一个功能需要多个 Java 文件，请把每个文件都列出来。").append(System.lineSeparator());
        prompt.append("优先保持最小改动，不要规划无关文件。").append(System.lineSeparator());
        prompt.append(System.lineSeparator());
        prompt.append("用户需求:").append(System.lineSeparator());
        prompt.append(question).append(System.lineSeparator());

        if (!matches.isEmpty()) {
            prompt.append(System.lineSeparator());
            prompt.append("当前检索到的候选文件:").append(System.lineSeparator());
            for (Object match : matches) {
                prompt.append("- ").append(match).append(System.lineSeparator());
            }
        }
        return prompt.toString();
    }

    private String stripMarkdownFence(String rawAnswer) {
        String trimmed = rawAnswer == null ? "" : rawAnswer.trim();
        if (!trimmed.startsWith("```")) {
            return trimmed;
        }

        int firstLineBreak = trimmed.indexOf('\n');
        if (firstLineBreak < 0) {
            return trimmed.replace("```", "").trim();
        }

        String withoutHeader = trimmed.substring(firstLineBreak + 1);
        int lastFence = withoutHeader.lastIndexOf("```");
        if (lastFence >= 0) {
            return withoutHeader.substring(0, lastFence).trim();
        }
        return withoutHeader.trim();
    }
}
