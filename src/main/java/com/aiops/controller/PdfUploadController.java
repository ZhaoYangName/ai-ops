
package com.aiops.controller;

import com.aiops.service.KnowledgeImportService;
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

    @Value("${aiops.file.upload-dir}")
    private String uploadDir;

    public PdfUploadController(
            PdfParserService pdfParserService,
            TextChunkService textChunkService,
            KnowledgeImportService knowledgeImportService) {
        this.pdfParserService = pdfParserService;
        this.textChunkService = textChunkService;
        this.knowledgeImportService = knowledgeImportService;
    }

    /**
     * 上传 PDF 并提取文本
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

        // 2. 生成新的文件名，避免重名覆盖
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

    @GetMapping("/chunk-test")
    public Map<String, Object> chunkTest(
            @RequestParam("filePath") String filePath) throws IOException {

        String content = pdfParserService.parse(
                Paths.get(filePath).toFile());

        List<String> chunks = textChunkService.split(content);

        return Map.of(
                "totalChunks", chunks.size(),
                "chunks", chunks
        );
    }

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

        String storedFilename = UUID.randomUUID() + ".pdf";

        Path uploadPath = Paths.get(uploadDir);
        Files.createDirectories(uploadPath);

        Path targetPath = uploadPath.resolve(storedFilename);

        file.transferTo(targetPath.toFile());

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
            try {
                Files.deleteIfExists(targetPath);
            } catch (IOException deleteException) {
                e.addSuppressed(deleteException);
            }

            throw e;
        }
    }


}
