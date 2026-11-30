package org.example.littleagent.runtime.service;

import com.fasterxml.jackson.databind.ObjectMapper;
import org.example.littleagent.context.AgentContext;
import org.example.littleagent.runtime.core.AgentRuntime;
import org.example.littleagent.runtime.core.Pipeline;
import org.example.littleagent.runtime.core.StepResult;
import org.example.littleagent.runtime.dto.CodingAgentResponse;
import org.example.littleagent.runtime.dto.CodingModifyResponse;
import org.example.littleagent.runtime.dto.CodingPlanResponse;
import org.example.littleagent.runtime.dto.SessionCheckpointResponse;
import org.example.littleagent.runtime.llm.LlmExecutor;
import org.example.littleagent.runtime.step.AskCodeModificationStep;
import org.example.littleagent.runtime.step.AskCodingQuestionStep;
import org.example.littleagent.runtime.step.AskTestCreationStep;
import org.example.littleagent.runtime.step.DeriveTestFilePathStep;
import org.example.littleagent.runtime.step.PlanCodeChangeStep;
import org.example.littleagent.runtime.step.ReadSelectedFileStep;
import org.example.littleagent.runtime.step.SearchCodeStep;
import org.example.littleagent.runtime.step.SelectTargetFileStep;
import org.example.littleagent.runtime.step.WriteContentToPathStep;
import org.example.littleagent.runtime.step.WriteGeneratedFileStep;
import org.example.littleagent.runtime.session.SessionCheckpoint;
import org.example.littleagent.runtime.session.SessionStore;
import org.example.littleagent.runtime.tool.SimpleCodingToolExecutor;
import org.example.littleagent.runtime.trace.ConsoleTraceRecorder;
import org.example.littleagent.runtime.plan.CodeChangePlan;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;

import java.nio.file.Path;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * 对外提供最小 Coding Agent 能力的服务层。
 */
@Service
public class CodingAgentService {

    private static final Logger log = LoggerFactory.getLogger(CodingAgentService.class);

    private static final Pattern METHOD_NAME_PATTERN = Pattern.compile("([A-Za-z_$][A-Za-z0-9_$]*)\\s*\\(");
    private static final Pattern CLASS_NAME_PATTERN = Pattern.compile("([A-Z][A-Za-z0-9_$]{2,})");
    private static final Pattern IDENTIFIER_PATTERN = Pattern.compile("([A-Za-z_$][A-Za-z0-9_$]{2,})");
    private static final Pattern TEST_CLASS_NAME_PATTERN = Pattern.compile("([A-Z][A-Za-z0-9_$]*Test)\\b");

    private final LlmExecutor llmExecutor;
    private final ObjectMapper objectMapper;
    private final SessionStore sessionStore;

    public CodingAgentService(LlmExecutor llmExecutor, ObjectMapper objectMapper, SessionStore sessionStore) {
        this.llmExecutor = llmExecutor;
        this.objectMapper = objectMapper;
        this.sessionStore = sessionStore;
    }

    public CodingAgentResponse ask(String question) {
        return ask(question, null, null, null, null);
    }

    public CodingAgentResponse ask(String question, String sessionId, String repo, String branch, String task) {
        String keyword = extractKeyword(question);
        AgentContext context = initializeContext(question, sessionId, repo, branch, task);
        log.info("coding ask start, sessionId={}, question={}, extractedKeyword={}",
                context.get("sessionId", String.class), question, keyword);

        Pipeline pipeline = new Pipeline()
                .addStep(new SearchCodeStep(keyword, 5, "searchResult"))
                .addStep(new SelectTargetFileStep("question", "searchResult", "selectedPath"))
                .addStep(new ReadSelectedFileStep("selectedPath", "fileContent", 1, 80))
                .addStep(new AskCodingQuestionStep(
                        llmExecutor,
                        "question",
                        "searchResult",
                        "fileContent",
                        "answer"
                ));

        AgentRuntime runtime = createRuntime();

        StepResult result = runtime.run(pipeline, context);
        return new CodingAgentResponse(
                result.isSuccess(),
                result.getMessage(),
                context.get("sessionId", String.class),
                question,
                context.get("answer", String.class),
                context.get("searchResult", Map.class),
                context.get("fileContent", Map.class)
        );
    }

