package org.example.littleagent.runtime.llm;

import dev.langchain4j.model.chat.ChatModel;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;

/**
 * 基于 LangChain4j ChatModel 的 LLM 执行器。
 */
@Component
public class LangChain4jLlmExecutor implements LlmExecutor {

    private static final Logger log = LoggerFactory.getLogger(LangChain4jLlmExecutor.class);

    private final ChatModel chatModel;

    public LangChain4jLlmExecutor(ChatModel chatModel) {
        this.chatModel = chatModel;
    }

    @Override
    public String ask(String prompt) {
        log.info("llm request start, promptLength={}", prompt.length());
        log.debug("llm prompt=\n{}", prompt);

        String answer = chatModel.chat(prompt);

        log.info("llm request end, answerLength={}", answer.length());
        log.debug("llm answer=\n{}", answer);
        return answer;
    }
}
