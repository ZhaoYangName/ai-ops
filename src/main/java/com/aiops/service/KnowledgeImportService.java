
package com.aiops.service;

import com.aiops.entity.KnowledgeBase;
import com.aiops.entity.KnowledgeDocument;
import com.aiops.mapper.KnowledgeBaseMapper;
import com.aiops.mapper.KnowledgeDocumentMapper;
import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import org.springframework.stereotype.Service;

import java.io.File;
import java.io.IOException;
import java.time.LocalDateTime;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

@Service
public class KnowledgeImportService {

    private final PdfParserService pdfParserService;
    private final TextChunkService textChunkService;
    private final MilvusKnowledgeService milvusKnowledgeService;
    private final KnowledgeBaseMapper knowledgeBaseMapper;
    private final KnowledgeDocumentMapper knowledgeDocumentMapper;
    private final FileHashService fileHashService;

    public KnowledgeImportService(
            PdfParserService pdfParserService,
            TextChunkService textChunkService,
            MilvusKnowledgeService milvusKnowledgeService,
            KnowledgeBaseMapper knowledgeBaseMapper,
            KnowledgeDocumentMapper knowledgeDocumentMapper,
            FileHashService fileHashService) {

        this.pdfParserService = pdfParserService;
        this.textChunkService = textChunkService;
        this.milvusKnowledgeService = milvusKnowledgeService;
        this.knowledgeBaseMapper = knowledgeBaseMapper;
        this.knowledgeDocumentMapper = knowledgeDocumentMapper;
        this.fileHashService = fileHashService;
    }

    public Map<String, Object> importPdf(
            String knowledgeId,
            String knowledgeName,
            String description,
            String filePath,
            String originalFilename,
            String storedFilename,
            Long fileSize) throws IOException {

        // 1. 自动确定知识库信息
        String finalKnowledgeId = resolveKnowledgeId(
                knowledgeId, originalFilename);

        String finalKnowledgeName = resolveKnowledgeName(
                knowledgeName, originalFilename, finalKnowledgeId);

        String finalDescription = resolveDescription(
                description, finalKnowledgeId);

        // 2. 确保知识库存在，不存在则自动创建
        KnowledgeBase knowledgeBase = knowledgeBaseMapper.selectOne(
                new LambdaQueryWrapper<KnowledgeBase>()
                        .eq(KnowledgeBase::getKnowledgeId, finalKnowledgeId)
        );

        boolean knowledgeCreated = false;

        if (knowledgeBase == null) {
            knowledgeBase = new KnowledgeBase();
            knowledgeBase.setKnowledgeId(finalKnowledgeId);
            knowledgeBase.setName(finalKnowledgeName);
            knowledgeBase.setDescription(finalDescription);
            knowledgeBase.setCreateTime(LocalDateTime.now());
            knowledgeBase.setUpdateTime(LocalDateTime.now());

            knowledgeBaseMapper.insert(knowledgeBase);
            knowledgeCreated = true;
        }

        // 3. 计算文件 SHA-256
        String fileHash = fileHashService.calculateSha256(
                java.nio.file.Paths.get(filePath)
        );

        // 4. 检查重复文件
        Long count = knowledgeDocumentMapper.selectCount(
                new LambdaQueryWrapper<KnowledgeDocument>()
                        .eq(KnowledgeDocument::getKnowledgeId, finalKnowledgeId)
                        .eq(KnowledgeDocument::getFileHash, fileHash)
                        .ne(KnowledgeDocument::getStatus, 2)
        );

        if (count != null && count > 0) {
            throw new IllegalArgumentException(
                    "该文件已经导入过当前知识库，无需重复上传"
            );
        }

        // 5. 创建文档记录
        String documentId = "document_" + UUID.randomUUID();

        KnowledgeDocument document = new KnowledgeDocument();
        document.setDocumentId(documentId);
        document.setKnowledgeId(finalKnowledgeId);
        document.setOriginalFilename(originalFilename);
        document.setStoredFilename(storedFilename);
        document.setFilePath(filePath);
        document.setFileSize(fileSize);
        document.setFileHash(fileHash);
        document.setStatus(0);

        knowledgeDocumentMapper.insert(document);

        try {
            // 6. 解析 PDF
            String content = pdfParserService.parse(new File(filePath));

            if (content == null || content.isBlank()) {
                throw new RuntimeException("PDF 未解析到有效文本");
            }

            // 7. 文本切片
            List<String> chunks = textChunkService.split(content);

            if (chunks == null || chunks.isEmpty()) {
                throw new RuntimeException("PDF 未解析到有效文本切片");
            }

            // 8. 写入 Milvus V2 Collection
            // Dense Vector 由 Java 生成
            // Sparse Vector 由 Milvus BM25 Function 自动生成
            for (int i = 0; i < chunks.size(); i++) {
                milvusKnowledgeService.insertKnowledgeV2(
                        finalKnowledgeId,
                        documentId,
                        i,
                        chunks.get(i)
                );
            }

            // 9. 更新文档状态
            document.setChunkCount(chunks.size());
            document.setStatus(1);
            document.setErrorMessage(null);

            knowledgeDocumentMapper.updateById(document);

            // 10. 返回结果
            Map<String, Object> result = new HashMap<>();

            result.put("knowledgeId", finalKnowledgeId);
            result.put("knowledgeName", finalKnowledgeName);
            result.put("knowledgeCreated", knowledgeCreated);
            result.put("documentId", documentId);
            result.put("originalFilename", originalFilename);
            result.put("totalChunks", chunks.size());
            result.put("status", 1);
            result.put("message", "知识文档导入成功");

            return result;

        } catch (Exception e) {

            // 清理已经写入 V2 Collection 的向量
            try {
                milvusKnowledgeService.deleteDocumentV2(documentId);
            } catch (Exception cleanupException) {
                e.addSuppressed(cleanupException);
            }

            // 更新文档失败状态
            document.setStatus(2);

            String errorMessage = e.getMessage();

            if (errorMessage == null) {
                errorMessage = e.getClass().getSimpleName();
            }

            if (e.getSuppressed().length > 0) {
                errorMessage += "；Milvus V2 向量清理失败："
                        + e.getSuppressed()[0].getMessage();
            }

            document.setErrorMessage(errorMessage);
            knowledgeDocumentMapper.updateById(document);

            throw new RuntimeException(
                    "PDF 导入失败：" + errorMessage, e);
        }
    }

