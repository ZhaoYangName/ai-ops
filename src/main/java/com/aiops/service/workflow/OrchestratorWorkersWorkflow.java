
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

    public Map<String, Object> execute(String question) {

        // 1. Orchestrator 动态生成任务计划
        MysqlTaskPlan taskPlan =
                sessionChatService.planMysqlTasks(question);

        if (taskPlan == null
                || taskPlan.getTasks() == null
                || taskPlan.getTasks().isEmpty()) {
            throw new IllegalStateException("Orchestrator 未生成有效任务计划");
        }

        // 2. Workers 并行执行任务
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

        // 3. 汇总 Workflow 执行结果
        Map<String, Object> workflowResult = new LinkedHashMap<>();

        workflowResult.put("workflowName", "MySQL Orchestrator-Workers 工作流");
        workflowResult.put("question", question);
        workflowResult.put("objective", taskPlan.getObjective());
        workflowResult.put("reasoning", taskPlan.getReasoning());
        workflowResult.put("plannedTasks", taskPlan.getTasks());
        workflowResult.put("workerResults", workerResults);

        String context;

        try {
            context = objectMapper.writeValueAsString(workflowResult);
        } catch (Exception e) {
            workflowResult.put("report", null);
            workflowResult.put("reportError", e.getMessage());
            workflowResult.put("evaluation", null);
            workflowResult.put("evaluationPassed", false);
            workflowResult.put("optimizationCount", 0);
            return workflowResult;
        }

        // 4. 生成初始诊断报告
        AiDiagnosticReport report;

        try {
            report = sessionChatService.chatForWorkflowReport(
                    question,
                    context
            );

            if (report == null) {
                throw new IllegalStateException("LLM 未生成有效诊断报告");
            }

            workflowResult.put("report", report);

        } catch (Exception e) {
            workflowResult.put("report", null);
            workflowResult.put("reportError", e.getMessage());
            workflowResult.put("evaluation", null);
            workflowResult.put("evaluationPassed", false);
            workflowResult.put("optimizationCount", 0);
            return workflowResult;
        }

        // 5. Evaluator 评估初始报告
        ReportEvaluation evaluation;

        try {
            evaluation = evaluateReport(question, context, report);

            workflowResult.put("evaluation", evaluation);

        } catch (Exception e) {
            // 评估失败不影响已经生成的诊断报告
            workflowResult.put("evaluation", null);
            workflowResult.put("evaluationError", e.getMessage());
            workflowResult.put("evaluationPassed", false);
            workflowResult.put("optimizationCount", 0);
            return workflowResult;
        }

        // 6. Evaluator-Optimizer 自动优化循环
        int optimizationCount = 0;

        while (Boolean.FALSE.equals(evaluation.getPassed())
                && optimizationCount < MAX_OPTIMIZATION_COUNT) {

            // 保存当前已通过生成和评估的版本
            AiDiagnosticReport previousReport = report;
            ReportEvaluation previousEvaluation = evaluation;

            try {
                // 生成优化候选报告
                AiDiagnosticReport optimizedReport =
                        sessionChatService.optimizeDiagnosticReport(
                                question,
                                context,
                                previousReport,
                                previousEvaluation
                        );

                if (optimizedReport == null) {
                    throw new IllegalStateException("Optimizer 未生成有效报告");
                }

                optimizationCount++;

                // 对优化后的候选报告重新评估
                ReportEvaluation optimizedEvaluation =
                        evaluateReport(
                                question,
                                context,
                                optimizedReport
                        );

                // 只有重新评估成功，才正式替换当前版本
                report = optimizedReport;
                evaluation = optimizedEvaluation;

                workflowResult.put("report", report);
                workflowResult.put("evaluation", evaluation);

            } catch (Exception e) {

                // 优化或重新评估失败，回退到上一版
                report = previousReport;
                evaluation = previousEvaluation;

                workflowResult.put("report", report);
                workflowResult.put("evaluation", evaluation);
                workflowResult.put("optimizationError", e.getMessage());

                break;
            }
        }

        // 7. 返回最终结果
        workflowResult.put("optimizationCount", optimizationCount);
        workflowResult.put("evaluationPassed", evaluation.getPassed());

        return workflowResult;
    }

    /**
     * 评估诊断报告，并校验评估结果。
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
