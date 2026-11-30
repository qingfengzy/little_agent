package org.example.littleagent.runtime.core;

import org.example.littleagent.context.AgentContext;
import org.example.littleagent.runtime.plan.CodeChangePlan;
import org.example.littleagent.runtime.plan.FileChange;
import org.example.littleagent.runtime.session.SessionCheckpoint;
import org.example.littleagent.runtime.session.SessionStatus;
import org.example.littleagent.runtime.session.SessionStore;
import org.example.littleagent.runtime.tool.ToolCall;
import org.example.littleagent.runtime.tool.ToolExecutor;
import org.example.littleagent.runtime.trace.TraceRecorder;

import java.time.Instant;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;

/**
 * Agent 运行时执行引擎，负责驱动 Pipeline 顺序执行。
 * <p>
 * 最小版本只提供串行执行能力，并统一处理日志记录、停止条件和异常兜底。
 */
public class AgentRuntime {

    private final ToolExecutor toolExecutor;
    private final TraceRecorder traceRecorder;
    private final SessionStore sessionStore;

    public AgentRuntime(ToolExecutor toolExecutor, TraceRecorder traceRecorder) {
        this(toolExecutor, traceRecorder, null);
    }

    public AgentRuntime(ToolExecutor toolExecutor, TraceRecorder traceRecorder, SessionStore sessionStore) {
        this.toolExecutor = Objects.requireNonNull(toolExecutor, "toolExecutor must not be null");
        this.traceRecorder = Objects.requireNonNull(traceRecorder, "traceRecorder must not be null");
        this.sessionStore = sessionStore;
    }

    public StepResult run(Pipeline pipeline, AgentContext context) {
        Objects.requireNonNull(pipeline, "pipeline must not be null");
        Objects.requireNonNull(context, "context must not be null");

        StepResult finalResult = StepResult.end("pipeline has no steps");
        String currentAction = "runtime:start";
        updateActionState(context, currentAction, resolveNextAction(pipeline, 0));
        traceRecorder.recordRunStart(pipeline, context);
        checkpoint(context, SessionStatus.RUNNING, null);

        try {
            if (pipeline.isEmpty()) {
                return finalResult;
            }

            for (int index = 0; index < pipeline.getSteps().size(); index++) {
                Step step = pipeline.getSteps().get(index);
                updateActionState(context, step.getName(), resolveNextAction(pipeline, index + 1));
                traceRecorder.recordStepStart(step, context);

                try {
                    StepResult stepResult = step.execute(context);
                    if (stepResult == null) {
                        stepResult = StepResult.fail("step '" + step.getName() + "' returned null result");
                    }

                    if (stepResult.isToolCall()) {
                        stepResult = handleToolCall(stepResult.getToolCall(), context);
                    }

                    finalResult = stepResult;
                    context.set("lastStepResult", stepResult);
                    traceRecorder.recordStepEnd(step, stepResult, context);
                    checkpoint(context, SessionStatus.RUNNING, null);

                    if (stepResult.shouldStop() || stepResult.isFailed()) {
                        return stepResult;
                    }
                } catch (Exception exception) {
                    traceRecorder.recordStepError(step, exception, context);
                    finalResult = StepResult.fail(buildStepErrorMessage(step, exception));
                    context.set("lastStepResult", finalResult);
                    updateActionState(context, step.getName(), "retry:" + step.getName());
                    checkpoint(context, SessionStatus.FAILED, exception.getMessage());
                    return finalResult;
                }
            }

            return finalResult;
        } finally {
            String nextAction = finalResult.isFailed()
                    ? Optional.ofNullable(context.get("nextAction", String.class)).orElse("retry")
                    : "complete";
            updateActionState(context, currentActionFromResult(context, finalResult), nextAction);
            checkpoint(context, finalResult.isFailed() ? SessionStatus.FAILED : SessionStatus.COMPLETED, finalResult.isFailed() ? finalResult.getMessage() : null);
            traceRecorder.recordRunEnd(finalResult, context);
        }
    }

    private String buildStepErrorMessage(Step step, Exception exception) {
        String reason = exception.getMessage();
        if (reason == null || reason.isBlank()) {
            reason = exception.getClass().getSimpleName();
        }
        return "step '" + step.getName() + "' execution failed: " + reason;
    }

