package org.example.littleagent.wecom.dto;

public class AgentChatResponse {

    private final String answer;

    public AgentChatResponse(String answer) {
        this.answer = answer;
    }

    public String getAnswer() {
        return answer;
    }
}
