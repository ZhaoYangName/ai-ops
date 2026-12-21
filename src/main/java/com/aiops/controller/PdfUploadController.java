
package com.aiops.controller;

import com.aiops.service.KnowledgeImportService;
import com.aiops.service.MilvusKnowledgeService;
import com.aiops.service.PdfParserService;
import com.aiops.service.TextChunkService;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.List;
import java.util.Map;
import java.util.UUID;

@RestController
@RequestMapping("/document")

public class PdfUploadController {

    private final PdfParserService pdfParserService;
    private final TextChunkService textChunkService;
    private final KnowledgeImportService knowledgeImportService;
    private final MilvusKnowledgeService milvusKnowledgeService;


    @Value("${aiops.file.upload-dir}")
    private String uploadDir;


    public PdfUploadController(PdfParserService pdfParserService, TextChunkService textChunkService,
                               KnowledgeImportService knowledgeImportService, MilvusKnowledgeService milvusKnowledgeService) {
        this.pdfParserService = pdfParserService;
        this.textChunkService = textChunkService;
        this.knowledgeImportService = knowledgeImportService;
        this.milvusKnowledgeService = milvusKnowledgeService;
    }

    /**
     * 上传 PDF 并提取文本
     * 仅用于文件上传和 PDF 解析测试，不写入知识库
     */
    @PostMapping("/upload")
    public Map<String, Object> upload(
            @RequestParam("file") MultipartFile file)
            throws IOException {

        if (file.isEmpty()) {
            throw new RuntimeException("上传文件不能为空");
        }

        String originalFilename = file.getOriginalFilename();

        if (originalFilename == null
                || !originalFilename.toLowerCase().endsWith(".pdf")) {
            throw new RuntimeException("目前只支持 PDF 文件");
        }

        // 1. 创建上传目录
        Path directory = Paths.get(uploadDir);
        Files.createDirectories(directory);

        // 2. 生成新的文件名
        String filename = UUID.randomUUID() + ".pdf";
        Path targetPath = directory.resolve(filename);

        // 3. 保存文件
        file.transferTo(targetPath);

        // 4. 提取 PDF 文本
        String content = pdfParserService.parse(targetPath.toFile());

        return Map.of(
                "message", "PDF 上传及解析成功",
                "originalFilename", originalFilename,
                "storedFilename", filename,
                "filePath", targetPath.toString(),
                "textLength", content.length(),
                "contentPreview", content.substring(
                        0, Math.min(content.length(), 1000))
        );
    }

    /**
     * PDF 文本切片测试
     */
    @GetMapping("/chunk-test")
    public Map<String, Object> chunkTest(
            @RequestParam("filePath") String filePath)
            throws IOException {

        String content = pdfParserService.parse(
                Paths.get(filePath).toFile());

        List<String> chunks = textChunkService.split(content);

        return Map.of(
                "totalChunks", chunks.size(),
                "chunks", chunks
        );
    }

    /**
     * 导入 PDF 到知识库
     * 通过 KnowledgeImportService 完成：
     * PDF 解析 -> 文本切片 -> Dense 向量生成 -> Milvus V2 入库
     * Sparse Vector 由 Milvus BM25 Function 自动生成
     */
    @PostMapping("/import")
    public Map<String, Object> importPdf(
            @RequestParam("file") MultipartFile file,
            @RequestParam(value = "knowledgeId", required = false) String knowledgeId,
            @RequestParam(value = "knowledgeName", required = false) String knowledgeName,
            @RequestParam(value = "description", required = false) String description)
            throws IOException {

        if (file.isEmpty()) {
            throw new IllegalArgumentException("上传文件不能为空");
        }

        String originalFilename = file.getOriginalFilename();

        if (originalFilename == null
                || !originalFilename.toLowerCase().endsWith(".pdf")) {
            throw new IllegalArgumentException("目前只支持 PDF 文件");
        }

        // 1. 生成存储文件名
        String storedFilename = UUID.randomUUID() + ".pdf";

        // 2. 创建上传目录
        Path uploadPath = Paths.get(uploadDir);
        Files.createDirectories(uploadPath);

        // 3. 保存 PDF 文件
        Path targetPath = uploadPath.resolve(storedFilename);
        file.transferTo(targetPath.toFile());

        // 4. 调用知识库导入服务
        try {
            return knowledgeImportService.importPdf(
                    knowledgeId,
                    knowledgeName,
                    description,
                    targetPath.toString(),
                    originalFilename,
                    storedFilename,
                    file.getSize()
            );

        } catch (Exception e) {

            // 导入失败时删除上传的 PDF 文件
            try {
                Files.deleteIfExists(targetPath);
            } catch (IOException deleteException) {
                e.addSuppressed(deleteException);
            }

            throw e;
        }
    }


    /**
     * BM25 关键词检索测试
     */
    @GetMapping("/bm25-test")
    public List<Map<String, Object>> bm25Test(
            @RequestParam String question,
            @RequestParam(required = false) String knowledgeId) {

        if (knowledgeId == null || knowledgeId.isBlank()) {
            return milvusKnowledgeService.searchKnowledgeBM25(question);
        }

        return milvusKnowledgeService.searchKnowledgeBM25(
                knowledgeId, question);
    }

    @GetMapping("/hybrid-test")
    public List<Map<String, Object>> hybridTest(
            @RequestParam String question,
            @RequestParam(required = false) String knowledgeId) {

        if (knowledgeId == null || knowledgeId.isBlank()) {
            return milvusKnowledgeService.searchKnowledgeHybrid(question);
        }

        return milvusKnowledgeService.searchKnowledgeHybrid(
                knowledgeId, question);
    }
}
