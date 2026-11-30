package org.example.littleagent.runtime.controller;

import org.example.littleagent.runtime.dto.CodingAgentRequest;
import org.example.littleagent.runtime.dto.CodingAgentResponse;
import org.example.littleagent.runtime.dto.CodingModifyResponse;
import org.example.littleagent.runtime.dto.CodingPlanResponse;
import org.example.littleagent.runtime.dto.SessionCheckpointResponse;
import org.example.littleagent.runtime.service.CodingAgentService;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * 最小 Coding Agent HTTP 接口。
 */
@RestController
@RequestMapping("/api/coding")
public class CodingAgentController {

    private final CodingAgentService codingAgentService;

    public CodingAgentController(CodingAgentService codingAgentService) {
        this.codingAgentService = codingAgentService;
    }

    @PostMapping("/ask")
    public CodingAgentResponse ask(@RequestBody CodingAgentRequest request) {
        return codingAgentService.ask(
                request.getQuestion(),
                request.getSessionId(),
                request.getRepo(),
                request.getBranch(),
                request.getTask()
        );
    }

    @PostMapping("/modify")
    public CodingModifyResponse modify(@RequestBody CodingAgentRequest request) {
        return codingAgentService.modify(
                request.getQuestion(),
                request.getSessionId(),
                request.getRepo(),
                request.getBranch(),
                request.getTask()
        );
    }

    @PostMapping("/plan")
    public CodingPlanResponse plan(@RequestBody CodingAgentRequest request) {
        return codingAgentService.plan(
                request.getQuestion(),
                request.getSessionId(),
                request.getRepo(),
                request.getBranch(),
                request.getTask()
        );
    }

    @GetMapping("/session/{sessionId}")
    public SessionCheckpointResponse getSession(@PathVariable String sessionId) {
        return codingAgentService.getSessionCheckpoint(sessionId);
    }
}
