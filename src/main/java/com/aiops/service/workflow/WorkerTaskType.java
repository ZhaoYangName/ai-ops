package com.aiops.service.workflow;

public enum WorkerTaskType {

    /**
     * MySQL 性能指标
     */
    PERFORMANCE_METRICS,

    /**
     * MySQL 连接分布
     */
    CONNECTION_DISTRIBUTION,

    /**
     * MySQL 长事务
     */
    LONG_TRANSACTIONS,

    /**
     * MySQL 锁等待
     */
    LOCK_WAITS,

    /**
     * MySQL 慢查询诊断
     */
    SLOW_QUERY_DIAGNOSTICS,

    /**
     * MySQL 活跃进程
     */
    ACTIVE_PROCESSES,

    /**
     * MySQL 当前 QPS
     */
    CURRENT_QPS
}