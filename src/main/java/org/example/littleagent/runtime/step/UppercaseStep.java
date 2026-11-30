package org.example.littleagent.runtime.step;

import org.example.littleagent.context.AgentContext;
import org.example.littleagent.runtime.core.Step;
import org.example.littleagent.runtime.core.StepResult;

/**
 * 一个最小的演示 Step。
 * <p>
 * 从上下文读取 input，转换为大写后写入 output。
 */
public class UppercaseStep implements Step {

    @Override
    public String getName() {
        return "uppercaseStep";
    }

    @Override
    public StepResult execute(AgentContext context) {
        String input = context.get("input", String.class);
        String output = input.toUpperCase();
        context.set("output", output);
        return StepResult.success("uppercase step executed", output);
    }
}