    public CodingModifyResponse modify(String question) {
        return modify(question, null, null, null, null);
    }

    public CodingModifyResponse modify(String question, String sessionId, String repo, String branch, String task) {
        String keyword = extractKeyword(question);
        AgentContext context = initializeContext(question, sessionId, repo, branch, task);
        log.info("coding modify start, sessionId={}, question={}, extractedKeyword={}",
                context.get("sessionId", String.class), question, keyword);

        Pipeline pipeline = isTestCreationRequest(question)
                ? buildTestCreationPipeline(keyword)
                : buildCodeModificationPipeline(keyword);

        AgentRuntime runtime = createRuntime();

        StepResult result = runtime.run(pipeline, context);
        String modifiedPath = context.get("targetWritePath", String.class);
        if (modifiedPath == null) {
            Map<String, Object> fileContent = context.get("fileContent", Map.class);
            modifiedPath = fileContent == null ? null : String.valueOf(fileContent.get("path"));
        }

        return new CodingModifyResponse(
                result.isSuccess(),
                result.getMessage(),
                context.get("sessionId", String.class),
                question,
                modifiedPath,
                context.get("generatedContent", String.class),
                context.get("writeResult", Map.class)
        );
    }

    public CodingPlanResponse plan(String question) {
        return plan(question, null, null, null, null);
    }

    public CodingPlanResponse plan(String question, String sessionId, String repo, String branch, String task) {
        String keyword = extractKeyword(question);
        AgentContext context = initializeContext(question, sessionId, repo, branch, task);
        log.info("coding plan start, sessionId={}, question={}, extractedKeyword={}",
                context.get("sessionId", String.class), question, keyword);

        Pipeline pipeline = new Pipeline()
                .addStep(new SearchCodeStep(keyword, 5, "searchResult"))
                .addStep(new PlanCodeChangeStep(
                        llmExecutor,
                        objectMapper,
                        "question",
                        "searchResult",
                        "changePlan"
                ));

        AgentRuntime runtime = createRuntime();

        StepResult result = runtime.run(pipeline, context);
        return new CodingPlanResponse(
                result.isSuccess(),
                result.getMessage(),
                context.get("sessionId", String.class),
                question,
                context.get("changePlan", CodeChangePlan.class)
        );
    }

    public SessionCheckpointResponse getSessionCheckpoint(String sessionId) {
        Optional<SessionCheckpoint> checkpoint = sessionStore.findBySessionId(sessionId);
        if (checkpoint.isEmpty()) {
            return new SessionCheckpointResponse(false, "未找到 session checkpoint", sessionId, null);
        }
        return new SessionCheckpointResponse(true, "已加载 session checkpoint", sessionId, checkpoint.get());
    }

    private AgentRuntime createRuntime() {
        return new AgentRuntime(
                new SimpleCodingToolExecutor(Path.of(".")),
                new ConsoleTraceRecorder(),
                sessionStore
        );
    }

    private AgentContext initializeContext(String question, String sessionId, String repo, String branch, String task) {
        String actualSessionId = normalizeSessionId(sessionId);
        AgentContext context = sessionStore.findBySessionId(actualSessionId)
                .map(this::restoreContext)
                .orElseGet(AgentContext::new);

        context.set("sessionId", actualSessionId);
        context.set("question", question);
        context.set("task", task == null || task.isBlank() ? question : task);
        if (repo != null && !repo.isBlank()) {
            context.set("repo", repo);
        }
        if (branch != null && !branch.isBlank()) {
            context.set("branch", branch);
        }
        return context;
    }

    private AgentContext restoreContext(SessionCheckpoint checkpoint) {
        AgentContext context = new AgentContext();
        context.putAll(checkpoint.context());
        context.set("sessionId", checkpoint.sessionId());
        if (checkpoint.repo() != null && !checkpoint.repo().isBlank()) {
            context.set("repo", checkpoint.repo());
        }
        if (checkpoint.branch() != null && !checkpoint.branch().isBlank()) {
            context.set("branch", checkpoint.branch());
        }
        context.set("task", checkpoint.task());
        if (!checkpoint.findings().isEmpty()) {
            context.set("findings", checkpoint.findings());
        }
        if (!checkpoint.plannedPatch().isEmpty()) {
            context.set("plannedPatch", checkpoint.plannedPatch());
        }
        return context;
    }

