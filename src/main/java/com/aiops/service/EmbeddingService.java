
package com.aiops.service;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.web.client.RestClient;
import tools.jackson.databind.JsonNode;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

@Service
public class EmbeddingService {

    private final RestClient restClient;

    @Value("${ollama.embedding.model}")
    private String model;

    public EmbeddingService(
            @Value("${ollama.base-url}") String baseUrl) {
        this.restClient = RestClient.builder()
                .baseUrl(baseUrl)
                .build();
    }

    /**
     * 将文本转换为向量
     */
    public List<Float> embed(String text) {

        Map<String, Object> request = Map.of(
                "model", model,
                "prompt", text
        );
        JsonNode response = restClient.post()
                .uri("/api/embeddings")
                .body(request)
                .retrieve()
                .body(JsonNode.class);


        if (response == null || !response.has("embedding")) {
            throw new RuntimeException("Embedding 向量生成失败");
        }

        List<Float> vector = new ArrayList<>();

        response.get("embedding").forEach(
                value -> vector.add(value.floatValue())
        );

        return vector;

    }
}
