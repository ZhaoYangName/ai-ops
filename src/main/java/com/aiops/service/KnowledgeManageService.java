
package com.aiops.service;

import com.aiops.entity.KnowledgeBase;
import com.aiops.entity.KnowledgeDocument;
import com.aiops.mapper.KnowledgeBaseMapper;
import com.aiops.mapper.KnowledgeDocumentMapper;
import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import org.springframework.stereotype.Service;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

@Service
public class KnowledgeManageService {

    private final KnowledgeBaseMapper knowledgeBaseMapper;
    private final KnowledgeDocumentMapper knowledgeDocumentMapper;
    private final MilvusKnowledgeService milvusKnowledgeService;

    public KnowledgeManageService(
            KnowledgeBaseMapper knowledgeBaseMapper,
            KnowledgeDocumentMapper knowledgeDocumentMapper,
            MilvusKnowledgeService milvusKnowledgeService) {
        this.knowledgeBaseMapper = knowledgeBaseMapper;
        this.knowledgeDocumentMapper = knowledgeDocumentMapper;
        this.milvusKnowledgeService = milvusKnowledgeService;
    }

    /**
     * 查询所有知识库
     */
    public List<KnowledgeBase> listKnowledgeBases() {
        return knowledgeBaseMapper.selectList(
                new LambdaQueryWrapper<KnowledgeBase>()
                        .orderByDesc(KnowledgeBase::getCreateTime)
        );
    }

    /**
     * 查询指定知识库下的文档
     */
    public List<KnowledgeDocument> listDocuments(String knowledgeId) {

        // 先检查知识库是否存在
        KnowledgeBase knowledgeBase = knowledgeBaseMapper.selectOne(
                new LambdaQueryWrapper<KnowledgeBase>()
                        .eq(KnowledgeBase::getKnowledgeId, knowledgeId)
        );

        if (knowledgeBase == null) {
            throw new IllegalArgumentException("知识库不存在：" + knowledgeId);
        }

        return knowledgeDocumentMapper.selectList(
                new LambdaQueryWrapper<KnowledgeDocument>()
                        .eq(KnowledgeDocument::getKnowledgeId, knowledgeId)
                        .orderByDesc(KnowledgeDocument::getCreateTime)
        );
    }


    /**
     * 创建知识库
     */
    public Map<String, Object> createKnowledgeBase(
            String name, String description) {

        // 1. 校验名称
        if (name == null || name.isBlank()) {
            throw new IllegalArgumentException("知识库名称不能为空");
        }

        // 2. 生成知识库ID
        String knowledgeId = "knowledge_" + UUID.randomUUID();

        // 3. 创建实体
        KnowledgeBase knowledgeBase = new KnowledgeBase();
        knowledgeBase.setKnowledgeId(knowledgeId);
        knowledgeBase.setName(name);
        knowledgeBase.setDescription(description);

        // 4. 保存到MySQL
        knowledgeBaseMapper.insert(knowledgeBase);

        // 5. 返回结果
        Map<String, Object> result = new HashMap<>();
        result.put("knowledgeId", knowledgeId);
        result.put("name", name);
        result.put("description", description);
        result.put("message", "知识库创建成功");

        return result;
    }


    /**
     * 删除知识库中的指定文档
     */
    public Map<String, Object> deleteDocument(
            String knowledgeId, String documentId) {

        // 1. 查询文档，确认它属于指定知识库
        KnowledgeDocument document = knowledgeDocumentMapper.selectOne(
                new LambdaQueryWrapper<KnowledgeDocument>()
                        .eq(KnowledgeDocument::getKnowledgeId, knowledgeId)
                        .eq(KnowledgeDocument::getDocumentId, documentId)
        );

        if (document == null) {
            throw new IllegalArgumentException("文档不存在或不属于该知识库");
        }

        // 2. 删除 Milvus 中该文档的全部向量
        milvusKnowledgeService.deleteDocument(documentId);

        // 3. 删除 MySQL 文档记录
        knowledgeDocumentMapper.deleteById(document.getId());

        // 4. 删除本地 PDF 文件
        boolean fileDeleted = false;
        String filePath = document.getFilePath();

        try {
            if (filePath != null && !filePath.isBlank()) {
                fileDeleted = java.nio.file.Files.deleteIfExists(
                        java.nio.file.Paths.get(filePath)
                );
            }
        } catch (java.io.IOException e) {
            // 数据库和向量已删除，但本地文件清理失败
            // 返回提示，后续可以安排清理任务
        }

        Map<String, Object> result = new HashMap<>();
        result.put("knowledgeId", knowledgeId);
        result.put("documentId", documentId);
        result.put("fileDeleted", fileDeleted);
        result.put("message", "文档及其向量数据删除成功");

        if (!fileDeleted) {
            result.put("fileMessage", "本地文件未删除或文件不存在，请检查上传目录");
        }

        return result;
    }


    /**
     * 删除知识库
     */
    public Map<String, Object> deleteKnowledgeBase(String knowledgeId) {

        // 1. 查询知识库是否存在
        KnowledgeBase knowledgeBase = knowledgeBaseMapper.selectOne(
                new LambdaQueryWrapper<KnowledgeBase>()
                        .eq(KnowledgeBase::getKnowledgeId, knowledgeId)
        );

        if (knowledgeBase == null) {
            throw new IllegalArgumentException("知识库不存在：" + knowledgeId);
        }

        // 2. 检查知识库下是否还有文档
        Long documentCount = knowledgeDocumentMapper.selectCount(
                new LambdaQueryWrapper<KnowledgeDocument>()
                        .eq(KnowledgeDocument::getKnowledgeId, knowledgeId)
        );

        if (documentCount != null && documentCount > 0) {
            throw new IllegalArgumentException(
                    "该知识库下还有 " + documentCount + " 个文档，请先删除文档"
            );
        }

        // 3. 删除知识库
        knowledgeBaseMapper.deleteById(knowledgeBase.getId());

        Map<String, Object> result = new HashMap<>();
        result.put("knowledgeId", knowledgeId);
        result.put("message", "知识库删除成功");

        return result;
    }


    /**
     * 查询文档详情
     */
    public KnowledgeDocument getDocument(
            String knowledgeId, String documentId) {

        KnowledgeDocument document = knowledgeDocumentMapper.selectOne(
                new LambdaQueryWrapper<KnowledgeDocument>()
                        .eq(KnowledgeDocument::getKnowledgeId, knowledgeId)
                        .eq(KnowledgeDocument::getDocumentId, documentId)
        );

        if (document == null) {
            throw new IllegalArgumentException("文档不存在");
        }

        return document;
    }

}
