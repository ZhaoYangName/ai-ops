
package com.aiops.service.tool;

import org.springframework.ai.tool.annotation.Tool;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Component;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

@Component
public class MysqlDiagnosticTools implements AiTool, McpServerTool {

    private final JdbcTemplate jdbcTemplate;

    public MysqlDiagnosticTools(JdbcTemplate jdbcTemplate) {
        this.jdbcTemplate = jdbcTemplate;
    }

    /**
     * 查询当前正在执行的 SQL 和活跃线程。
     */
    @Tool(description = """
            查询 MySQL 当前活跃会话和正在执行的 SQL。
            用于排查连接占用、长时间运行 SQL、锁等待等问题。
            只查询最多10条非 Sleep 状态的会话，不执行任何修改操作。
            """)
    public Map<String, Object> getMysqlActiveProcesses() {

        String sql = """
                SELECT
                    ID,
                    USER,
                    HOST,
                    DB,
                    COMMAND,
                    TIME,
                    STATE,
                    INFO
                FROM information_schema.PROCESSLIST
                WHERE ID <> CONNECTION_ID()
                  AND COMMAND <> 'Sleep'
                ORDER BY TIME DESC
                LIMIT 10
                """;

        List<Map<String, Object>> processes =
                jdbcTemplate.queryForList(sql);

        Map<String, Object> result = new LinkedHashMap<>();
        result.put("activeProcessCount", processes.size());
        result.put("processes", processes);
        result.put("note", "当前时刻的会话快照，不代表整个运行期间的情况");

        return result;
    }

    /**
     * 查询 MySQL 性能指标。
     */
    @Tool(description = """
            查询 MySQL InnoDB 缓冲池、临时表、排序、连接和慢查询等性能指标。
            用于分析数据库性能瓶颈和运行异常。
            只读取数据库全局状态，不执行任何修改操作。
            """)
    public Map<String, Object> getMysqlPerformanceMetrics() {

        String sql = """
                SHOW GLOBAL STATUS
                WHERE Variable_name IN (
                    'Innodb_buffer_pool_reads',
                    'Innodb_buffer_pool_read_requests',
                    'Created_tmp_tables',
                    'Created_tmp_disk_tables',
                    'Sort_merge_passes',
                    'Threads_running',
                    'Threads_connected',
                    'Max_used_connections',
                    'Aborted_connects',
                    'Slow_queries',
                    'Questions'
                )
                """;

        List<Map<String, Object>> rows =
                jdbcTemplate.queryForList(sql);

        Map<String, Long> metrics = new LinkedHashMap<>();

        for (Map<String, Object> row : rows) {
            String name = String.valueOf(row.get("Variable_name"));
            String value = String.valueOf(row.get("Value"));
            metrics.put(name, Long.parseLong(value));
        }

        long reads = metrics.getOrDefault(
                "Innodb_buffer_pool_reads", 0L);

        long readRequests = metrics.getOrDefault(
                "Innodb_buffer_pool_read_requests", 0L);

        long diskTempTables = metrics.getOrDefault(
                "Created_tmp_disk_tables", 0L);

        long tempTables = metrics.getOrDefault(
                "Created_tmp_tables", 0L);

        double bufferPoolHitRate = 0;

        if (readRequests > 0) {
            bufferPoolHitRate =
                    (1.0 - (double) reads / readRequests) * 100;
        }

        double diskTempTableRate = 0;

        if (tempTables > 0) {
            diskTempTableRate =
                    (double) diskTempTables / tempTables * 100;
        }

        Map<String, Object> result = new LinkedHashMap<>();

        result.put("metrics", metrics);
        result.put("bufferPoolHitRate", round2(bufferPoolHitRate));
        result.put("diskTempTableRate", round2(diskTempTableRate));

        result.put("note",
                "上述状态计数通常是实例运行以来的累计值，不能单独作为当前性能结论");

        return result;
    }

