package org.example.littleagent.runtime.step;

import org.example.littleagent.context.AgentContext;
import org.example.littleagent.runtime.core.Step;
import org.example.littleagent.runtime.core.StepResult;

/**
 * 从源文件路径推导对应测试类路径。
 */
public class DeriveTestFilePathStep implements Step {

    private final String selectedPathKey;
    private final String outputKey;

    public DeriveTestFilePathStep(String selectedPathKey, String outputKey) {
        this.selectedPathKey = selectedPathKey;
        this.outputKey = outputKey;
    }

    @Override
    public String getName() {
        return "deriveTestFilePathStep";
    }

    @Override
    public StepResult execute(AgentContext context) {
        String selectedPath = context.get(selectedPathKey, String.class);
        if (selectedPath == null || selectedPath.isBlank()) {
            return StepResult.fail("selected path not found: " + selectedPathKey);
        }

        String normalizedPath = selectedPath.replace('\\', '/');
        if (!normalizedPath.startsWith("src/main/java/")) {
            return StepResult.fail("selected path is not a main java source file: " + selectedPath);
        }
        if (!normalizedPath.endsWith(".java")) {
            return StepResult.fail("selected path is not a java file: " + selectedPath);
        }

        String testPath = normalizedPath
                .replaceFirst("src/main/java/", "src/test/java/")
                .replaceFirst("\\.java$", "Test.java");

        context.set(outputKey, testPath);
        return StepResult.success("test file path derived", testPath);
    }
}
