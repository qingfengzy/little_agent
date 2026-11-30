package org.example.littleagent.context;

import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Objects;

/**
 * Agent 运行时的共享上下文。
 * <p>
 * 用来在多个 Step 之间传递输入、输出和中间结果。
 */
public class AgentContext {

    private final Map<String, Object> attributes = new LinkedHashMap<>();

    public AgentContext set(String key, Object value) {
        attributes.put(normalizeKey(key), value);
        return this;
    }

    public AgentContext putAll(Map<String, Object> values) {
        Objects.requireNonNull(values, "values must not be null");
        for (Map.Entry<String, Object> entry : values.entrySet()) {
            set(entry.getKey(), entry.getValue());
        }
        return this;
    }

    public Object get(String key) {
        return attributes.get(normalizeKey(key));
    }

    public <T> T get(String key, Class<T> targetType) {
        Objects.requireNonNull(targetType, "targetType must not be null");

        Object value = get(key);
        if (value == null) {
            return null;
        }
        if (!targetType.isInstance(value)) {
            throw new IllegalStateException(
                    "Context value for key '" + key + "' is " + value.getClass().getName()
                            + ", cannot be cast to " + targetType.getName()
            );
        }
        return targetType.cast(value);
    }

    public boolean contains(String key) {
        return attributes.containsKey(normalizeKey(key));
    }

    public Object remove(String key) {
        return attributes.remove(normalizeKey(key));
    }

    public Map<String, Object> asMap() {
        return Collections.unmodifiableMap(attributes);
    }

    private String normalizeKey(String key) {
        Objects.requireNonNull(key, "key must not be null");
        if (key.isBlank()) {
            throw new IllegalArgumentException("key must not be blank");
        }
        return key;
    }
}