    private String normalizeSessionId(String sessionId) {
        if (sessionId == null || sessionId.isBlank()) {
            return UUID.randomUUID().toString();
        }
        return sessionId;
    }

    private Pipeline buildCodeModificationPipeline(String keyword) {
        return new Pipeline()
                .addStep(new SearchCodeStep(keyword, 5, "searchResult"))
                .addStep(new SelectTargetFileStep("question", "searchResult", "selectedPath"))
                .addStep(new ReadSelectedFileStep("selectedPath", "fileContent"))
                .addStep(new AskCodeModificationStep(
                        llmExecutor,
                        "question",
                        "fileContent",
                        "generatedContent"
                ))
                .addStep(new WriteGeneratedFileStep(
                        "fileContent",
                        "generatedContent",
                        "writeResult"
                ));
    }

    private Pipeline buildTestCreationPipeline(String keyword) {
        return new Pipeline()
                .addStep(new SearchCodeStep(keyword, 5, "searchResult"))
                .addStep(new SelectTargetFileStep("question", "searchResult", "selectedPath"))
                .addStep(new ReadSelectedFileStep("selectedPath", "fileContent"))
                .addStep(new DeriveTestFilePathStep("selectedPath", "targetWritePath"))
                .addStep(new AskTestCreationStep(
                        llmExecutor,
                        "question",
                        "fileContent",
                        "targetWritePath",
                        "generatedContent"
                ))
                .addStep(new WriteContentToPathStep(
                        "targetWritePath",
                        "generatedContent",
                        "writeResult"
                ));
    }

    private boolean isTestCreationRequest(String question) {
        if (question == null) {
            return false;
        }
        String lowerQuestion = question.toLowerCase(Locale.ROOT);
        boolean mentionsTestClass = question.contains("测试类")
                || lowerQuestion.contains("test class");
        boolean mentionsCreateAction = question.contains("创建")
                || question.contains("新建")
                || question.contains("新增")
                || question.contains("生成")
                || question.contains("编写")
                || question.contains("写一个")
                || question.contains("写个")
                || lowerQuestion.contains("create")
                || lowerQuestion.contains("generate")
                || lowerQuestion.contains("write");

        return mentionsTestClass
                && mentionsCreateAction
                && !mentionsExistingTestClass(question);
    }

    private boolean mentionsExistingTestClass(String question) {
        if (question == null || question.isBlank()) {
            return false;
        }
        return TEST_CLASS_NAME_PATTERN.matcher(question).find();
    }

    private String extractKeyword(String question) {
        if (question == null || question.isBlank()) {
            return "ToolExecutor";
        }

        String preferredClassName = extractFirstMatch(CLASS_NAME_PATTERN, question);
        if (preferredClassName != null) {
            return preferredClassName;
        }

        String methodName = extractFirstMatch(METHOD_NAME_PATTERN, question);
        if (methodName != null) {
            return methodName;
        }

        String identifier = extractIdentifierFallback(question);
        if (identifier != null) {
            return identifier;
        }

        return question;
    }

    private String extractFirstMatch(Pattern pattern, String question) {
        Matcher matcher = pattern.matcher(question);
        while (matcher.find()) {
            String candidate = matcher.group(1);
            if (candidate != null && !candidate.isBlank()) {
                return candidate;
            }
        }
        return null;
    }

    private String extractIdentifierFallback(String question) {
        Matcher matcher = IDENTIFIER_PATTERN.matcher(question);
        while (matcher.find()) {
            String candidate = matcher.group(1);
            if (candidate == null || candidate.isBlank()) {
                continue;
            }
            if (candidate.chars().noneMatch(Character::isUpperCase)
                    && candidate.chars().noneMatch(Character::isLowerCase)) {
                continue;
            }
            if ("String".equals(candidate)
                    || "int".equals(candidate)
                    || "long".equals(candidate)
                    || "boolean".equals(candidate)) {
                continue;
            }
            return candidate;
        }
        return null;
    }
}
