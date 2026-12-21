
package com.aiops.service;

import com.aiops.entity.AiDiagnosticReport;
import com.aiops.entity.KnowledgeBase;
import com.aiops.service.tool.AiToolRegistry;
import com.aiops.service.trace.ToolExecutionTraceCollector;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.web.multipart.MultipartFile;

import java.io.IOException;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

@Service
@RequiredArgsConstructor
public class AiService {

    private final MilvusKnowledgeService knowledgeService;
    private final KnowledgeBaseService knowledgeBaseService;
    private final AiToolRegistry toolRegistry;
    private final SessionChatService sessionChatService;

    /**
     * 原有普通文本问答
     */
    public Map<String, Object> ask(
            String knowledgeId,
            String question,
            String conversationId) {

        validate(question, conversationId);

        // 1. 确定知识库
        String selectedKnowledgeId = knowledgeId;
        String routingMethod = "MANUAL";

        if (selectedKnowledgeId == null || selectedKnowledgeId.isBlank()) {
            List<KnowledgeBase> knowledgeBases = knowledgeBaseService.list();

            selectedKnowledgeId =
                    sessionChatService.routeKnowledgeBase(question, knowledgeBases);

            routingMethod = selectedKnowledgeId == null ? "ALL" : "AUTO";
        }

        // 2. RAG 检索
        List<Map<String, Object>> searchResults =
                searchKnowledge(selectedKnowledgeId, question);

        // 3. 组装上下文
        String context = buildContext(searchResults);

        // 4. 普通文本回答 + Trace
        String answer;
        List<Map<String, Object>> toolExecutions;

        try (ToolExecutionTraceCollector.TraceSession trace =
                     ToolExecutionTraceCollector.open()) {

            answer = sessionChatService.chat(
                    question, context, conversationId);

            toolExecutions = trace.getExecutions();
        }

        // 5. 返回结果
        Map<String, Object> result = new HashMap<>();

        result.put("question", question);
        result.put("knowledgeId", knowledgeId);
        result.put("selectedKnowledgeId", selectedKnowledgeId);
        result.put("routingMethod", routingMethod);
        result.put("conversationId", conversationId);
        result.put("answer", answer);
        result.put("references", searchResults);
        result.put("toolCount", toolRegistry.getToolCount());
        result.put("toolExecutions", toolExecutions);
        result.put("toolCallCount", toolExecutions.size());

        return result;
    }

    /**
     * 新增：结构化输出问答
     */
    public Map<String, Object> askForReport(
            String knowledgeId,
            String question,
            String conversationId) {

        validate(question, conversationId);

        // 1. 知识库自动路由
        String selectedKnowledgeId = knowledgeId;
        String routingMethod = "MANUAL";

        if (selectedKnowledgeId == null || selectedKnowledgeId.isBlank()) {
            List<KnowledgeBase> knowledgeBases = knowledgeBaseService.list();

            selectedKnowledgeId =
                    sessionChatService.routeKnowledgeBase(question, knowledgeBases);

            routingMethod = selectedKnowledgeId == null ? "ALL" : "AUTO";
        }

        // 2. RAG 检索
        List<Map<String, Object>> searchResults =
                searchKnowledge(selectedKnowledgeId, question);

        // 3. 组装上下文
        String context = buildContext(searchResults);

        // 4. 结构化输出 + Trace
        AiDiagnosticReport report;
        List<Map<String, Object>> toolExecutions;

        try (ToolExecutionTraceCollector.TraceSession trace =
                     ToolExecutionTraceCollector.open()) {

            report = sessionChatService.chatForReport(
                    question, context, conversationId);

            toolExecutions = trace.getExecutions();
        }

        // 5. 返回结果
        Map<String, Object> result = new HashMap<>();

        result.put("question", question);
        result.put("selectedKnowledgeId", selectedKnowledgeId);
        result.put("routingMethod", routingMethod);
        result.put("conversationId", conversationId);
        result.put("report", report);
        result.put("references", searchResults);
        result.put("toolCount", toolRegistry.getToolCount());
        result.put("toolExecutions", toolExecutions);
        result.put("toolCallCount", toolExecutions.size());

        return result;
    }

    /**
     * 混合知识检索：Dense + BM25 + RRF + Rerank
     */
    private List<Map<String, Object>> searchKnowledge(
            String knowledgeId,
            String question) {

        List<Map<String, Object>> results;

        if (knowledgeId != null && !knowledgeId.isBlank()) {

            // 指定知识库：Dense + BM25 + RRF + Rerank
            results = knowledgeService.searchKnowledgeHybrid(
                    knowledgeId,
                    question
            );

        } else {

            // 全部知识库：Dense + BM25 + RRF + Rerank
            results = knowledgeService.searchKnowledgeHybrid(question);
        }

        return results == null ? List.of() : results;
    }

