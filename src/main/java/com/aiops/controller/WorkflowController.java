
package com.aiops.controller;

import com.aiops.service.workflow.MysqlDiagnosticWorkflow;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.Map;

@RestController
@RequestMapping("/workflow")
public class WorkflowController {

    private final MysqlDiagnosticWorkflow mysqlDiagnosticWorkflow;

    public WorkflowController(
            MysqlDiagnosticWorkflow mysqlDiagnosticWorkflow) {
        this.mysqlDiagnosticWorkflow = mysqlDiagnosticWorkflow;
    }

    /**
     * 执行 MySQL 综合巡检工作流
     */
    @PostMapping("/mysql/diagnostic")
    public Map<String, Object> mysqlDiagnostic() {
        return mysqlDiagnosticWorkflow.execute();
    }
}
