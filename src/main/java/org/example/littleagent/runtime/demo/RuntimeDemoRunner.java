package org.example.littleagent.runtime.demo;

import org.example.littleagent.runtime.dto.CodingAgentResponse;
import org.example.littleagent.runtime.service.CodingAgentService;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.CommandLineRunner;
import org.springframework.stereotype.Component;

/**
 * 最小可运行演示入口。
 * <p>
 * Spring Boot 启动后自动组装 Runtime，并执行一个最小 Pipeline。
 */
@Component
public class RuntimeDemoRunner implements CommandLineRunner {

    private static final Logger log = LoggerFactory.getLogger(RuntimeDemoRunner.class);
    private final CodingAgentService codingAgentService;

    public RuntimeDemoRunner(CodingAgentService codingAgentService) {
        this.codingAgentService = codingAgentService;
    }

    @Override
    public void run(String... args) {
        CodingAgentResponse response = codingAgentService.ask("ToolExecutor 这个接口在这个项目里是干嘛的？");
        log.info("demo response.success={}", response.isSuccess());
        log.info("demo response.message={}", response.getMessage());
        log.info("demo response.question={}", response.getQuestion());
        log.info("demo response.searchResult={}", response.getSearchResult());
        log.info("demo response.fileContent={}", response.getFileContent());
        log.info("demo response.answer={}", response.getAnswer());
    }
}
