
package com.aiops.controller;

import com.aiops.service.RagService;
import org.springframework.web.bind.annotation.*;

import java.util.Map;

/**
 * 问答接口
 */
@RestController
@RequestMapping("/rag")
public class RagController {

    private final RagService ragService;

    public RagController(RagService ragService) {
        this.ragService = ragService;
    }


    @GetMapping("/ask")
    public Map<String, Object> ask(
            @RequestParam(required = false) String knowledgeId,
            @RequestParam String question) {

        if (knowledgeId == null || knowledgeId.isBlank()) {
            return ragService.ask(question);
        }

        return ragService.ask(knowledgeId, question);
    }
}
