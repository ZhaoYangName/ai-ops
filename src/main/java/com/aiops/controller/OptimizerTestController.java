
package com.aiops.controller;

import com.aiops.entity.AiDiagnosticReport;
import com.aiops.entity.ReportEvaluation;
import com.aiops.service.SessionChatService;
import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.springframework.web.bind.annotation.*;

import java.util.Map;

@RestController
@RequestMapping("/ai/test")
public class OptimizerTestController {

    private final SessionChatService sessionChatService;
    private final ObjectMapper objectMapper;

    public OptimizerTestController(
            SessionChatService sessionChatService,
            ObjectMapper objectMapper) {
        this.sessionChatService = sessionChatService;
        this.objectMapper = objectMapper;
    }

    @PostMapping("/optimizer")
    public AiDiagnosticReport optimize(
            @RequestBody Map<String, Object> request) throws JsonProcessingException {

        String question = (String) request.get("question");
        Object contextObject = request.get("context");

        String context;

        if (contextObject instanceof String) {
            context = (String) contextObject;
        } else {
            context = objectMapper.writeValueAsString(contextObject);
        }

        AiDiagnosticReport report = objectMapper.convertValue(
                request.get("report"),
                AiDiagnosticReport.class
        );

        ReportEvaluation evaluation = objectMapper.convertValue(
                request.get("evaluation"),
                ReportEvaluation.class
        );

        return sessionChatService.optimizeDiagnosticReport(
                question,
                context,
                report,
                evaluation
        );
    }
}
