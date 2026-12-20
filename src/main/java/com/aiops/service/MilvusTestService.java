
package com.aiops.service;

import io.milvus.v2.client.MilvusClientV2;
import io.milvus.v2.service.collection.request.CreateCollectionReq;
import org.springframework.stereotype.Service;

@Service
public class MilvusTestService {

    private final MilvusClientV2 milvusClient;

    public MilvusTestService(MilvusClientV2 milvusClient) {
        this.milvusClient = milvusClient;
    }

    public void createCollection() {

        CreateCollectionReq request = CreateCollectionReq.builder()
                .collectionName("ai_ops_test")
                .dimension(4)
                .build();

        milvusClient.createCollection(request);
    }
}