    /**
     * 根据文件名自动确定知识库 ID
     */
    private String resolveKnowledgeId(
            String knowledgeId, String filename) {

        if (knowledgeId != null && !knowledgeId.isBlank()) {
            return knowledgeId.trim();
        }

        String lower = filename.toLowerCase();

        if (lower.contains("mysql")) {
            return "knowledge_mysql";
        }

        if (lower.contains("redis")) {
            return "knowledge_redis";
        }

        return "knowledge_" + UUID.randomUUID();
    }

    /**
     * 自动确定知识库名称
     */
    private String resolveKnowledgeName(
            String knowledgeName,
            String filename,
            String knowledgeId) {

        if (knowledgeName != null && !knowledgeName.isBlank()) {
            return knowledgeName.trim();
        }

        if ("knowledge_mysql".equals(knowledgeId)) {
            return "MySQL 运维知识库";
        }

        if ("knowledge_redis".equals(knowledgeId)) {
            return "Redis 运维知识库";
        }

        int index = filename.lastIndexOf(".");
        return index > 0 ? filename.substring(0, index) : filename;
    }

    /**
     * 自动确定知识库描述
     */
    private String resolveDescription(
            String description, String knowledgeId) {

        if (description != null && !description.isBlank()) {
            return description.trim();
        }

        if ("knowledge_mysql".equals(knowledgeId)) {
            return "MySQL 数据库运维、连接数管理、连接池、慢 SQL、索引优化、事务锁、InnoDB 缓冲池、数据库巡检及故障排查。";
        }

        if ("knowledge_redis".equals(knowledgeId)) {
            return "Redis 运维管理、缓存、连接管理、持久化、主从复制、集群、性能监控及故障排查。";
        }

        return "由文档上传自动创建的知识库。";
    }
}
