package org.example.littleagent.runtime.tool;

import org.example.littleagent.context.AgentContext;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.util.Map;

/**
 * 工具执行器，负责按名称调用外部工具。
 * <p>
 * 最小版本先只定义统一调用协议，具体工具注册和路由后续再扩展。
 */
public interface ToolExecutor {

    Logger logger = LoggerFactory.getLogger(ToolExecutor.class);

    /**
     * 执行指定工具。
     *
     * @param toolName 工具名称
     * @param input 工具输入参数
     * @param context 当前运行上下文
     * @return 工具执行结果
     */
    Object execute(String toolName, Map<String, Object> input, AgentContext context);

    /**
     * 判断工具名称是否为 null 或空白。
     *
     * @param toolName 工具名称
     * @return 当 toolName 为 null 或空白时返回 true
     */
    default boolean isBlankToolName(String toolName) {
        boolean blank = toolName == null || toolName.trim().isEmpty();
        if (blank) {
            logger.warn("Tool name is blank or null");
        }
        return blank;
    }
}