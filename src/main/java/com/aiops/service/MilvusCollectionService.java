
package com.aiops.service;

import io.milvus.common.clientenum.FunctionType;
import io.milvus.v2.client.MilvusClientV2;
import io.milvus.v2.common.DataType;
import io.milvus.v2.common.IndexParam;
import io.milvus.v2.service.collection.request.AddFieldReq;
import io.milvus.v2.service.collection.request.CreateCollectionReq;
import org.springframework.stereotype.Service;

import java.util.Arrays;
import java.util.HashMap;
import java.util.Map;

import java.util.Collections;

@Service
public class MilvusCollectionService {

    private final MilvusClientV2 milvusClient;

    public MilvusCollectionService(MilvusClientV2 milvusClient) {
        this.milvusClient = milvusClient;
    }

    /**
     * 创建正式知识库 Collection
     */
    public void createKnowledgeCollection() {

        // 1. 创建 Schema
        CreateCollectionReq.CollectionSchema schema =
                MilvusClientV2.CreateSchema();

        // 主键：自动生成
        schema.addField(AddFieldReq.builder()
                .fieldName("id")
                .dataType(DataType.Int64)
                .isPrimaryKey(true)
                .autoID(true)
                .build());

        // 知识库 ID
        schema.addField(AddFieldReq.builder()
                .fieldName("knowledge_id")
                .dataType(DataType.VarChar)
                .maxLength(64)
                .build());

        // 文档 ID
        schema.addField(AddFieldReq.builder()
                .fieldName("document_id")
                .dataType(DataType.VarChar)
                .maxLength(64)
                .build());

        // 切片序号 文本切片序号
        schema.addField(AddFieldReq.builder()
                .fieldName("chunk_index")
                .dataType(DataType.Int64)
                .build());

        // 切片原文 切片后的原始文本
        schema.addField(AddFieldReq.builder()
                .fieldName("content")
                .dataType(DataType.VarChar)
                .maxLength(8192)
                .build());

        // BGE-M3 向量：1024 维 BGE-M3 生成的向量
        schema.addField(AddFieldReq.builder()
                .fieldName("vector")
                .dataType(DataType.FloatVector)
                .dimension(1024)
                .build());

        // 2. 创建向量索引，使用余弦相似度
        IndexParam indexParam = IndexParam.builder()
                .fieldName("vector")
                .metricType(IndexParam.MetricType.COSINE)
                .build();

        // 3. 创建 Collection
        CreateCollectionReq request = CreateCollectionReq.builder()
                .collectionName("ai_ops_knowledge")
                .collectionSchema(schema)
                .indexParams(Collections.singletonList(indexParam))
                .build();

        milvusClient.createCollection(request);
    }


    /**
     * 创建支持 Dense + BM25 的 V2 知识库 Collection
     */
    public void createKnowledgeCollectionV2() {

        // 1. 创建 Schema
        CreateCollectionReq.CollectionSchema schema =
                MilvusClientV2.CreateSchema();

        // 主键
        schema.addField(AddFieldReq.builder()
                .fieldName("id")
                .dataType(DataType.Int64)
                .isPrimaryKey(true)
                .autoID(true)
                .build());

        // 知识库 ID
        schema.addField(AddFieldReq.builder()
                .fieldName("knowledge_id")
                .dataType(DataType.VarChar)
                .maxLength(64)
                .build());

        // 文档 ID
        schema.addField(AddFieldReq.builder()
                .fieldName("document_id")
                .dataType(DataType.VarChar)
                .maxLength(64)
                .build());

        // 切片序号
        schema.addField(AddFieldReq.builder()
                .fieldName("chunk_index")
                .dataType(DataType.Int64)
                .build());

        // 原始文本，开启中文 Analyzer
        Map<String, Object> analyzerParams = new HashMap<>();
        analyzerParams.put("type", "chinese");

        schema.addField(AddFieldReq.builder()
                .fieldName("content")
                .dataType(DataType.VarChar)
                .maxLength(8192)
                .enableAnalyzer(true)
                .analyzerParams(analyzerParams)
                .build());

        // Dense Vector：BGE-M3 1024 维
        schema.addField(AddFieldReq.builder()
                .fieldName("vector")
                .dataType(DataType.FloatVector)
                .dimension(1024)
                .build());

        // Sparse Vector：由 BM25 Function 自动生成
        schema.addField(AddFieldReq.builder()
                .fieldName("sparse_vector")
                .dataType(DataType.SparseFloatVector)
                .build());

        // 2. 定义 BM25 Function
        schema.addFunction(
                CreateCollectionReq.Function.builder()
                        .name("content_bm25")
                        .functionType(FunctionType.BM25)
                        .inputFieldNames(
                                Collections.singletonList("content"))
                        .outputFieldNames(
                                Collections.singletonList("sparse_vector"))
                        .build()
        );

        // 3. Dense 向量索引
        IndexParam denseIndex = IndexParam.builder()
                .fieldName("vector")
                .metricType(IndexParam.MetricType.COSINE)
                .build();

        // 4. Sparse 向量索引
        IndexParam sparseIndex = IndexParam.builder()
                .fieldName("sparse_vector")
                .metricType(IndexParam.MetricType.BM25)
                .build();

        // 5. 创建 V2 Collection
        CreateCollectionReq request = CreateCollectionReq.builder()
                .collectionName("ai_ops_knowledge_v2")
                .collectionSchema(schema)
                .indexParams(Arrays.asList(
                        denseIndex,
                        sparseIndex
                ))
                .build();

        milvusClient.createCollection(request);
    }

}
