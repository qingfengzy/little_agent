package org.example.littleagent.runtime.core;

import org.example.littleagent.context.AgentContext;

/**
 * Agent 流水线中的一个可执行步骤。
 */
public interface Step {

    /**
     * 返回步骤名称，方便日志追踪和调试定位。
     *
     * @return 步骤名称
     */
    String getName();

    /**
     * 执行当前步骤。
     *
     * @param context 在多个 Step 之间共享的上下文
     * @return 当前步骤的执行结果
     */
    StepResult execute(AgentContext context);
}
