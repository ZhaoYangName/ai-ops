
package com.aiops.service.workflow;

import com.aiops.entity.AiDiagnosticReport;
import com.aiops.entity.MysqlTaskPlan;
import com.aiops.entity.ReportEvaluation;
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

    private static final int MAX_OPTIMIZATION_COUNT = 2;

    private final SessionChatService sessionChatService;
    private final MysqlDiagnosticWorker mysqlDiagnosticWorker;
    private final ObjectMapper objectMapper;
    private final Executor mysqlDiagnosticExecutor;

    public OrchestratorWorkersWorkflow(
            SessionChatService sessionChatService,
            MysqlDiagnosticWorker mysqlDiagnosticWorker,
            @Qualifier("mysqlDiagnosticExecutor")
            Executor mysqlDiagnosticExecutor,
            ObjectMapper objectMapper) {

        this.sessionChatService = sessionChatService;
        this.mysqlDiagnosticWorker = mysqlDiagnosticWorker;
        this.mysqlDiagnosticExecutor = mysqlDiagnosticExecutor;
        this.objectMapper = objectMapper;
    }

    /**
     * Orchestrator-Workers + Evaluator-Optimizer 工作流入口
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

        // 2. Workers：根据任务计划并行执行诊断任务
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

        // 4. Evaluator-Optimizer：生成、评估、优化诊断报告
        try {
            // 原始巡检数据，后续每一轮优化和评估都使用同一份数据
            String context = objectMapper.writeValueAsString(workflowResult);

            // 4.1 生成初始报告
            AiDiagnosticReport report =
                    sessionChatService.chatForWorkflowReport(question, context);

            if (report == null) {
                throw new IllegalStateException("LLM 未生成有效诊断报告");
            }

            workflowResult.put("report", report);

            // 4.2 第一次评估
            ReportEvaluation evaluation = evaluateReport(
                    question, context, report
            );

            workflowResult.put("evaluation", evaluation);

            int optimizationCount = 0;

            // 4.3 未通过评估时，进入优化循环
            while (Boolean.FALSE.equals(evaluation.getPassed())
                    && optimizationCount < MAX_OPTIMIZATION_COUNT) {

                // 优化前保存当前报告和评估结果
                AiDiagnosticReport previousReport = report;
                ReportEvaluation previousEvaluation = evaluation;

                try {
                    // Optimizer：根据评估意见优化报告
                    AiDiagnosticReport optimizedReport =
                            sessionChatService.optimizeDiagnosticReport(
                                    question,
                                    context,
                                    report,
                                    evaluation
                            );

                    if (optimizedReport == null) {
                        throw new IllegalStateException("Optimizer 未生成有效报告");
                    }

                    optimizationCount++;

                    report = optimizedReport;
                    workflowResult.put("report", report);

                    // 优化后重新评估
                    evaluation = evaluateReport(
                            question, context, report
                    );

                    workflowResult.put("evaluation", evaluation);

                } catch (Exception e) {
                    // 优化或重新评估失败，保留上一版有效结果
                    report = previousReport;
                    evaluation = previousEvaluation;

                    workflowResult.put("report", report);
                    workflowResult.put("evaluation", evaluation);
                    workflowResult.put("optimizationError", e.getMessage());

                    break;
                }
            }

            // 4.4 记录最终执行状态
            workflowResult.put("optimizationCount", optimizationCount);
            workflowResult.put(
                    "evaluationPassed",
                    evaluation.getPassed()
            );

        } catch (Exception e) {
            workflowResult.put("reportError", e.getMessage());
            workflowResult.put("report", null);
            workflowResult.put("evaluation", null);
            workflowResult.put("evaluationPassed", false);
            workflowResult.put("optimizationCount", 0);
        }

        return workflowResult;
    }

    /**
     * 统一执行报告评估
     */
    private ReportEvaluation evaluateReport(
            String question,
            String context,
            AiDiagnosticReport report) throws Exception {

        String reportJson = objectMapper.writeValueAsString(report);

        ReportEvaluation evaluation =
                sessionChatService.evaluateDiagnosticReport(
                        question,
                        context,
                        reportJson
                );

        if (evaluation == null || evaluation.getPassed() == null) {
            throw new IllegalStateException("Evaluator 未返回有效评估结果");
        }

        return evaluation;
    }
}
