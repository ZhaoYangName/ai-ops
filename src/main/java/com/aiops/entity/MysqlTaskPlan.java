package com.aiops.entity;

import com.aiops.service.workflow.WorkerTaskType;
import lombok.Data;

import java.util.List;

@Data
public class MysqlTaskPlan {

    /**
     * 本次诊断任务的整体目标
     */
    private String objective;

    /**
     * Orchestrator 拆分出来的诊断任务
     */
    private List<WorkerTaskType> tasks;

    /**
     * 任务规划理由
     */
    private String reasoning;
}