
package com.aiops.service;

import org.springframework.stereotype.Service;

import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

@Service
public class RagService {

    private final MilvusKnowledgeService knowledgeService;
    private final DeepSeekService deepSeekService;

    public RagService(
            MilvusKnowledgeService knowledgeService,
            DeepSeekService deepSeekService) {
        this.knowledgeService = knowledgeService;
        this.deepSeekService = deepSeekService;
    }

    /**
     * RAG 问答
     */

    public Map<String, Object> ask(String knowledgeId, String question) {

        if (knowledgeId == null || knowledgeId.isBlank()) {
            throw new IllegalArgumentException("知识库ID不能为空");
        }

        if (question == null || question.isBlank()) {
            throw new IllegalArgumentException("问题不能为空");
        }

        // 1. 在指定知识库中检索相关内容
        List<Map<String, Object>> searchResults =
                knowledgeService.searchKnowledge(knowledgeId, question);

        // 没有检索到知识，直接返回
        if (searchResults == null || searchResults.isEmpty()) {
            Map<String, Object> result = new HashMap<>();
            result.put("knowledgeId", knowledgeId);
            result.put("question", question);
            result.put("answer", "当前知识库未检索到相关内容，暂时无法根据知识库回答该问题。");
            result.put("references", Collections.emptyList());
            return result;
        }

        // 2. 组装知识库上下文
        String context = searchResults.stream()
                .map(item -> String.valueOf(item.get("content")))
                .collect(Collectors.joining("\n\n"));

        // 3. 调用 DeepSeek 生成回答
        String answer = deepSeekService.chatWithContext(question, context);

        // 4. 返回回答和参考资料
        Map<String, Object> result = new HashMap<>(4);
        result.put("knowledgeId", knowledgeId);
        result.put("question", question);
        result.put("answer", answer);
        result.put("references", searchResults);

        return result;
    }

    public Map<String, Object> ask(String question) {

        // 1. 检索所有知识库
        List<Map<String, Object>> searchResults =
                knowledgeService.searchKnowledge(question);

        // 2. 没有检索到相关知识
        if (searchResults == null || searchResults.isEmpty()) {
            Map<String, Object> result = new HashMap<>();
            result.put("question", question);
            result.put("answer", "所有知识库中均未检索到相关内容，暂时无法回答该问题。");
            result.put("references", Collections.emptyList());
            return result;
        }

        // 3. 拼接知识上下文
        String context = searchResults.stream()
                .map(item -> String.valueOf(item.get("content")))
                .collect(Collectors.joining("\n\n"));

        // 4. 调用 DeepSeek
        String answer = deepSeekService.chatWithContext(question, context);

        // 5. 返回结果
        Map<String, Object> result = new HashMap<>();
        result.put("question", question);
        result.put("answer", answer);
        result.put("references", searchResults);

        return result;
    }
}
