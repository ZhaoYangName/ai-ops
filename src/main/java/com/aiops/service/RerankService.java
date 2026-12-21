
package com.aiops.service;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.stereotype.Service;
import org.springframework.web.client.RestClient;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

@Service
public class RerankService {

    private static final String RERANK_URL =
            "https://api.siliconflow.cn/v1/rerank";

    private final RestClient restClient;

    @Value("${siliconflow.api-key}")
    private String apiKey;

    @Value("${siliconflow.rerank.model:BAAI/bge-reranker-v2-m3}")
    private String model;

    public RerankService(RestClient.Builder builder) {
        this.restClient = builder.build();
    }

    /**
     * 对 RRF 检索结果进行重排序
     *
     * @param query      用户问题
     * @param candidates RRF 检索候选结果
     * @param topN       最终保留数量
     * @return Rerank 排序后的原始检索结果
     */
    public List<Map<String, Object>> rerank(
            String query,
            List<Map<String, Object>> candidates,
            int topN) {

        if (query == null || query.isBlank()) {
            throw new IllegalArgumentException("Rerank 查询内容不能为空");
        }

        if (candidates == null || candidates.isEmpty()) {
            return new ArrayList<>();
        }

        if (topN <= 0) {
            throw new IllegalArgumentException("topN 必须大于 0");
        }

        // 1. 提取候选文档文本
        List<String> documents = new ArrayList<>();

        for (Map<String, Object> candidate : candidates) {
            Object content = candidate.get("content");

            if (content == null || content.toString().isBlank()) {
                throw new IllegalArgumentException(
                        "候选检索结果存在空 content");
            }

            documents.add(content.toString());
        }

        // 2. 组装云端 API 请求
        Map<String, Object> requestBody = new LinkedHashMap<>();
        requestBody.put("model", model);
        requestBody.put("query", query);
        requestBody.put("documents", documents);
        requestBody.put("top_n", Math.min(topN, candidates.size()));
        requestBody.put("return_documents", true);

        // 3. 调用 SiliconFlow Rerank API
        Map<?, ?> response = restClient.post()
                .uri(RERANK_URL)
                .header(HttpHeaders.AUTHORIZATION, "Bearer " + apiKey)
                .contentType(MediaType.APPLICATION_JSON)
                .body(requestBody)
                .retrieve()
                .body(Map.class);

        if (response == null || !(response.get("results") instanceof List<?> results)) {
            throw new IllegalStateException("Rerank API 返回结果为空或格式异常");
        }

        // 4. 根据返回的 index 找回原始候选结果
        List<Map<String, Object>> rerankedResults = new ArrayList<>();

        int rank = 1;

        for (Object item : results) {

            if (!(item instanceof Map<?, ?> result)) {
                continue;
            }

            Object indexObject = result.get("index");
            Object scoreObject = result.get("relevance_score");

            if (!(indexObject instanceof Number indexNumber)
                    || !(scoreObject instanceof Number scoreNumber)) {
                continue;
            }

            int index = indexNumber.intValue();

            if (index < 0 || index >= candidates.size()) {
                continue;
            }

            // 保留原始检索结果中的全部字段
            Map<String, Object> original =
                    new LinkedHashMap<>(candidates.get(index));

            // 增加 Rerank 结果字段
            original.put("rerankScore", scoreNumber.doubleValue());
            original.put("rerankRank", rank++);

            rerankedResults.add(original);
        }

        return rerankedResults;
    }
}
