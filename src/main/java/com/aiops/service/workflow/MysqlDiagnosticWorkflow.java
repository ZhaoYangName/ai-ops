
package com.aiops.service.workflow;

import com.aiops.entity.AiDiagnosticReport;
import com.aiops.service.SessionChatService;
import com.aiops.service.tool.MysqlDiagnosticTools;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.stereotype.Service;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.Executor;

@Service
public class MysqlDiagnosticWorkflow {

    private final MysqlDiagnosticTools mysqlDiagnosticTools;
    private final SessionChatService sessionChatService;
    private final ObjectMapper objectMapper;
    private final Executor mysqlDiagnosticExecutor;

    public MysqlDiagnosticWorkflow(
            MysqlDiagnosticTools mysqlDiagnosticTools,
            SessionChatService sessionChatService,
            ObjectMapper objectMapper,
            @Qualifier("mysqlDiagnosticExecutor")
            Executor mysqlDiagnosticExecutor) {

        this.mysqlDiagnosticTools = mysqlDiagnosticTools;
        this.sessionChatService = sessionChatService;
        this.objectMapper = objectMapper;
        this.mysqlDiagnosticExecutor = mysqlDiagnosticExecutor;
    }

    public Map<String, Object> execute() {

        // 1. 并行提交五项巡检任务
        CompletableFuture<Map<String, Object>> performanceFuture =
                CompletableFuture.supplyAsync(
                        () -> executeStep(
                                "performanceMetrics",
                                mysqlDiagnosticTools::getMysqlPerformanceMetrics
                        ),
                        mysqlDiagnosticExecutor
                );

        CompletableFuture<Map<String, Object>> connectionFuture =
                CompletableFuture.supplyAsync(
                        () -> executeStep(
                                "connectionDistribution",
                                mysqlDiagnosticTools::getMysqlConnectionDistribution
                        ),
                        mysqlDiagnosticExecutor
                );

        CompletableFuture<Map<String, Object>> transactionFuture =
                CompletableFuture.supplyAsync(
                        () -> executeStep(
                                "longTransactions",
                                mysqlDiagnosticTools::getMysqlLongTransactions
                        ),
                        mysqlDiagnosticExecutor
                );

        CompletableFuture<Map<String, Object>> lockFuture =
                CompletableFuture.supplyAsync(
                        () -> executeStep(
                                "lockWaits",
                                mysqlDiagnosticTools::getMysqlLockWaits
                        ),
                        mysqlDiagnosticExecutor
                );

        CompletableFuture<Map<String, Object>> slowQueryFuture =
                CompletableFuture.supplyAsync(
                        () -> executeStep(
                                "slowQueryDiagnostics",
                                mysqlDiagnosticTools::getMysqlSlowQueryDiagnostics
                        ),
                        mysqlDiagnosticExecutor
                );

        // 2. 等待所有巡检任务完成
        CompletableFuture.allOf(
                performanceFuture,
                connectionFuture,
                transactionFuture,
                lockFuture,
                slowQueryFuture
        ).join();

        // 3. 按固定顺序汇总结果
        Map<String, Object> steps = new LinkedHashMap<>();

        steps.put("performanceMetrics", performanceFuture.join());
        steps.put("connectionDistribution", connectionFuture.join());
        steps.put("longTransactions", transactionFuture.join());
        steps.put("lockWaits", lockFuture.join());
        steps.put("slowQueryDiagnostics", slowQueryFuture.join());

        Map<String, Object> workflowResult = new LinkedHashMap<>();

        workflowResult.put("workflowName", "MySQL 综合巡检工作流");
        workflowResult.put("executionMode", "PARALLEL");
        workflowResult.put("executionOrder", List.of(
                "performanceMetrics",
                "connectionDistribution",
                "longTransactions",
                "lockWaits",
                "slowQueryDiagnostics"
        ));
        workflowResult.put("steps", steps);

        // 4. 汇总诊断数据，调用 LLM 生成结构化报告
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
     * 执行单项诊断任务，隔离单个任务的异常
     */
    private Map<String, Object> executeStep(
            String stepName,
            DiagnosticTask task) {

        Map<String, Object> result = new LinkedHashMap<>();

        long startTime = System.currentTimeMillis();

        String threadName = Thread.currentThread().getName();

        System.out.printf(
                "[Workflow] 任务开始：%s，线程：%s%n",
                stepName,
                threadName
        );

        try {
            Object data = task.execute();

            result.put("status", "SUCCESS");
            result.put("data", data);

        } catch (Exception e) {

            result.put("status", "FAILED");
            result.put("error", e.getMessage());

        } finally {

            long cost = System.currentTimeMillis() - startTime;

            System.out.printf(
                    "[Workflow] 任务结束：%s，线程：%s，耗时：%d ms%n",
                    stepName,
                    threadName,
                    cost
            );

            result.put("threadName", threadName);
            result.put("costTimeMs", cost);
        }

        return result;
    }

    @FunctionalInterface
    private interface DiagnosticTask {
        Object execute();
    }
}
