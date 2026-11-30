package org.example.littleagent.runtime.step;

import org.example.littleagent.context.AgentContext;
import org.example.littleagent.runtime.core.Step;
import org.example.littleagent.runtime.core.StepResult;
import org.example.littleagent.runtime.tool.ToolCall;

import java.util.LinkedHashMap;
import java.util.Map;

/**
 * 请求执行 search_code 工具的最小 Step。
 */
public class SearchCodeStep implements Step {

    private final String keyword;
    private final int limit;
    private final String outputKey;

    public SearchCodeStep(String keyword, int limit, String outputKey) {
        this.keyword = keyword;
        this.limit = limit;
        this.outputKey = outputKey;
    }

    @Override
    public String getName() {
        return "searchCodeStep";
    }

    @Override
    public StepResult execute(AgentContext context) {
        Map<String, Object> input = new LinkedHashMap<>();
        input.put("keyword", keyword);
        input.put("limit", limit);
        String question = context.get("question", String.class);
        if (question != null && !question.isBlank()) {
            input.put("question", question);
        }

        return StepResult.tool(
                ToolCall.of("search_code")
                        .setInput(input)
                        .setOutputKey(outputKey)
        );
    }
}