    private StepResult handleToolCall(ToolCall toolCall, AgentContext context) {
        Object toolResult = toolExecutor.execute(toolCall.getToolName(), toolCall.getInput(), context);
        context.set("lastToolCall", toolCall);
        context.set("lastToolResult", toolResult);
        context.set("lastAction", "tool:" + toolCall.getToolName());
        if (toolCall.getOutputKey() != null) {
            context.set(toolCall.getOutputKey(), toolResult);
        }
        return StepResult.success("tool executed: " + toolCall.getToolName(), toolResult);
    }

    private void checkpoint(AgentContext context, SessionStatus status, String lastError) {
        if (sessionStore == null) {
            return;
        }

        String sessionId = context.get("sessionId", String.class);
        if (sessionId == null || sessionId.isBlank()) {
            return;
        }

        SessionCheckpoint checkpoint = new SessionCheckpoint(
                sessionId,
                context.get("repo", String.class),
                context.get("branch", String.class),
                resolveTask(context),
                extractCurrentFiles(context),
                extractStringList(context.get("findings")),
                extractPlannedPatch(context),
                context.get("lastAction", String.class),
                context.get("nextAction", String.class),
                status,
                lastError,
                new LinkedHashMap<>(context.asMap()),
                Instant.now().toString()
        );
        sessionStore.save(checkpoint);
    }

    private String resolveTask(AgentContext context) {
        String task = context.get("task", String.class);
        if (task != null && !task.isBlank()) {
            return task;
        }
        String question = context.get("question", String.class);
        return question == null || question.isBlank() ? "unknown-task" : question;
    }

    private List<String> extractCurrentFiles(AgentContext context) {
        LinkedHashSet<String> files = new LinkedHashSet<>();
        addIfPresent(files, context.get("selectedPath", String.class));
        addIfPresent(files, context.get("targetWritePath", String.class));

        Object fileContent = context.get("fileContent");
        if (fileContent instanceof Map<?, ?> fileContentMap) {
            addIfPresent(files, String.valueOf(fileContentMap.get("path")));
        }

        Object writeResult = context.get("writeResult");
        if (writeResult instanceof Map<?, ?> writeResultMap) {
            addIfPresent(files, String.valueOf(writeResultMap.get("path")));
        }

        Object planObject = context.get("changePlan");
        if (planObject instanceof CodeChangePlan plan) {
            for (FileChange change : plan.changes()) {
                addIfPresent(files, change.path());
            }
        }

        return new ArrayList<>(files);
    }

    private List<String> extractPlannedPatch(AgentContext context) {
        Object plannedPatch = context.get("plannedPatch");
        if (plannedPatch != null) {
            return extractStringList(plannedPatch);
        }

        Object planObject = context.get("changePlan");
        if (planObject instanceof CodeChangePlan plan) {
            return plan.changes().stream()
                    .map(FileChange::description)
                    .toList();
        }
        return List.of();
    }

    private List<String> extractStringList(Object rawValue) {
        if (!(rawValue instanceof List<?> list)) {
            return List.of();
        }

        List<String> values = new ArrayList<>();
        for (Object item : list) {
            if (item != null) {
                values.add(String.valueOf(item));
            }
        }
        return values;
    }

    private void addIfPresent(LinkedHashSet<String> files, String candidate) {
        if (candidate == null || candidate.isBlank() || "null".equals(candidate)) {
            return;
        }
        files.add(candidate);
    }

    private void updateActionState(AgentContext context, String lastAction, String nextAction) {
        context.set("lastAction", lastAction);
        if (nextAction == null || nextAction.isBlank()) {
            context.remove("nextAction");
            return;
        }
        context.set("nextAction", nextAction);
    }

    private String resolveNextAction(Pipeline pipeline, int nextIndex) {
        if (pipeline.getSteps().size() <= nextIndex) {
            return "complete";
        }
        return pipeline.getSteps().get(nextIndex).getName();
    }

    private String currentActionFromResult(AgentContext context, StepResult finalResult) {
        return Optional.ofNullable(context.get("lastAction", String.class))
                .filter(action -> !action.isBlank())
                .orElseGet(() -> finalResult.isFailed() ? "runtime:failed" : "runtime:completed");
    }
}
