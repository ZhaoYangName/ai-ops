
package com.aiops.controller;

import com.aiops.service.EmbeddingService;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/embedding")
public class EmbeddingController {

    private final EmbeddingService embeddingService;

    public EmbeddingController(EmbeddingService embeddingService) {
        this.embeddingService = embeddingService;
    }

    @GetMapping("/test")
    public Map<String, Object> test() {

        List<Float> vector = embeddingService.embed(
                "Redis连接超时，检查Redis服务是否正常"
        );

        return Map.of(
                "dimension", vector.size(),
                "vector", vector
        );
    }
}
