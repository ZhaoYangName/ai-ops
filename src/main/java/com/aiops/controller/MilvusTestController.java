
package com.aiops.controller;

import com.aiops.service.MilvusTestService;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.HashMap;
import java.util.Map;

@RestController
public class MilvusTestController {

    private final MilvusTestService milvusTestService;

    public MilvusTestController(MilvusTestService milvusTestService) {
        this.milvusTestService = milvusTestService;
    }

    @GetMapping("/milvus/create")
    public Map<String, Object> create() {
        Map<String, Object> result = new HashMap<>();

        try {
            milvusTestService.createCollection();
            result.put("success", true);
            result.put("message", "Collection created successfully");
        } catch (Exception e) {
            result.put("success", false);
            result.put("message", e.getMessage());
        }

        return result;
    }
}
