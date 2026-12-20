
package com.aiops.controller;

import com.aiops.service.MilvusVectorService;
import org.springframework.web.bind.annotation.*;

import java.util.HashMap;
import java.util.Map;

@RestController
@RequestMapping("/milvus/vector")
public class MilvusVectorController {

    private final MilvusVectorService vectorService;

    public MilvusVectorController(
            MilvusVectorService vectorService) {
        this.vectorService = vectorService;
    }

    /**
     * 初始化集合并写入模拟数据
     */
    @PostMapping("/init")
    public Map<String, Object> init() {

        Map<String, Object> result = new HashMap<>();

        try {
            vectorService.initData();
            result.put("success", true);
            result.put("message", "向量数据写入成功");
        } catch (Exception e) {
            result.put("success", false);
            result.put("message", e.getMessage());
        }

        return result;
    }

    /**
     * 测试向量搜索
     */
    @GetMapping("/search")
    public Map<String, Object> search() {

        // 模拟一个接近 Redis 故障知识的查询向量
        float[] queryVector = {0.85f, 0.15f, 0.1f, 0.1f};

        Map<String, Object> result = new HashMap<>();

        try {
            result.put("success", true);
            result.put("data", vectorService.search(queryVector));
        } catch (Exception e) {
            result.put("success", false);
            result.put("message", e.getMessage());
        }

        return result;
    }
}
