package org.example.littleagent.runtime.tool;

import org.example.littleagent.context.AgentContext;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.stream.Stream;

/**
 * 面向 Coding Agent 的最小工具执行器。
 * <p>
 * 当前只支持：
 * - search_code: 根据关键词搜索代码文件路径
 * - read_file: 读取文件内容
 * - write_file: 覆盖写入文件内容
 */
public class SimpleCodingToolExecutor implements ToolExecutor {

    private static final Logger log = LoggerFactory.getLogger(SimpleCodingToolExecutor.class);

    private static final Set<String> SEARCHABLE_EXTENSIONS = Set.of(
            ".java", ".xml", ".yml", ".yaml", ".properties", ".md", ".txt", ".json"
    );

    private final Path workspaceRoot;

    public SimpleCodingToolExecutor(Path workspaceRoot) {
        Objects.requireNonNull(workspaceRoot, "workspaceRoot must not be null");
        this.workspaceRoot = workspaceRoot.toAbsolutePath().normalize();
    }

    @Override
    public Object execute(String toolName, Map<String, Object> input, AgentContext context) {
        Objects.requireNonNull(toolName, "toolName must not be null");
        Objects.requireNonNull(input, "input must not be null");
        Objects.requireNonNull(context, "context must not be null");

        log.info("tool execute start, toolName={}, input={}", toolName, input);

        Object result = switch (toolName) {
            case "search_code" -> searchCode(input);
            case "read_file" -> readFile(input);
            case "write_file" -> writeFile(input);
            default -> throw new UnsupportedOperationException("unsupported tool: " + toolName);
        };

        log.info("tool execute end, toolName={}, result={}", toolName, result);
        return result;
    }

    private Map<String, Object> searchCode(Map<String, Object> input) {
        String keyword = readRequiredString(input, "keyword", "query");
        String question = readOptionalString(input, "question");
        int limit = readLimit(input);
        List<ScoredMatch> scoredMatches = new ArrayList<>();

        log.info("search_code scanning workspace, keyword={}, question={}, limit={}, workspaceRoot={}",
                keyword, question, limit, workspaceRoot);

        try (Stream<Path> stream = Files.walk(workspaceRoot)) {
            stream.filter(Files::isRegularFile)
                    .filter(this::isSearchableFile)
                    .sorted(Comparator.naturalOrder())
                    .forEach(path -> {
                        Path relativePath = workspaceRoot.relativize(path);
                        String normalizedPath = relativePath.toString().replace('\\', '/');
                        int score = calculateMatchScore(path, normalizedPath, keyword, question);
                        if (score > 0) {
                            scoredMatches.add(new ScoredMatch(normalizedPath, score));
                        }
                    });
        } catch (IOException exception) {
            throw new IllegalStateException("search_code failed: " + exception.getMessage(), exception);
        }

        scoredMatches.sort(Comparator
                .comparingInt(ScoredMatch::score)
                .reversed()
                .thenComparing(ScoredMatch::path));

        List<String> matches = scoredMatches.stream()
                .limit(limit)
                .map(ScoredMatch::path)
                .toList();

        Map<String, Object> result = new LinkedHashMap<>();
        result.put("tool", "search_code");
        result.put("keyword", keyword);
        result.put("count", matches.size());
        result.put("matches", matches);
        log.info("search_code matched {} file(s): {}", matches.size(), matches);
        return result;
    }

    private Map<String, Object> readFile(Map<String, Object> input) {
        String rawPath = readRequiredString(input, "path");
        Path resolvedPath = workspaceRoot.resolve(rawPath).normalize();
        if (!resolvedPath.startsWith(workspaceRoot)) {
            throw new IllegalArgumentException("path must stay inside workspace");
        }
        if (!Files.exists(resolvedPath) || !Files.isRegularFile(resolvedPath)) {
            throw new IllegalArgumentException("file does not exist: " + rawPath);
        }

        log.info("read_file opening file, path={}", workspaceRoot.relativize(resolvedPath).toString().replace('\\', '/'));

        try {
            List<String> lines = Files.readAllLines(resolvedPath, StandardCharsets.UTF_8);
            int startLine = readOptionalLine(input, "startLine", 1);
            if (startLine < 1 || startLine > lines.size()) {
                throw new IllegalArgumentException("invalid line range");
            }
            int endLine = Math.min(readOptionalLine(input, "endLine", lines.size()), lines.size());
            if (endLine < startLine) {
                throw new IllegalArgumentException("invalid line range");
            }

            String content = String.join(System.lineSeparator(), lines.subList(startLine - 1, endLine));
            Map<String, Object> result = new LinkedHashMap<>();
            result.put("tool", "read_file");
            result.put("path", workspaceRoot.relativize(resolvedPath).toString().replace('\\', '/'));
            result.put("startLine", startLine);
            result.put("endLine", endLine);
            result.put("content", content);
            log.info("read_file loaded lines {}-{} from {}", startLine, endLine, result.get("path"));
            return result;
        } catch (IOException exception) {
            throw new IllegalStateException("read_file failed: " + exception.getMessage(), exception);
        }
    }

