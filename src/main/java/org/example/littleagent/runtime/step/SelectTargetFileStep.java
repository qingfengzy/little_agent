package org.example.littleagent.runtime.step;

import org.example.littleagent.context.AgentContext;
import org.example.littleagent.runtime.core.Step;
import org.example.littleagent.runtime.core.StepResult;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

/**
 * 按规则从搜索结果中选择最可能的目标文件。
 */
public class SelectTargetFileStep implements Step {

    private final String questionKey;
    private final String searchResultKey;
    private final String selectedPathKey;

    public SelectTargetFileStep(String questionKey, String searchResultKey, String selectedPathKey) {
        this.questionKey = questionKey;
        this.searchResultKey = searchResultKey;
        this.selectedPathKey = selectedPathKey;
    }

    @Override
    public String getName() {
        return "selectTargetFileStep";
    }

    @Override
    @SuppressWarnings("unchecked")
    public StepResult execute(AgentContext context) {
        String question = context.get(questionKey, String.class);
        Map<String, Object> searchResult = context.get(searchResultKey, Map.class);
        if (question == null || question.isBlank()) {
            return StepResult.fail("question is missing");
        }
        if (searchResult == null) {
            return StepResult.fail("search result not found: " + searchResultKey);
        }

        Object matchesObject = searchResult.get("matches");
        if (!(matchesObject instanceof List<?> rawMatches) || rawMatches.isEmpty()) {
            return StepResult.fail("search result has no matches");
        }

        List<String> matches = new ArrayList<>();
        for (Object rawMatch : rawMatches) {
            matches.add(String.valueOf(rawMatch));
        }

        String selectedPath = selectPath(question, matches);
        context.set(selectedPathKey, selectedPath);
        return StepResult.success("target file selected", selectedPath);
    }

    private String selectPath(String question, List<String> matches) {
        String expectedFileName = extractExpectedFileName(question);
        boolean preferFileName = containsStructureHint(question);

        if (expectedFileName != null) {
            for (String match : matches) {
                if (match.endsWith("/" + expectedFileName) || match.endsWith("\\" + expectedFileName)) {
                    return match;
                }
            }
        }

        if (preferFileName && expectedFileName != null) {
            for (String match : matches) {
                if (match.contains(expectedFileName.replace(".java", ""))) {
                    return match;
                }
            }
        }

        return matches.get(0);
    }

    private String extractExpectedFileName(String question) {
        for (String token : splitTokens(question)) {
            if (token.endsWith(".java")) {
                return token;
            }
            if (Character.isUpperCase(token.charAt(0))) {
                return token + ".java";
            }
        }
        return null;
    }

    private boolean containsStructureHint(String question) {
        return question.contains("接口")
                || question.contains("类")
                || question.contains("controller")
                || question.contains("Controller")
                || question.contains("service")
                || question.contains("Service")
                || question.contains("step")
                || question.contains("Step");
    }

    private List<String> splitTokens(String question) {
        String normalized = question.replace('，', ' ')
                .replace('。', ' ')
                .replace('：', ' ')
                .replace('（', ' ')
                .replace('）', ' ')
                .replace('(', ' ')
                .replace(')', ' ')
                .replace(',', ' ')
                .replace(':', ' ');
        String[] parts = normalized.split("\\s+");
        List<String> tokens = new ArrayList<>();
        for (String part : parts) {
            if (!part.isBlank()) {
                tokens.add(part.trim());
            }
        }
        return tokens;
    }
}
