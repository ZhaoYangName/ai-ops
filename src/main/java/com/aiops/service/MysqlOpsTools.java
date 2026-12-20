
package com.aiops.service;

import com.aiops.service.tool.AiTool;
import org.springframework.ai.tool.annotation.Tool;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Component;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

@Component
public class MysqlOpsTools implements AiTool {

    private final JdbcTemplate jdbcTemplate;

    public MysqlOpsTools(JdbcTemplate jdbcTemplate) {
        this.jdbcTemplate = jdbcTemplate;
    }

    /**
     * 查询 MySQL 运行状态
     */
    @Tool(description = "查询MySQL数据库真实运行状态，包括数据库版本、主机、端口、当前连接数、最大连接数、运行时间、慢查询数量、慢查询开关和慢查询时间阈值。当用户询问MySQL数据库状态、运行情况、连接情况或慢查询状态时调用。")
    public Map<String, Object> getMysqlStatus() {

        Map<String, Object> result = new LinkedHashMap<>();

        // 1. 查询数据库基本信息
        Map<String, Object> basicInfo = jdbcTemplate.queryForMap("""
                SELECT
                    VERSION() AS version,
                    DATABASE() AS databaseName,
                    @@hostname AS hostname,
                    @@port AS port,
                    @@global.max_connections AS maxConnections,
                    @@global.slow_query_log AS slowQueryLog,
                    @@global.long_query_time AS longQueryTime
                """);

        result.putAll(basicInfo);

        // 2. 查询数据库运行指标
        List<Map<String, Object>> statusRows =
                jdbcTemplate.queryForList("SHOW GLOBAL STATUS");

        Map<String, String> statusMap = new LinkedHashMap<>();

        for (Map<String, Object> row : statusRows) {
            String name = String.valueOf(row.get("Variable_name"));
            String value = String.valueOf(row.get("Value"));
            statusMap.put(name, value);
        }

        // 3. 提取关键运行指标
        result.put("threadsConnected",
                statusMap.get("Threads_connected"));

        result.put("threadsRunning",
                statusMap.get("Threads_running"));

        result.put("uptime",
                statusMap.get("Uptime"));

        result.put("slowQueries",
                statusMap.get("Slow_queries"));

        result.put("questions",
                statusMap.get("Questions"));

        result.put("abortedConnects",
                statusMap.get("Aborted_connects"));

        // 4. 计算连接使用率
        int currentConnections = Integer.parseInt(
                statusMap.get("Threads_connected"));

        int maxConnections = ((Number) basicInfo.get("maxConnections"))
                .intValue();

        double connectionUsage = maxConnections == 0 ? 0 :
                currentConnections * 100.0 / maxConnections;

        result.put("connectionUsage",
                String.format("%.2f%%", connectionUsage));

        result.put("status", "连接正常");

        return result;
    }
}