    /**
     * 连接分布统计。
     */
    @Tool(description = """
            按 MySQL 用户、客户端地址、连接命令和状态统计当前连接分布。
            用于排查连接数过高、连接池配置不合理、连接集中占用等问题。
            只读取 PROCESSLIST，不执行任何修改操作。
            """)
    public Map<String, Object> getMysqlConnectionDistribution() {

        String sql = """
                SELECT
                    USER,
                    SUBSTRING_INDEX(HOST, ':', 1) AS clientHost,
                    COMMAND,
                    STATE,
                    COUNT(*) AS connectionCount
                FROM information_schema.PROCESSLIST
                GROUP BY USER, clientHost, COMMAND, STATE
                ORDER BY connectionCount DESC
                """;

        List<Map<String, Object>> distributions =
                jdbcTemplate.queryForList(sql);

        String summarySql = """
                SELECT
                    COUNT(*) AS totalConnections,
                    SUM(COMMAND = 'Sleep') AS sleepConnections,
                    SUM(COMMAND <> 'Sleep') AS activeConnections
                FROM information_schema.PROCESSLIST
                """;

        Map<String, Object> summary =
                jdbcTemplate.queryForMap(summarySql);

        Map<String, Object> result = new LinkedHashMap<>();
        result.put("summary", summary);
        result.put("distributions", distributions);
        result.put("note", "连接统计为当前时刻快照");

        return result;
    }

    /**
     * 检测当前长事务。
     */
    @Tool(description = """
            查询 MySQL 当前未结束的 InnoDB 事务。
            返回事务开始时间、持续秒数、事务状态、关联连接和执行 SQL。
            用于排查长事务、事务未提交、锁资源长期占用等问题。
            只读取 information_schema，不执行任何修改操作。
            """)
    public Map<String, Object> getMysqlLongTransactions() {

        String sql = """
                SELECT
                    trx_id,
                    trx_state,
                    trx_started,
                    TIMESTAMPDIFF(SECOND, trx_started, NOW()) AS durationSeconds,
                    trx_mysql_thread_id AS connectionId,
                    trx_query,
                    trx_tables_locked,
                    trx_rows_locked,
                    trx_rows_modified
                FROM information_schema.innodb_trx
                ORDER BY trx_started ASC
                """;

        List<Map<String, Object>> transactions =
                jdbcTemplate.queryForList(sql);

        Map<String, Object> result = new LinkedHashMap<>();
        result.put("transactionCount", transactions.size());
        result.put("transactions", transactions);
        result.put("note",
                "只展示当前仍存在的 InnoDB 事务；无记录不代表历史上没有长事务");

        return result;
    }

    /**
     * 检测 InnoDB 锁等待。
     */
    @Tool(description = """
            查询 MySQL 当前 InnoDB 行锁等待关系。
            返回等待事务、阻塞事务、关联连接和 SQL。
            用于排查事务阻塞、锁等待和 SQL 执行缓慢问题。
            依赖 MySQL 8.0 performance_schema.data_lock_waits。
            只读取数据，不执行任何修改操作。
            """)
    public Map<String, Object> getMysqlLockWaits() {

        String sql = """
                SELECT
                    requesting_trx.trx_id AS waitingTransactionId,
                    requesting_trx.trx_mysql_thread_id AS waitingConnectionId,
                    requesting_trx.trx_started AS waitingTransactionStarted,
                    requesting_trx.trx_query AS waitingSql,

                    blocking_trx.trx_id AS blockingTransactionId,
                    blocking_trx.trx_mysql_thread_id AS blockingConnectionId,
                    blocking_trx.trx_started AS blockingTransactionStarted,
                    blocking_trx.trx_query AS blockingSql

                FROM performance_schema.data_lock_waits waits

                LEFT JOIN information_schema.innodb_trx requesting_trx
                    ON requesting_trx.trx_id =
                       waits.REQUESTING_ENGINE_TRANSACTION_ID

                LEFT JOIN information_schema.innodb_trx blocking_trx
                    ON blocking_trx.trx_id =
                       waits.BLOCKING_ENGINE_TRANSACTION_ID

                ORDER BY requesting_trx.trx_started ASC
                """;

        List<Map<String, Object>> lockWaits =
                jdbcTemplate.queryForList(sql);

        Map<String, Object> result = new LinkedHashMap<>();
        result.put("lockWaitCount", lockWaits.size());
        result.put("lockWaits", lockWaits);
        result.put("note",
                "当前锁等待快照；没有记录不代表采样之前没有发生锁等待");

        return result;
    }

