package com.aiops.entity;

import lombok.Data;

import java.util.List;

@Data
public class AiDiagnosticReport {

    /**
     * 诊断对象，例如 MySQL、Redis、Linux
     */
    private String target;

    /**
     * 总体结论
     */
    private String conclusion;

    /**
     * 风险等级：NORMAL、WARNING、CRITICAL、UNKNOWN
     */
    private String riskLevel;

    /**
     * 发现的问题
     */
    private List<String> problems;

    /**
     * 原因分析
     */
    private List<String> causes;

    /**
     * 处理建议
     */
    private List<String> suggestions;
}