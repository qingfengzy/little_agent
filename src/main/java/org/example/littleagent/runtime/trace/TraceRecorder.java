package org.example.littleagent.runtime.trace;

import org.example.littleagent.context.AgentContext;
import org.example.littleagent.runtime.core.Pipeline;
import org.example.littleagent.runtime.core.Step;
import org.example.littleagent.runtime.core.StepResult;

/**
 * 运行轨迹记录器，负责记录 Runtime 执行过程中的关键事件。
 * <p>
 * 最小版本只定义统一记录接口，具体输出到控制台、日志框架或链路系统由实现类决定。
 */
public interface TraceRecorder {

    /**
     * 记录一次运行开始。
     *
     * @param pipeline 当前执行的流水线
     * @param context 当前运行上下文
     */
    void recordRunStart(Pipeline pipeline, AgentContext context);

    /**
     * 记录某个步骤开始执行。
     *
     * @param step 当前步骤
     * @param context 当前运行上下文
     */
    void recordStepStart(Step step, AgentContext context);

    /**
     * 记录某个步骤执行结束。
     *
     * @param step 当前步骤
     * @param result 步骤结果
     * @param context 当前运行上下文
     */
    void recordStepEnd(Step step, StepResult result, AgentContext context);

    /**
     * 记录某个步骤执行异常。
     *
     * @param step 当前步骤
     * @param exception 执行异常
     * @param context 当前运行上下文
     */
    void recordStepError(Step step, Exception exception, AgentContext context);

    /**
     * 记录一次运行结束。
     *
     * @param result 最终结果
     * @param context 当前运行上下文
     */
    void recordRunEnd(StepResult result, AgentContext context);
}
