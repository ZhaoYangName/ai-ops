
package com.aiops.service;

import org.springframework.stereotype.Service;

import java.util.HashMap;
import java.util.Map;

@Service
public class AgentService {

    private final DeepSeekService deepSeekService;
    private final MysqlOpsTools mysqlOpsTools;

    public AgentService(
            DeepSeekService deepSeekService,
            MysqlOpsTools mysqlOpsTools) {
        this.deepSeekService = deepSeekService;
        this.mysqlOpsTools = mysqlOpsTools;
    }

    /**
     * Agent 工具调用
     */
    public Map<String, Object> execute(String question) {

        if (question == null || question.isBlank()) {
            throw new IllegalArgumentException("问题不能为空");
        }

        String answer = deepSeekService.chatWithTools(
                question,
                mysqlOpsTools
        );

        Map<String, Object> result = new HashMap<>();
        result.put("question", question);
        result.put("answer", answer);

        return result;
    }
}
