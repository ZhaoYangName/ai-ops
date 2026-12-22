package com.aiops.service.workflow;

import com.aiops.service.AiService;
import com.aiops.service.SessionChatService;
import org.springframework.stereotype.Service;

import java.util.LinkedHashMap;
import java.util.Map;

@Service
public class RoutingWorkflow {

    private final SessionChatService sessionChatService;
    private final MysqlDiagnosticWorkflow mysqlDiagnosticWorkflow;
    private final AiService aiService;

    public RoutingWorkflow(
            SessionChatService sessionChatService,
            MysqlDiagnosticWorkflow mysqlDiagnosticWorkflow,
            AiService aiService) {

        this.sessionChatService = sessionChatService;
        this.mysqlDiagnosticWorkflow = mysqlDiagnosticWorkflow;
        this.aiService = aiService;
    }

    public Map<String, Object> execute(
            String question,
            String conversationId) {

        // 1. LLM 判断任务类型
        WorkflowRouteType routeType =
                sessionChatService.routeWorkflow(question);

        // 2. 根据分类结果执行对应分支
        Map<String, Object> result = new LinkedHashMap<>();

        result.put("workflowName", "AI-OPS 路由工作流");
        result.put("question", question);
        result.put("conversationId", conversationId);
        result.put("routeType", routeType);

        switch (routeType) {

            case MYSQL:
                result.put("branch", "MySQL 综合巡检");
                result.put("data", mysqlDiagnosticWorkflow.execute());
                break;

            case KNOWLEDGE:
                result.put("branch", "知识库问答");

                // knowledgeId 为 null，使用现有自动知识库路由
                result.put("data",
                        aiService.ask(null, question, conversationId));
                break;

            case GENERAL:
                result.put("branch", "普通对话");
                result.put("data",
                        sessionChatService.chatForGeneral(question));
                break;

            default:
                throw new IllegalArgumentException(
                        "不支持的工作流路由类型：" + routeType
                );
        }

        return result;
    }
}