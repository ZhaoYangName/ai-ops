
package com.aiops.controller;

import com.aiops.service.MilvusKnowledgeService;
import org.springframework.web.bind.annotation.*;

import java.util.Map;

@RestController
@RequestMapping("/knowledge")
public class MilvusKnowledgeController {

    private final MilvusKnowledgeService knowledgeService;

    public MilvusKnowledgeController(
            MilvusKnowledgeService knowledgeService) {
        this.knowledgeService = knowledgeService;
    }

    @GetMapping("/insert-test")
    public Map<String, Object> insertTest() {

        String result = knowledgeService.insertKnowledge(
                "knowledge_001",
                "document_001",
                0,
                "Redis连接超时，首先检查Redis服务是否正常运行，"
                        + "然后检查服务器网络连接、防火墙配置以及Redis端口是否开放。"
        );

        return Map.of(
                "message", "知识向量写入成功",
                "result", result
        );
    }

//    @GetMapping("/search-test")
//    public Map<String, Object> searchTest(
//            @RequestParam String question) {
//
//        return Map.of(
//                "question", question,
//                "results", knowledgeService.searchKnowledge(question, question)
//        );
//    }
}
