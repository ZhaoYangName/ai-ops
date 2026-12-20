
package com.aiops.service;

import org.springframework.stereotype.Service;

import java.util.ArrayList;
import java.util.List;

@Service
public class TextChunkService {

    private static final int CHUNK_SIZE = 500;
    private static final int OVERLAP_SIZE = 50;

    public List<String> split(String text) {
        List<String> chunks = new ArrayList<>();

        if (text == null || text.isBlank()) {
            return chunks;
        }

        // 清理文本中的多余空白
        text = text.replaceAll("[\\t\\x0B\\f]+", " ")
                .replaceAll(" +", " ")
                .trim();

        int start = 0;

        while (start < text.length()) {
            int end = Math.min(start + CHUNK_SIZE, text.length());

            String chunk = text.substring(start, end).trim();

            if (!chunk.isBlank()) {
                chunks.add(chunk);
            }

            if (end == text.length()) {
                break;
            }

            start = end - OVERLAP_SIZE;
        }

        return chunks;
    }
}
