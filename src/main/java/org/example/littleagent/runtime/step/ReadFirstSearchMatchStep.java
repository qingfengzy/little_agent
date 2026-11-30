package org.example.littleagent.runtime.step;

import org.example.littleagent.context.AgentContext;
import org.example.littleagent.runtime.core.Step;
import org.example.littleagent.runtime.core.StepResult;
import org.example.littleagent.runtime.tool.ToolCall;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * 从 search_code 结果里取第一个命中文件，再请求执行 read_file。
 */
public class ReadFirstSearchMatchStep implements Step {

    private final String searchResultKey;
    private final String outputKey;
    private final Integer startLine;
    private final Integer endLine;

    public ReadFirstSearchMatchStep(String searchResultKey, String outputKey) {
        this(searchResultKey, outputKey, null, null);
    }

    public ReadFirstSearchMatchStep(String searchResultKey, String outputKey, int startLine, int endLine) {
        this(searchResultKey, outputKey, Integer.valueOf(startLine), Integer.valueOf(endLine));
    }

    private ReadFirstSearchMatchStep(String searchResultKey, String outputKey, Integer startLine, Integer endLine) {
        this.searchResultKey = searchResultKey;
        this.outputKey = outputKey;
        this.startLine = startLine;
        this.endLine = endLine;
    }

    @Override
    public String getName() {
        return "readFirstSearchMatchStep";
    }

    @Override
    @SuppressWarnings("unchecked")
    public StepResult execute(AgentContext context) {
        Map<String, Object> searchResult = context.get(searchResultKey, Map.class);
        if (searchResult == null) {
            return StepResult.fail("search result not found: " + searchResultKey);
        }

        Object matchesObject = searchResult.get("matches");
        if (!(matchesObject instanceof List<?> matches) || matches.isEmpty()) {
            return StepResult.fail("search result has no matches");
        }

        String path = String.valueOf(matches.get(0));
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
