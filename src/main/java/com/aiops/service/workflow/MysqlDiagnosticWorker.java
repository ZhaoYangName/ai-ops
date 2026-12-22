
package com.aiops.service.workflow;

import com.aiops.service.tool.MysqlDiagnosticTools;
import org.springframework.stereotype.Service;

import java.util.LinkedHashMap;
import java.util.Map;

@Service
public class MysqlDiagnosticWorker {

    private final MysqlDiagnosticTools mysqlDiagnosticTools;

    public MysqlDiagnosticWorker(
            MysqlDiagnosticTools mysqlDiagnosticTools) {
        this.mysqlDiagnosticTools = mysqlDiagnosticTools;
    }

    /**
     * 根据任务类型执行对应的 MySQL 诊断任务
     */
    public Map<String, Object> execute(WorkerTaskType taskType) {

        if (taskType == null) {
            throw new IllegalArgumentException("任务类型不能为空");
        }

        Map<String, Object> result = new LinkedHashMap<>();
        result.put("taskType", taskType);

        try {
            Map<String, Object> data = switch (taskType) {
                case PERFORMANCE_METRICS ->
                        mysqlDiagnosticTools.getMysqlPerformanceMetrics();

                case CONNECTION_DISTRIBUTION ->
                        mysqlDiagnosticTools.getMysqlConnectionDistribution();

                case LONG_TRANSACTIONS ->
                        mysqlDiagnosticTools.getMysqlLongTransactions();

                case LOCK_WAITS ->
                        mysqlDiagnosticTools.getMysqlLockWaits();

                case SLOW_QUERY_DIAGNOSTICS ->
                        mysqlDiagnosticTools.getMysqlSlowQueryDiagnostics();

                case ACTIVE_PROCESSES ->
                        mysqlDiagnosticTools.getMysqlActiveProcesses();

                case CURRENT_QPS ->
                        mysqlDiagnosticTools.getMysqlCurrentQps();
            };

            result.put("status", "SUCCESS");
            result.put("data", data);

        } catch (Exception e) {
            result.put("status", "FAILED");
            result.put("error", e.getMessage());
        }

        return result;
    }
}
