package org.example.littleagent.runtime.trace;

import org.example.littleagent.context.AgentContext;
import org.example.littleagent.runtime.core.Pipeline;
import org.example.littleagent.runtime.core.Step;
import org.example.littleagent.runtime.core.StepResult;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * 基于控制台日志的 TraceRecorder 实现。
 * <p>
 * 这是最小可运行版本，便于先观察 Runtime 的执行过程。
 */
public class ConsoleTraceRecorder implements TraceRecorder {

    private static final Logger log = LoggerFactory.getLogger(ConsoleTraceRecorder.class);

    @Override
    public void recordRunStart(Pipeline pipeline, AgentContext context) {
        log.info("runtime start, stepCount={}, context={}", pipeline.size(), context.asMap());
    }

    @Override
    public void recordStepStart(Step step, AgentContext context) {
        log.info("step start, stepName={}, context={}", step.getName(), context.asMap());
    }

    @Override
    public void recordStepEnd(Step step, StepResult result, AgentContext context) {
        log.info("step end, stepName={}, result={}, context={}", step.getName(), result, context.asMap());
    }

    @Override
    public void recordStepError(Step step, Exception exception, AgentContext context) {
        log.error("step error, stepName={}, context={}", step.getName(), context.asMap(), exception);
    }

    @Override
    public void recordRunEnd(StepResult result, AgentContext context) {
        log.info("runtime end, result={}, context={}", result, context.asMap());
    }
}
