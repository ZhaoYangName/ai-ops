
package com.aiops.controller;

import com.aiops.entity.KnowledgeBase;
import com.aiops.entity.KnowledgeDocument;
import com.aiops.service.KnowledgeManageService;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/knowledge")
public class KnowledgeController {

    private final KnowledgeManageService knowledgeManageService;

    public KnowledgeController(KnowledgeManageService knowledgeManageService) {
        this.knowledgeManageService = knowledgeManageService;
    }

    /**
     * 查询所有知识库
     */
    @GetMapping("/list")
    public List<KnowledgeBase> listKnowledgeBases() {
        return knowledgeManageService.listKnowledgeBases();
    }

    /**
     * 查询指定知识库下的文档
     */
    @GetMapping("/{knowledgeId}/documents")
    public List<KnowledgeDocument> listDocuments(
            @PathVariable String knowledgeId) {
        return knowledgeManageService.listDocuments(knowledgeId);
    }


    /**
     * 创建知识库
     */
    @PostMapping("/create")
    public Map<String, Object> createKnowledgeBase(
            @RequestBody Map<String, String> params) {

        String name = params.get("name");
        String description = params.get("description");

        return knowledgeManageService.createKnowledgeBase(
                name, description);
    }


    /**
     * 删除指定知识库中的文档
     */
    @DeleteMapping("/{knowledgeId}/documents/{documentId}")
    public Map<String, Object> deleteDocument(
            @PathVariable String knowledgeId,
            @PathVariable String documentId) {

        return knowledgeManageService.deleteDocument(
                knowledgeId, documentId);
    }



    /**
     * 删除知识库
     */
    @DeleteMapping("/{knowledgeId}")
    public Map<String, Object> deleteKnowledgeBase(
            @PathVariable String knowledgeId) {

        return knowledgeManageService.deleteKnowledgeBase(knowledgeId);
    }


    /**
     * 查询文档详情
     */
    @GetMapping("/{knowledgeId}/documents/{documentId}")
    public KnowledgeDocument getDocument(
            @PathVariable String knowledgeId,
            @PathVariable String documentId) {

        return knowledgeManageService.getDocument(
                knowledgeId, documentId);
    }

}
