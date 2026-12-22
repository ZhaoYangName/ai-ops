
package com.aiops.service.workflow;

import com.aiops.entity.AiDiagnosticReport;
import com.aiops.entity.MysqlTaskPlan;
import com.aiops.service.SessionChatService;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.stereotype.Service;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.Executor;
import java.util.stream.Collectors;

@Service
public class OrchestratorWorkersWorkflow {

    private final SessionChatService sessionChatService;
    private final MysqlDiagnosticWorker mysqlDiagnosticWorker;
    private final ObjectMapper objectMapper;
    private final Executor mysqlDiagnosticExecutor;

    public OrchestratorWorkersWorkflow(
            SessionChatService sessionChatService,
            MysqlDiagnosticWorker mysqlDiagnosticWorker,
            @Qualifier("mysqlDiagnosticExecutor")
            Executor mysqlDiagnosticExecutor,
            ObjectMapper objectMapper
            ) {

        this.sessionChatService = sessionChatService;
        this.mysqlDiagnosticWorker = mysqlDiagnosticWorker;
        this.mysqlDiagnosticExecutor = mysqlDiagnosticExecutor;
        this.objectMapper = objectMapper;
    }

    /**
     * Orchestrator-Workers 工作流入口
     */
    public Map<String, Object> execute(String question) {

        // 1. Orchestrator：根据用户需求动态生成任务计划
        MysqlTaskPlan taskPlan =
                sessionChatService.planMysqlTasks(question);

        if (taskPlan == null
                || taskPlan.getTasks() == null
                || taskPlan.getTasks().isEmpty()) {
            throw new IllegalStateException("Orchestrator 未生成有效任务计划");
        }

        // 2. Workers：根据任务计划执行具体诊断任务
        List<CompletableFuture<Map<String, Object>>> futures =
                taskPlan.getTasks().stream()
                        .map(taskType -> CompletableFuture.supplyAsync(
                                () -> mysqlDiagnosticWorker.execute(taskType),
                                mysqlDiagnosticExecutor
                        ))
                        .toList();

        List<Map<String, Object>> workerResults =
                futures.stream()
                        .map(CompletableFuture::join)
                        .collect(Collectors.toList());

        // 3. 汇总工作流执行结果
        Map<String, Object> workflowResult = new LinkedHashMap<>();

        workflowResult.put("workflowName", "MySQL Orchestrator-Workers 工作流");
        workflowResult.put("question", question);
        workflowResult.put("objective", taskPlan.getObjective());
        workflowResult.put("reasoning", taskPlan.getReasoning());
        workflowResult.put("plannedTasks", taskPlan.getTasks());
        workflowResult.put("workerResults", workerResults);

        // 4. 将所有 Worker 结果交给 LLM，生成综合诊断报告
        try {
            String context = objectMapper.writeValueAsString(workflowResult);

            AiDiagnosticReport report =
                    sessionChatService.chatForWorkflowReport(question, context);

            workflowResult.put("report", report);

        } catch (Exception e) {
            workflowResult.put("report", null);
            workflowResult.put("reportError", e.getMessage());
        }

        return workflowResult;
    }
}
