
package com.aiops.service;

import com.google.gson.Gson;
import com.google.gson.JsonObject;
import io.milvus.v2.client.MilvusClientV2;
import io.milvus.v2.service.vector.request.DeleteReq;
import io.milvus.v2.service.vector.request.InsertReq;
import io.milvus.v2.service.vector.request.SearchReq;
import io.milvus.v2.service.vector.request.data.EmbeddedText;
import io.milvus.v2.service.vector.request.data.FloatVec;
import io.milvus.v2.service.vector.response.InsertResp;
import io.milvus.v2.service.vector.response.SearchResp;
import org.springframework.ai.embedding.EmbeddingModel;
import org.springframework.stereotype.Service;

import java.util.*;

@Service
public class MilvusKnowledgeService {

    private static final String COLLECTION_V1 = "ai_ops_knowledge";
    private static final String COLLECTION_V2 = "ai_ops_knowledge_v2";

    // Dense 和 BM25 各自召回 Top 10
    private static final int RETRIEVAL_TOP_K = 10;

    // RRF 融合后提供给 Rerank 的候选数量
    private static final int RRF_CANDIDATE_TOP_K = 10;

    // Rerank 最终返回 Top 5
    private static final int RERANK_TOP_K = 5;

    // RRF 平滑参数
    private static final int RRF_K = 60;

    private final MilvusClientV2 milvusClient;
    private final EmbeddingModel embeddingModel;
    private final RerankService rerankService;

    private final Gson gson = new Gson();

    public MilvusKnowledgeService(
            MilvusClientV2 milvusClient,
            EmbeddingModel embeddingModel,
            RerankService rerankService) {

        this.milvusClient = milvusClient;
        this.embeddingModel = embeddingModel;
        this.rerankService = rerankService;
    }

    /**
     * 写入旧版 Collection，暂时保留兼容。
     */
    public String insertKnowledge(
            String knowledgeId,
            String documentId,
            int chunkIndex,
            String content) {

        float[] vector = embeddingModel.embed(content);

        if (vector.length != 1024) {
            throw new RuntimeException(
                    "向量维度不正确：" + vector.length);
        }

        JsonObject row = new JsonObject();
        row.addProperty("knowledge_id", knowledgeId);
        row.addProperty("document_id", documentId);
        row.addProperty("chunk_index", chunkIndex);
        row.addProperty("content", content);
        row.add("vector", gson.toJsonTree(vector));

        InsertResp response = milvusClient.insert(
                InsertReq.builder()
                        .collectionName(COLLECTION_V1)
                        .data(Collections.singletonList(row))
                        .build()
        );

        return response.toString();
    }

    /**
     * Dense 检索：指定知识库。
     * 统一从 V2 Collection 检索。
     */
    public List<Map<String, Object>> searchKnowledge(
            String knowledgeId,
            String question) {

        float[] vector = embeddingModel.embed(question);

        SearchReq request = SearchReq.builder()
                .collectionName(COLLECTION_V2)
                .annsField("vector")
                .data(Collections.singletonList(new FloatVec(vector)))
                .topK(RETRIEVAL_TOP_K)
                .filter("knowledge_id == {knowledgeId}")
                .filterTemplateValues(
                        Collections.singletonMap("knowledgeId", knowledgeId)
                )
                .outputFields(Arrays.asList(
                        "knowledge_id",
                        "document_id",
                        "chunk_index",
                        "content"
                ))
                .build();

        SearchResp response = milvusClient.search(request);

        return extractDenseResults(response);
    }

    /**
     * Dense 检索：全部知识库。
     */
    public List<Map<String, Object>> searchKnowledge(
            String question) {

        float[] vector = embeddingModel.embed(question);

        SearchReq request = SearchReq.builder()
                .collectionName(COLLECTION_V2)
                .annsField("vector")
                .data(Collections.singletonList(new FloatVec(vector)))
                .topK(RETRIEVAL_TOP_K)
                .outputFields(Arrays.asList(
                        "knowledge_id",
                        "document_id",
                        "chunk_index",
                        "content"
                ))
                .build();

        SearchResp response = milvusClient.search(request);

        return extractDenseResults(response);
    }

