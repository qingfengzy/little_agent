package org.example.littleagent.wecom.service;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.example.littleagent.wecom.config.AgentProperties;
import org.example.littleagent.wecom.dto.AgentChatRequest;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import org.springframework.util.StringUtils;
import org.springframework.web.client.RestClientException;
import org.springframework.web.client.RestTemplate;

@Service
public class AgentService {

    public static final String FALLBACK_MESSAGE = "当前 Agent 服务异常，请稍后再试。";

    private static final Logger log = LoggerFactory.getLogger(AgentService.class);

    private final RestTemplate restTemplate;
    private final AgentProperties agentProperties;
    private final ObjectMapper objectMapper;

    public AgentService(
            RestTemplate agentRestTemplate,
            AgentProperties agentProperties,
            ObjectMapper objectMapper
    ) {
        this.restTemplate = agentRestTemplate;
        this.agentProperties = agentProperties;
        this.objectMapper = objectMapper;
    }

    public String chat(String userId, String conversationId, String message) {
        String targetUrl = buildTargetUrl();
        AgentChatRequest request = new AgentChatRequest(userId, conversationId, message);

        try {
            String responseBody = restTemplate.postForObject(targetUrl, request, String.class);
            String answer = extractAnswer(responseBody);
            if (!StringUtils.hasText(answer)) {
                log.warn("agent response is blank, url={}", targetUrl);
                return FALLBACK_MESSAGE;
            }
            return answer;
        } catch (RestClientException ex) {
            log.error("agent request failed, url={}, userId={}, conversationId={}",
                    targetUrl, userId, conversationId, ex);
            return FALLBACK_MESSAGE;
        }
    }

    private String buildTargetUrl() {
        String baseUrl = trimTrailingSlash(agentProperties.getBaseUrl());
        String chatPath = normalizePath(agentProperties.getChatPath());
        return baseUrl + chatPath;
    }

    private String extractAnswer(String responseBody) {
        if (!StringUtils.hasText(responseBody)) {
            return null;
        }
        try {
            JsonNode root = objectMapper.readTree(responseBody);
            if (root.isTextual()) {
                return root.asText();
            }

            JsonNode answerNode = firstPresent(root,
                    "answer",
                    "data.answer",
                    "result.answer",
                    "content");
            if (answerNode != null && !answerNode.isNull()) {
                return answerNode.asText();
            }
        } catch (Exception ex) {
            log.debug("agent response is not json, using raw text");
        }
        return responseBody;
    }

    private JsonNode firstPresent(JsonNode root, String... candidates) {
        for (String candidate : candidates) {
            JsonNode node = getByPath(root, candidate);
            if (node != null && !node.isMissingNode() && !node.isNull()) {
                return node;
            }
        }
        return null;
    }

    private JsonNode getByPath(JsonNode root, String path) {
        JsonNode current = root;
        for (String part : path.split("\\.")) {
            if (current == null) {
                return null;
            }
            current = current.path(part);
        }
        return current;
    }

    private String trimTrailingSlash(String value) {
        if (!StringUtils.hasText(value)) {
            return "";
        }
        return value.endsWith("/") ? value.substring(0, value.length() - 1) : value;
    }

    private String normalizePath(String value) {
        if (!StringUtils.hasText(value)) {
            return "/agent/chat";
        }
        return value.startsWith("/") ? value : "/" + value;
    }
}
