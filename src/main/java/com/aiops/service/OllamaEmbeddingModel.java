
package com.aiops.service;

import org.springframework.ai.document.Document;
import org.springframework.ai.embedding.Embedding;
import org.springframework.ai.embedding.EmbeddingModel;
import org.springframework.ai.embedding.EmbeddingRequest;
import org.springframework.ai.embedding.EmbeddingResponse;
import org.springframework.context.annotation.Primary;
import org.springframework.stereotype.Component;

import java.util.ArrayList;
import java.util.List;

@Component
@Primary
public class OllamaEmbeddingModel implements EmbeddingModel {

    private final EmbeddingService embeddingService;

    public OllamaEmbeddingModel(EmbeddingService embeddingService) {
        this.embeddingService = embeddingService;
    }

    @Override
    public EmbeddingResponse call(EmbeddingRequest request) {

        List<String> texts = request.getInstructions();
        List<Embedding> embeddings = new ArrayList<>();

        for (int i = 0; i < texts.size(); i++) {

            List<Float> vector = embeddingService.embed(texts.get(i));

            float[] output = new float[vector.size()];

            for (int j = 0; j < vector.size(); j++) {
                output[j] = vector.get(j);
            }

            embeddings.add(new Embedding(output, i));
        }

        return new EmbeddingResponse(embeddings);
    }

    @Override
    public float[] embed(Document document) {
        return embed(document.getText());
    }

    @Override
    public int dimensions() {
        return 1024;
    }
}
