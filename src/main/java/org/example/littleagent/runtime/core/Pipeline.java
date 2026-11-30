package org.example.littleagent.runtime.core;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Objects;

/**
 * 表示由多个 Step 组成的执行流水线。
 * <p>
 * Pipeline 只负责维护步骤顺序，不负责具体执行。
 */
public class Pipeline {

    private final List<Step> steps = new ArrayList<>();

    public Pipeline addStep(Step step) {
        steps.add(Objects.requireNonNull(step, "step must not be null"));
        return this;
    }

    public List<Step> getSteps() {
        return Collections.unmodifiableList(steps);
    }

    public boolean isEmpty() {
        return steps.isEmpty();
    }

    public int size() {
        return steps.size();
    }
}
