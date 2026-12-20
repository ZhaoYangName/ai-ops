
package com.aiops.service;

import com.google.gson.Gson;
import com.google.gson.JsonObject;
import io.milvus.v2.client.MilvusClientV2;
import io.milvus.v2.service.vector.request.DeleteReq;
import io.milvus.v2.service.vector.request.InsertReq;
import io.milvus.v2.service.vector.response.InsertResp;
import io.milvus.v2.service.vector.request.data.EmbeddedText;
import org.springframework.ai.embedding.EmbeddingModel;
import org.springframework.stereotype.Service;
import io.milvus.v2.service.vector.request.SearchReq;
import io.milvus.v2.service.vector.request.data.FloatVec;
import io.milvus.v2.service.vector.response.SearchResp;

import java.util.*;

@Service
public class MilvusKnowledgeService {

    private final MilvusClientV2 milvusClient;
    private final EmbeddingModel embeddingModel;
    private final Gson gson = new Gson();

    public MilvusKnowledgeService(
            MilvusClientV2 milvusClient,
            EmbeddingModel embeddingModel) {
        this.milvusClient = milvusClient;
        this.embeddingModel = embeddingModel;
    }

    /**
     * 将知识文本转换为向量，并写入 Milvus
     */
    public String insertKnowledge(
            String knowledgeId,
            String documentId,
            int chunkIndex,
            String content) {

        // 1. 调用 BGE-M3 生成 1024 维向量
        float[] vector = embeddingModel.embed(content);

        if (vector.length != 1024) {
            throw new RuntimeException(
                    "向量维度不正确：" + vector.length);
        }

        // 2. 组装 Milvus 数据
        JsonObject row = new JsonObject();

        // id 是 autoID，交给 Milvus 自动生成，不需要传
        row.addProperty("knowledge_id", knowledgeId);
        row.addProperty("document_id", documentId);
        row.addProperty("chunk_index", chunkIndex);
        row.addProperty("content", content);
        row.add("vector", gson.toJsonTree(vector));

        // 3. 插入 Milvus
        InsertResp response = milvusClient.insert(
                InsertReq.builder()
                        .collectionName("ai_ops_knowledge")
                        .data(Collections.singletonList(row))
                        .build()
        );

        return response.toString();
    }


    /**
     * 根据问题进行向量相似度检索
     */
    public List<Map<String, Object>> searchKnowledge(
            String knowledgeId, String question){

        // 1. 将用户问题转换成向量
        float[] vector = embeddingModel.embed(question);

        // 2. 构建 Milvus 检索请求
        SearchReq request = SearchReq.builder()
                .collectionName("ai_ops_knowledge")
                .annsField("vector")
                .data(Collections.singletonList(new FloatVec(vector)))
                .topK(3)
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
        // 3. 执行检索
        SearchResp response = milvusClient.search(request);

        // 4. 提取检索结果
        List<Map<String, Object>> results = new ArrayList<>();

        for (List<SearchResp.SearchResult> hits
                : response.getSearchResults()) {

            for (SearchResp.SearchResult hit : hits) {
                float score = hit.getScore();

                // 低于阈值的结果不返回
                if (score < 0.5f) {
                    continue;
                }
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
     * 根据问题进行向量相似度检索
     */
    public List<Map<String, Object>> searchKnowledge(String question){

        // 1. 将用户问题转换成向量
        float[] vector = embeddingModel.embed(question);

        // 2. 构建 Milvus 检索请求
        SearchReq request = SearchReq.builder()
                .collectionName("ai_ops_knowledge")
                .annsField("vector")
                .data(Collections.singletonList(new FloatVec(vector)))
                .topK(3)
                .outputFields(Arrays.asList(
                        "knowledge_id",
                        "document_id",
                        "chunk_index",
                        "content"
                ))
                .build();
        // 3. 执行检索
        SearchResp response = milvusClient.search(request);

        // 4. 提取检索结果
        List<Map<String, Object>> results = new ArrayList<>();

        for (List<SearchResp.SearchResult> hits
                : response.getSearchResults()) {

            for (SearchResp.SearchResult hit : hits) {
                float score = hit.getScore();

                // 低于阈值的结果不返回
                if (score < 0.5f) {
                    continue;
                }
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
     * 删除指定文档的所有向量数据
     */
    public void deleteDocument(String documentId) {

        DeleteReq request = DeleteReq.builder()
                .collectionName("ai_ops_knowledge")
                .filter("document_id == '" + documentId + "'")
                .build();

        milvusClient.delete(request);
    }

    /**
     * 将知识文本转换为 Dense Vector，并写入 V2 Collection。
     * Sparse Vector 由 Milvus BM25 Function 自动生成。
     */
    public String insertKnowledgeV2(
            String knowledgeId,
            String documentId,
            int chunkIndex,
            String content) {

        // 1. 参数校验
        if (content == null || content.isBlank()) {
            throw new IllegalArgumentException("知识内容不能为空");
        }

        // 2. 生成 Dense Vector
        float[] vector = embeddingModel.embed(content);

        if (vector.length != 1024) {
            throw new RuntimeException(
                    "向量维度不正确：" + vector.length);
        }

        // 3. 组装数据
        JsonObject row = new JsonObject();

        row.addProperty("knowledge_id", knowledgeId);
        row.addProperty("document_id", documentId);
        row.addProperty("chunk_index", chunkIndex);
        row.addProperty("content", content);
        row.add("vector", gson.toJsonTree(vector));

        // 注意：不需要手动传 sparse_vector
        // Milvus 根据 content 自动执行 BM25 Function

        // 4. 写入 V2 Collection
        InsertResp response = milvusClient.insert(
                InsertReq.builder()
                        .collectionName("ai_ops_knowledge_v2")
                        .data(Collections.singletonList(row))
                        .build()
        );

        return response.toString();
    }


    /**
     * 删除 V2 Collection 中指定文档的所有切片
     */
    public void deleteDocumentV2(String documentId) {

        milvusClient.delete(
                DeleteReq.builder()
                        .collectionName("ai_ops_knowledge_v2")
                        .filter("document_id == \"" + documentId + "\"")
                        .build()
        );
    }


    /**
     * BM25 关键词检索（指定知识库）
     */
    public List<Map<String, Object>> searchKnowledgeBM25(
            String knowledgeId,
            String question) {

        SearchReq request = SearchReq.builder()
                .collectionName("ai_ops_knowledge_v2")
                .data(Collections.singletonList(
                        new EmbeddedText(question)))
                .annsField("sparse_vector")
                .topK(3)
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
     * BM25 关键词检索（全部知识库）
     */
    public List<Map<String, Object>> searchKnowledgeBM25(
            String question) {

        SearchReq request = SearchReq.builder()
                .collectionName("ai_ops_knowledge_v2")
                .data(Collections.singletonList(
                        new EmbeddedText(question)))
                .annsField("sparse_vector")
                .topK(3)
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
     * 提取 Milvus 检索结果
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
}
