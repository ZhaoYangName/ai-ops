
package com.aiops.controller;

import com.aiops.service.MilvusCollectionService;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/milvus")
public class MilvusCollectionController {

    private final MilvusCollectionService collectionService;

    public MilvusCollectionController(
            MilvusCollectionService collectionService) {
        this.collectionService = collectionService;
    }

    @PostMapping("/create-knowledge")
    public String createKnowledgeCollection() {
        collectionService.createKnowledgeCollection();
        return "知识库 Collection 创建成功";
    }

    @PostMapping("/create-knowledge-v2")
    public String createKnowledgeCollectionV2() {
        collectionService.createKnowledgeCollectionV2();
        return "知识库 Collection-v2 创建成功";
    }
}