    /**
     * 提取 Dense 检索结果。
     */
    private List<Map<String, Object>> extractDenseResults(
            SearchResp response) {

        List<Map<String, Object>> results = new ArrayList<>();

        for (List<SearchResp.SearchResult> hits
                : response.getSearchResults()) {

            for (SearchResp.SearchResult hit : hits) {

                float score = hit.getScore();

                // 暂时保留原来的 Dense 相似度阈值
                if (score < 0.5f) {
                    continue;
                }

                Map<String, Object> item = new HashMap<>();
                item.put("id", hit.getId());
                item.put("score", score);
                item.putAll(hit.getEntity());

                results.add(item);
            }
        }

        return results;
    }

    /**
     * 删除旧版 Collection 中指定文档。
     */
    public void deleteDocument(String documentId) {

        DeleteReq request = DeleteReq.builder()
                .collectionName(COLLECTION_V1)
                .filter("document_id == '" + documentId + "'")
                .build();

        milvusClient.delete(request);
    }

    /**
     * 写入 V2 Collection。
     * Sparse Vector 由 Milvus BM25 Function 自动生成。
     */
    public String insertKnowledgeV2(
            String knowledgeId,
            String documentId,
            int chunkIndex,
            String content) {

        if (content == null || content.isBlank()) {
            throw new IllegalArgumentException("知识内容不能为空");
        }

        float[] vector = embeddingModel.embed(content);

        if (vector.length != 1024) {
            throw new RuntimeException(
                    "向量维度不正确：" + vector.length);
        }

        JsonObject row = new JsonObject();
        row.addProperty("knowledge_id", knowledgeId);
        row.addProperty("document_id", documentId);
        row.addProperty("chunk_index", chunkIndex);
        row.addProperty("content", content);
        row.add("vector", gson.toJsonTree(vector));

        InsertResp response = milvusClient.insert(
                InsertReq.builder()
                        .collectionName(COLLECTION_V2)
                        .data(Collections.singletonList(row))
                        .build()
        );

        return response.toString();
    }

    /**
     * 删除 V2 Collection 中指定文档的所有切片。
     */
    public void deleteDocumentV2(String documentId) {

        milvusClient.delete(
                DeleteReq.builder()
                        .collectionName(COLLECTION_V2)
                        .filter("document_id == \"" + documentId + "\"")
                        .build()
        );
    }

    /**
     * BM25 检索：指定知识库。
     */
    public List<Map<String, Object>> searchKnowledgeBM25(
            String knowledgeId,
            String question) {

        SearchReq request = SearchReq.builder()
                .collectionName(COLLECTION_V2)
                .data(Collections.singletonList(
                        new EmbeddedText(question)))
                .annsField("sparse_vector")
                .topK(RETRIEVAL_TOP_K)
                .filter("knowledge_id == {knowledgeId}")
                .filterTemplateValues(
                        Collections.singletonMap("knowledgeId", knowledgeId)
                )
                .outputFields(Arrays.asList(
                        "knowledge_id",
                        "document_id",
                        "chunk_index",
                        "content"
                ))
                .build();

        SearchResp response = milvusClient.search(request);

        return extractSearchResults(response);
    }

    /**
     * BM25 检索：全部知识库。
     */
    public List<Map<String, Object>> searchKnowledgeBM25(
            String question) {

        SearchReq request = SearchReq.builder()
                .collectionName(COLLECTION_V2)
                .data(Collections.singletonList(
                        new EmbeddedText(question)))
                .annsField("sparse_vector")
                .topK(RETRIEVAL_TOP_K)
                .outputFields(Arrays.asList(
                        "knowledge_id",
                        "document_id",
                        "chunk_index",
                        "content"
                ))
                .build();

        SearchResp response = milvusClient.search(request);

        return extractSearchResults(response);
    }

    /**
     * 提取 BM25 检索结果。
     */
    private List<Map<String, Object>> extractSearchResults(
            SearchResp response) {

        List<Map<String, Object>> results = new ArrayList<>();

        for (List<SearchResp.SearchResult> hits
                : response.getSearchResults()) {

            for (SearchResp.SearchResult hit : hits) {

                Map<String, Object> item = new HashMap<>();
                item.put("id", hit.getId());
                item.put("score", hit.getScore());
                item.putAll(hit.getEntity());

                results.add(item);
            }
        }

        return results;
    }