    private Map<String, Object> writeFile(Map<String, Object> input) {
        String rawPath = readRequiredString(input, "path");
        String content = readRequiredString(input, "content");
        Path resolvedPath = workspaceRoot.resolve(rawPath).normalize();
        if (!resolvedPath.startsWith(workspaceRoot)) {
            throw new IllegalArgumentException("path must stay inside workspace");
        }

        try {
            if (resolvedPath.getParent() != null) {
                Files.createDirectories(resolvedPath.getParent());
            }
            Files.writeString(resolvedPath, content, StandardCharsets.UTF_8);

            Map<String, Object> result = new LinkedHashMap<>();
            result.put("tool", "write_file");
            result.put("path", workspaceRoot.relativize(resolvedPath).toString().replace('\\', '/'));
            result.put("written", true);
            result.put("contentLength", content.length());
            log.info("write_file wrote {} chars to {}", content.length(), result.get("path"));
            return result;
        } catch (IOException exception) {
            throw new IllegalStateException("write_file failed: " + exception.getMessage(), exception);
        }
    }

    private boolean isSearchableFile(Path path) {
        String normalizedPath = workspaceRoot.relativize(path).toString().replace('\\', '/');
        if (normalizedPath.startsWith(".git/")
                || normalizedPath.startsWith("target/")
                || normalizedPath.startsWith(".idea/")) {
            return false;
        }

        String fileName = path.getFileName().toString();
        for (String extension : SEARCHABLE_EXTENSIONS) {
            if (fileName.endsWith(extension)) {
                return true;
            }
        }
        return false;
    }

    private int calculateMatchScore(Path path, String normalizedPath, String keyword, String question) {
        String lowerKeyword = keyword.toLowerCase();
        String fileName = path.getFileName().toString();
        String lowerFileName = fileName.toLowerCase();
        String lowerPath = normalizedPath.toLowerCase();
        int score = 0;

        if (lowerFileName.equals(lowerKeyword + ".java")
                || lowerFileName.equals(lowerKeyword)) {
            score = Math.max(score, 300);
        }
        if (lowerFileName.startsWith(lowerKeyword + ".")) {
            score = Math.max(score, 250);
        }
        if (lowerFileName.contains(lowerKeyword)) {
            score = Math.max(score, 200);
        }
        if (lowerPath.contains("/" + lowerKeyword + ".java")
                || lowerPath.endsWith("/" + lowerKeyword)) {
            score = Math.max(score, 180);
        }
        if (lowerPath.contains(lowerKeyword)) {
            score = Math.max(score, 120);
        }
        if (fileContains(path, keyword)) {
            score = Math.max(score, 40);
        }
        if (score == 0) {
            return 0;
        }

        score += scoreBySourcePath(lowerPath);
        score += scoreByQuestionHints(path, lowerPath, question);
        return score;
    }

    private int scoreBySourcePath(String lowerPath) {
        if (lowerPath.startsWith("src/main/java/")) {
            return 20;
        }
        if (lowerPath.startsWith("src/test/java/")) {
            return -20;
        }
        return 0;
    }

    private int scoreByQuestionHints(Path path, String lowerPath, String question) {
        if (question == null || question.isBlank()) {
            return 0;
        }

        String lowerQuestion = question.toLowerCase();
        int score = 0;

        if ((lowerQuestion.contains("默认方法") || lowerQuestion.contains("接口"))
                && fileContains(path, "interface ")
                && fileContains(path, "default ")) {
            score += 120;
        }

        if ((lowerQuestion.contains("默认方法") || lowerQuestion.contains("接口"))
                && lowerPath.endsWith("application.java")
                && !lowerQuestion.contains("application")) {
            score -= 80;
        }

        if (lowerQuestion.contains("测试类") && lowerPath.startsWith("src/test/java/")) {
            score -= 60;
        }

        return score;
    }

    private boolean fileContains(Path path, String keyword) {
        try {
            String content = Files.readString(path, StandardCharsets.UTF_8);
            return content.contains(keyword);
        } catch (IOException exception) {
            return false;
        }
    }

    private String readRequiredString(Map<String, Object> input, String... keys) {
        for (String key : keys) {
            Object value = input.get(key);
            if (value instanceof String text && !text.isBlank()) {
                return text;
            }
        }
        throw new IllegalArgumentException("missing required string input: " + String.join(" or ", keys));
    }

    private String readOptionalString(Map<String, Object> input, String key) {
        Object value = input.get(key);
        if (value instanceof String text && !text.isBlank()) {
            return text;
        }
        return null;
    }

    private int readLimit(Map<String, Object> input) {
        Object value = input.get("limit");
        if (value == null) {
            return 10;
        }
        if (value instanceof Number number) {
            int limit = number.intValue();
            if (limit < 1) {
                throw new IllegalArgumentException("limit must be greater than 0");
            }
            return limit;
        }
        throw new IllegalArgumentException("limit must be a number");
    }

    private int readOptionalLine(Map<String, Object> input, String key, int defaultValue) {
        Object value = input.get(key);
        if (value == null) {
            return defaultValue;
        }
        if (value instanceof Number number) {
            return number.intValue();
        }
        throw new IllegalArgumentException(key + " must be a number");
    }

    private record ScoredMatch(String path, int score) {
    }
}
