
package com.aiops.service;

import com.google.gson.Gson;
import com.google.gson.JsonObject;
import io.milvus.v2.client.MilvusClientV2;
import io.milvus.v2.common.DataType;
import io.milvus.v2.common.IndexParam;
import io.milvus.v2.common.ConsistencyLevel;
import io.milvus.v2.service.collection.request.AddFieldReq;
import io.milvus.v2.service.collection.request.CreateCollectionReq;
import io.milvus.v2.service.collection.request.LoadCollectionReq;
import io.milvus.v2.service.vector.request.InsertReq;
import io.milvus.v2.service.vector.request.SearchReq;
import io.milvus.v2.service.vector.request.data.FloatVec;
import io.milvus.v2.service.vector.response.SearchResp;
import org.springframework.stereotype.Service;

import java.util.*;

@Service
public class MilvusVectorService {

    private static final String COLLECTION =
            "ai_ops_knowledge_demo";

    private final MilvusClientV2 milvusClient;

    private final Gson gson = new Gson();

    public MilvusVectorService(MilvusClientV2 milvusClient) {
        this.milvusClient = milvusClient;
    }

    /**
     * 创建知识向量集合，并写入模拟数据
     */
    public void initData() {

        // 1. 创建 Collection Schema
        CreateCollectionReq.CollectionSchema schema =
                milvusClient.createSchema();

        schema.addField(AddFieldReq.builder()
                .fieldName("id")
                .dataType(DataType.Int64)
                .isPrimaryKey(true)
                .autoID(false)
                .build());

        schema.addField(AddFieldReq.builder()
                .fieldName("content")
                .dataType(DataType.VarChar)
                .maxLength(2000)
                .build());

        schema.addField(AddFieldReq.builder()
                .fieldName("embedding")
                .dataType(DataType.FloatVector)
                .dimension(4)
                .build());

        // 2. 创建向量索引
        IndexParam indexParam = IndexParam.builder()
                .fieldName("embedding")
                .metricType(IndexParam.MetricType.COSINE)
                .build();

        CreateCollectionReq request =
                CreateCollectionReq.builder()
                        .collectionName(COLLECTION)
                        .collectionSchema(schema)
                        .indexParams(Collections.singletonList(indexParam))
                        .build();

        milvusClient.createCollection(request);

        // 3. 准备模拟知识数据
        List<JsonObject> rows = new ArrayList<>();

        rows.add(createRow(
                1L,
                "Redis连接超时，可以检查Redis服务状态、网络连通性、连接池配置以及超时时间。",
                new float[]{0.9f, 0.1f, 0.1f, 0.1f}
        ));

        rows.add(createRow(
                2L,
                "MySQL出现慢SQL，可以通过慢查询日志定位SQL，使用EXPLAIN分析执行计划，并检查索引。",
                new float[]{0.1f, 0.9f, 0.1f, 0.1f}
        ));

        rows.add(createRow(
                3L,
                "Kafka消费者积压，可以检查消费速度、消费者数量、分区分配以及消息处理耗时。",
                new float[]{0.1f, 0.1f, 0.9f, 0.1f}
        ));

        // 4. 写入 Milvus
        milvusClient.insert(InsertReq.builder()
                .collectionName(COLLECTION)
                .data(rows)
                .build());

        // 5. 加载 Collection，供后续检索使用
        milvusClient.loadCollection(
                LoadCollectionReq.builder()
                        .collectionName(COLLECTION)
                        .build()
        );
    }

    private JsonObject createRow(
            Long id, String content, float[] vector) {

        JsonObject row = new JsonObject();

        row.addProperty("id", id);
        row.addProperty("content", content);
        row.add("embedding", gson.toJsonTree(vector));

        return row;
    }

    /**
     * 根据查询向量检索最相似的知识
     */
    public List<Map<String, Object>> search(float[] vector) {

        SearchReq request = SearchReq.builder()
                .collectionName(COLLECTION)
                .data(Collections.singletonList(new FloatVec(vector)))
                .annsField("embedding")
                .limit(3)
                .outputFields(Collections.singletonList("content"))
                .consistencyLevel(ConsistencyLevel.STRONG)
                .build();

        SearchResp response = milvusClient.search(request);

        List<Map<String, Object>> result = new ArrayList<>();

        for (SearchResp.SearchResult hit :
                response.getSearchResults().get(0)) {

            Map<String, Object> item = new HashMap<>();

            item.put("id", hit.getId());
            item.put("score", hit.getScore());
            item.put("content", hit.getEntity().get("content"));

            result.add(item);
        }

        return result;
    }
}