    /**
     * 混合检索 + RRF + Rerank：指定知识库。
     */
    public List<Map<String, Object>> searchKnowledgeHybrid(
            String knowledgeId,
            String question) {

        // 1. Dense 检索
        List<Map<String, Object>> denseResults =
                searchKnowledge(knowledgeId, question);

        // 2. BM25 检索
        List<Map<String, Object>> bm25Results =
                searchKnowledgeBM25(knowledgeId, question);

        // 3. RRF 融合，保留 Top 10 候选
        List<Map<String, Object>> rrfResults =
                mergeByRrf(
                        denseResults,
                        bm25Results,
                        RRF_CANDIDATE_TOP_K
                );

        // 4. Rerank 重新排序，最终返回 Top 5
        return rerankService.rerank(
                question,
                rrfResults,
                RERANK_TOP_K
        );
    }

    /**
     * 混合检索 + RRF + Rerank：全部知识库。
     */
    public List<Map<String, Object>> searchKnowledgeHybrid(
            String question) {

        // 1. Dense 检索
        List<Map<String, Object>> denseResults =
                searchKnowledge(question);

        // 2. BM25 检索
        List<Map<String, Object>> bm25Results =
                searchKnowledgeBM25(question);

        // 3. RRF 融合，保留 Top 10 候选
        List<Map<String, Object>> rrfResults =
                mergeByRrf(
                        denseResults,
                        bm25Results,
                        RRF_CANDIDATE_TOP_K
                );

        // 4. Rerank 重新排序，最终返回 Top 5
        return rerankService.rerank(
                question,
                rrfResults,
                RERANK_TOP_K
        );
    }

    /**
     * RRF 排名融合。
     */
    private List<Map<String, Object>> mergeByRrf(
            List<Map<String, Object>> denseResults,
            List<Map<String, Object>> bm25Results,
            int topK) {

        Map<String, Map<String, Object>> mergedMap =
                new HashMap<>();

        // 处理 Dense 结果
        for (int i = 0; i < denseResults.size(); i++) {

            Map<String, Object> item = denseResults.get(i);

            String key = buildChunkKey(item);

            double rrfScore = 1.0 / (RRF_K + i + 1);

            Map<String, Object> merged = new HashMap<>(item);

            merged.put("denseRank", i + 1);
            merged.put("denseScore", item.get("score"));
            merged.put("bm25Rank", null);
            merged.put("bm25Score", null);
            merged.put("rrfScore", rrfScore);

            mergedMap.put(key, merged);
        }

        // 处理 BM25 结果
        for (int i = 0; i < bm25Results.size(); i++) {

            Map<String, Object> item = bm25Results.get(i);

            String key = buildChunkKey(item);

            double rrfScore = 1.0 / (RRF_K + i + 1);

            Map<String, Object> merged = mergedMap.get(key);

            if (merged == null) {

                merged = new HashMap<>(item);

                merged.put("denseRank", null);
                merged.put("denseScore", null);
                merged.put("bm25Rank", i + 1);
                merged.put("bm25Score", item.get("score"));
                merged.put("rrfScore", rrfScore);

                mergedMap.put(key, merged);

            } else {

                double oldScore =
                        ((Number) merged.get("rrfScore")).doubleValue();

                merged.put("rrfScore", oldScore + rrfScore);
                merged.put("bm25Rank", i + 1);
                merged.put("bm25Score", item.get("score"));
            }
        }

        // RRF 分数降序排序
        List<Map<String, Object>> results =
                new ArrayList<>(mergedMap.values());

        results.sort((a, b) ->
                Double.compare(
                        ((Number) b.get("rrfScore")).doubleValue(),
                        ((Number) a.get("rrfScore")).doubleValue()
                )
        );

        return results.stream()
                .limit(topK)
                .toList();
    }

    /**
     * 使用知识库、文档、切片编号构建唯一标识。
     */
    private String buildChunkKey(Map<String, Object> item) {

        return item.get("knowledge_id") + "_"
                + item.get("document_id") + "_"
                + item.get("chunk_index");
    }
}
