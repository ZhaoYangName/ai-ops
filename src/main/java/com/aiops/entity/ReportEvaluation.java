
package com.aiops.entity;

import lombok.Data;

import java.util.List;

@Data
public class ReportEvaluation {

    /**
     * 是否通过评估
     */
    private Boolean passed;

    /**
     * 评估得分，0-100
     */
    private Integer score;

    /**
     * 发现的问题
     */
    private List<String> issues;

    /**
     * 给 Optimizer 的具体修改意见
     */
    private String feedback;
}
