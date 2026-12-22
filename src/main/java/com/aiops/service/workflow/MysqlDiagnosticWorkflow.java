
package com.aiops.service.workflow;

import com.aiops.entity.AiDiagnosticReport;
import com.aiops.service.SessionChatService;
import com.aiops.service.tool.MysqlDiagnosticTools;
import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.springframework.stereotype.Service;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

@Service
public class MysqlDiagnosticWorkflow {

    private final MysqlDiagnosticTools mysqlDiagnosticTools;
    private final SessionChatService sessionChatService;
    private final ObjectMapper objectMapper;

    public MysqlDiagnosticWorkflow(
            MysqlDiagnosticTools mysqlDiagnosticTools,
            SessionChatService sessionChatService,
            ObjectMapper objectMapper) {

        this.mysqlDiagnosticTools = mysqlDiagnosticTools;
        this.sessionChatService = sessionChatService;
        this.objectMapper = objectMapper;
    }

    /**
     * 执行 MySQL 固定巡检工作流，并生成结构化诊断报告。
     */
    public Map<String, Object> execute() {

        Map<String, Object> workflowResult = new LinkedHashMap<>();
        Map<String, Object> steps = new LinkedHashMap<>();

        // 第一步：获取 MySQL 性能指标
        executeStep(steps, "performanceMetrics",
                mysqlDiagnosticTools::getMysqlPerformanceMetrics);

        // 第二步：获取连接分布
        executeStep(steps, "connectionDistribution",
                mysqlDiagnosticTools::getMysqlConnectionDistribution);

        // 第三步：检查长事务
        executeStep(steps, "longTransactions",
                mysqlDiagnosticTools::getMysqlLongTransactions);

        // 第四步：检查锁等待
        executeStep(steps, "lockWaits",
                mysqlDiagnosticTools::getMysqlLockWaits);

        // 第五步：分析慢查询
        executeStep(steps, "slowQueryDiagnostics",
                mysqlDiagnosticTools::getMysqlSlowQueryDiagnostics);

        workflowResult.put("workflowName", "MySQL 综合巡检工作流");
        workflowResult.put("executionOrder", List.of(
                "performanceMetrics",
                "connectionDistribution",
                "longTransactions",
                "lockWaits",
                "slowQueryDiagnostics"
        ));
        workflowResult.put("steps", steps);

        // 第六步：将巡检数据交给大模型生成诊断报告
        try {
            String context = objectMapper.writeValueAsString(workflowResult);

            AiDiagnosticReport report =
                    sessionChatService.chatForWorkflowReport(
                            "请对本次 MySQL 综合巡检结果进行分析，生成结构化诊断报告。",
                            context
                    );

            workflowResult.put("report", report);

        } catch (Exception e) {
            workflowResult.put("report", null);
            workflowResult.put("reportError", e.getMessage());
        }

        return workflowResult;
    }

    /**
     * 执行单个步骤。
     * 单个工具失败时记录异常，继续执行后续步骤。
     */
    private void executeStep(
            Map<String, Object> steps,
            String stepName,
            DiagnosticTask task) {

        Map<String, Object> stepResult = new LinkedHashMap<>();

        try {
            Object data = task.execute();

            stepResult.put("status", "SUCCESS");
            stepResult.put("data", data);

        } catch (Exception e) {

            stepResult.put("status", "FAILED");
            stepResult.put("error", e.getMessage());
        }

        steps.put(stepName, stepResult);
    }

    @FunctionalInterface
    private interface DiagnosticTask {
        Object execute();
    }
}