    /**
     * 组装 RAG 上下文
     */
    private String buildContext(List<Map<String, Object>> searchResults) {

        StringBuilder context = new StringBuilder();

        for (Map<String, Object> item : searchResults) {
            context.append("知识库ID：")
                    .append(item.get("knowledge_id")).append("\n");

            context.append("文档ID：")
                    .append(item.get("document_id")).append("\n");

            context.append("切片编号：")
                    .append(item.get("chunk_index")).append("\n");

            context.append("内容：")
                    .append(item.get("content")).append("\n\n");
        }

        if (searchResults.isEmpty()) {
            context.append("知识库中没有检索到相关资料。");
        }

        return context.toString();
    }

    /**
     * 参数校验
     */
    private void validate(String question, String conversationId) {

        if (question == null || question.isBlank()) {
            throw new IllegalArgumentException("问题不能为空");
        }

        if (conversationId == null || conversationId.isBlank()) {
            throw new IllegalArgumentException("conversationId不能为空");
        }
    }

    public Map<String, Object> askWithImage(
            String knowledgeId,
            String question,
            String conversationId,
            MultipartFile file) throws IOException {

        // 1. 参数校验
        validate(question, conversationId);

        if (file == null || file.isEmpty()) {
            throw new IllegalArgumentException("图片不能为空");
        }

        // 2. 知识库路由
        String selectedKnowledgeId = knowledgeId;
        String routingMethod = "MANUAL";

        if (selectedKnowledgeId == null || selectedKnowledgeId.isBlank()) {
            List<KnowledgeBase> knowledgeBases = knowledgeBaseService.list();

            selectedKnowledgeId = sessionChatService.routeKnowledgeBase(
                    question, knowledgeBases);

            routingMethod = selectedKnowledgeId == null ? "ALL" : "AUTO";
        }

        // 3. RAG 检索
        List<Map<String, Object>> references =
                searchKnowledge(selectedKnowledgeId, question);

        // 4. 构建上下文
        String context = buildContext(references);

        // 5. 图片问答 + Tool Trace
        String answer;
        List<Map<String, Object>> toolExecutions;

        try (ToolExecutionTraceCollector.TraceSession trace =
                     ToolExecutionTraceCollector.open()) {

            answer = sessionChatService.chatWithImage(
                    question, context, conversationId, file);

            toolExecutions = trace.getExecutions();
        }

        // 6. 统一返回结构
        Map<String, Object> result = new HashMap<>();

        result.put("question", question);
        result.put("knowledgeId", knowledgeId);
        result.put("selectedKnowledgeId", selectedKnowledgeId);
        result.put("routingMethod", routingMethod);
        result.put("conversationId", conversationId);
        result.put("answer", answer);
        result.put("references", references);
        result.put("toolCount", toolRegistry.getToolCount());
        result.put("toolExecutions", toolExecutions);
        result.put("toolCallCount", toolExecutions.size());

        return result;
    }

    public Map<String, Object> askWithImageForReport(
            String knowledgeId,
            String question,
            String conversationId,
            MultipartFile file) throws IOException {

        // 1. 参数校验
        validate(question, conversationId);

        if (file == null || file.isEmpty()) {
            throw new IllegalArgumentException("图片不能为空");
        }

        // 2. 知识库路由
        String selectedKnowledgeId = knowledgeId;
        String routingMethod = "MANUAL";

        if (selectedKnowledgeId == null || selectedKnowledgeId.isBlank()) {
            List<KnowledgeBase> knowledgeBases = knowledgeBaseService.list();

            selectedKnowledgeId = sessionChatService.routeKnowledgeBase(
                    question, knowledgeBases);

            routingMethod = selectedKnowledgeId == null ? "ALL" : "AUTO";
        }

        // 3. RAG 检索
        List<Map<String, Object>> references =
                searchKnowledge(selectedKnowledgeId, question);

        // 4. 构建上下文
        String context = buildContext(references);

        // 5. 图片 + 工具 + RAG + 结构化输出 + Trace
        AiDiagnosticReport report;
        List<Map<String, Object>> toolExecutions;

        try (ToolExecutionTraceCollector.TraceSession trace =
                     ToolExecutionTraceCollector.open()) {

            report = sessionChatService.chatWithImageForReport(
                    question, context, conversationId, file);

            toolExecutions = trace.getExecutions();
        }

        // 6. 返回
        Map<String, Object> result = new HashMap<>();

        result.put("question", question);
        result.put("knowledgeId", knowledgeId);
        result.put("selectedKnowledgeId", selectedKnowledgeId);
        result.put("routingMethod", routingMethod);
        result.put("conversationId", conversationId);
        result.put("report", report);
        result.put("references", references);
        result.put("toolCount", toolRegistry.getToolCount());
        result.put("toolExecutions", toolExecutions);
        result.put("toolCallCount", toolExecutions.size());

        return result;
    }
}
