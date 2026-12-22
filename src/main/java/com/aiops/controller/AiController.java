package com.aiops.controller;

import com.aiops.entity.MysqlTaskPlan;
import com.aiops.service.AiService;
import com.aiops.service.SessionChatService;
import com.aiops.service.workflow.OrchestratorWorkersWorkflow;
import com.aiops.service.workflow.RoutingWorkflow;
import com.aiops.service.workflow.WorkflowRouteType;
import org.springframework.http.MediaType;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;

import java.io.IOException;
import java.util.LinkedHashMap;
import java.util.Map;

@RestController
@RequestMapping("/ai")
public class AiController {

    private final AiService aiService;
    private final SessionChatService sessionChatService;
    private final RoutingWorkflow routingWorkflow;
    private final OrchestratorWorkersWorkflow orchestratorWorkersWorkflow;

    public AiController(
            AiService aiService,
            SessionChatService sessionChatService,
            RoutingWorkflow routingWorkflow,
            OrchestratorWorkersWorkflow orchestratorWorkersWorkflow) {
        this.aiService = aiService;
        this.sessionChatService = sessionChatService;
        this.routingWorkflow = routingWorkflow;
        this.orchestratorWorkersWorkflow = orchestratorWorkersWorkflow;
    }

    @GetMapping("/ask")
    public Map<String, Object> ask(
            @RequestParam(required = false) String knowledgeId,
            @RequestParam String question,
            @RequestParam String conversationId) {

        return aiService.ask(knowledgeId, question, conversationId);
    }

    @GetMapping("/ask/report")
    public Map<String, Object> askForReport(
            @RequestParam(required = false) String knowledgeId,
            @RequestParam String question,
            @RequestParam String conversationId) {

        return aiService.askForReport(
                knowledgeId, question, conversationId);
    }

    @PostMapping(
            value = "/ask/image",
            consumes = MediaType.MULTIPART_FORM_DATA_VALUE
    )
    public Map<String, Object> askWithImage(
            @RequestParam("file") MultipartFile file,
            @RequestParam("question") String question,
            @RequestParam(required = false) String knowledgeId,
            @RequestParam String conversationId
    ) throws IOException {

        return aiService.askWithImage(
                knowledgeId, question, conversationId, file);
    }

    @PostMapping(
            value = "/ask/image/report",
            consumes = MediaType.MULTIPART_FORM_DATA_VALUE
    )
    public Map<String, Object> askWithImageForReport(
            @RequestParam(required = false) String knowledgeId,
            @RequestParam String question,
            @RequestParam String conversationId,
            @RequestPart("file") MultipartFile file) throws IOException {

        return aiService.askWithImageForReport(
                knowledgeId, question, conversationId, file);
    }

    @GetMapping("/workflow/route")
    public Map<String, Object> testWorkflowRoute(
            @RequestParam String question) {

        WorkflowRouteType routeType =
                sessionChatService.routeWorkflow(question);

        Map<String, Object> result = new LinkedHashMap<>();
        result.put("question", question);
        result.put("routeType", routeType);

        return result;
    }

    @PostMapping("/workflow/route/execute")
    public Map<String, Object> executeRoutingWorkflow(
            @RequestBody Map<String, String> request) {

        String question = request.get("question");
        String conversationId = request.get("conversationId");

        if (question == null || question.isBlank()) {
            throw new IllegalArgumentException("question 不能为空");
        }

        if (conversationId == null || conversationId.isBlank()) {
            throw new IllegalArgumentException("conversationId 不能为空");
        }

        return routingWorkflow.execute(question, conversationId);
    }

    @PostMapping("/workflow/orchestrator/plan")
    public MysqlTaskPlan testOrchestratorPlan(
            @RequestBody Map<String, String> request) {

        String question = request.get("question");

        if (question == null || question.isBlank()) {
            throw new IllegalArgumentException("question 不能为空");
        }

        return sessionChatService.planMysqlTasks(question);
    }

    @PostMapping("/workflow/orchestrator/execute")
    public Map<String, Object> executeOrchestratorWorkflow(
            @RequestBody Map<String, String> request) {

        String question = request.get("question");

        if (question == null || question.isBlank()) {
            throw new IllegalArgumentException("question 不能为空");
        }

        return orchestratorWorkersWorkflow.execute(question);
    }
}