    /**
     * 通过两次采样计算当前 QPS。
     */
    @Tool(description = """
            通过两次读取 MySQL GLOBAL STATUS 中的 Questions 计数，
            间隔约1秒计算平均每秒语句数。
            用于了解当前数据库的近似请求负载。
            这是短时间采样值，不是长期平均值，也不等同于严格的业务 QPS。
            只读取数据库状态，不执行任何修改操作。
            """)
    public Map<String, Object> getMysqlCurrentQps() {

        long firstQuestions = getGlobalStatusValue("Questions");
        long firstTimestamp = System.currentTimeMillis();

        try {
            Thread.sleep(1000);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw new IllegalStateException("QPS采样被中断", e);
        }

        long secondQuestions = getGlobalStatusValue("Questions");
        long secondTimestamp = System.currentTimeMillis();

        long questionDiff = secondQuestions - firstQuestions;
        long timeDiff = secondTimestamp - firstTimestamp;

        double qps = 0;

        if (timeDiff > 0 && questionDiff >= 0) {
            qps = questionDiff * 1000.0 / timeDiff;
        }

        Map<String, Object> result = new LinkedHashMap<>();

        result.put("firstQuestions", firstQuestions);
        result.put("secondQuestions", secondQuestions);
        result.put("questionIncrement", questionDiff);
        result.put("samplingDurationMs", timeDiff);
        result.put("estimatedQps", round2(qps));

        result.put("note",
                "基于Questions计数的短时间近似采样值，包含数据库执行的语句，不等同于业务请求QPS");

        return result;
    }

    /**
     * 慢查询配置及 SQL 摘要诊断。
     */
    @Tool(description = """
            查询 MySQL 慢查询日志配置、累计慢查询数量，
            并读取 performance_schema 中按 SQL Digest 聚合的高耗时语句。
            用于判断慢查询日志是否开启、查看慢查询相关配置和定位高耗时 SQL。
            注意 SQL Digest 是聚合统计，不等同于慢日志中的实际慢 SQL 明细。
            只读取数据库，不修改配置。
            """)
    public Map<String, Object> getMysqlSlowQueryDiagnostics() {

        String variableSql = """
                SHOW GLOBAL VARIABLES
                WHERE Variable_name IN (
                    'slow_query_log',
                    'long_query_time',
                    'log_output',
                    'slow_query_log_file'
                )
                """;

        List<Map<String, Object>> variables =
                jdbcTemplate.queryForList(variableSql);

        String statusSql = """
                SHOW GLOBAL STATUS
                WHERE Variable_name = 'Slow_queries'
                """;

        List<Map<String, Object>> statusRows =
                jdbcTemplate.queryForList(statusSql);

        Map<String, Object> status = new LinkedHashMap<>();

        for (Map<String, Object> row : statusRows) {
            status.put(
                    String.valueOf(row.get("Variable_name")),
                    row.get("Value")
            );
        }

        String digestSql = """
                SELECT
                    SCHEMA_NAME,
                    DIGEST_TEXT,
                    COUNT_STAR,
                    ROUND(AVG_TIMER_WAIT / 1000000000000, 4)
                        AS avgExecutionSeconds,
                    ROUND(MAX_TIMER_WAIT / 1000000000000, 4)
                        AS maxExecutionSeconds,
                    SUM_ROWS_EXAMINED,
                    SUM_ROWS_SENT,
                    SUM_NO_INDEX_USED,
                    SUM_NO_GOOD_INDEX_USED
                FROM performance_schema.events_statements_summary_by_digest
                WHERE DIGEST_TEXT IS NOT NULL
                ORDER BY SUM_TIMER_WAIT DESC
                LIMIT 10
                """;

        List<Map<String, Object>> topStatements =
                jdbcTemplate.queryForList(digestSql);

        Map<String, Object> result = new LinkedHashMap<>();

        result.put("variables", variables);
        result.put("status", status);
        result.put("topStatementsByTotalLatency", topStatements);

        result.put("note", """
                Slow_queries 是累计慢查询计数。
                slow_query_log 关闭时，不能根据 Slow_queries 为0判断没有慢 SQL。
                SQL Digest 是聚合统计，按总耗时排序，不代表这些语句都超过 long_query_time。
                实际慢 SQL 明细需要结合慢日志文件或其他 SQL 采集方案。
                """);

        return result;
    }

    /**
     * 读取指定全局状态变量。
     */
    private long getGlobalStatusValue(String variableName) {

        String sql = "SHOW GLOBAL STATUS LIKE ?";

        Map<String, Object> row =
                jdbcTemplate.queryForMap(sql, variableName);

        return Long.parseLong(String.valueOf(row.get("Value")));
    }

    /**
     * 保留两位小数。
     */
    private double round2(double value) {
        return Math.round(value * 100.0) / 100.0;
    }
}
