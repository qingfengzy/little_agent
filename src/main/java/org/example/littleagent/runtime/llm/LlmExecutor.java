package org.example.littleagent.runtime.llm;

/**
 * 统一的大模型执行器接口。
 */
public interface LlmExecutor {

    /**
     * 向大模型提问并返回文本结果。
     *
     * @param prompt 发送给模型的 prompt
     * @return 模型回答
     */
    String ask(String prompt);
}
