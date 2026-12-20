
package com.aiops.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.time.LocalDateTime;

@Data
@TableName("knowledge_document")
public class KnowledgeDocument {

    @TableId(type = IdType.AUTO)
    private Long id;

    private String documentId;

    private String knowledgeId;

    private String originalFilename;

    private String storedFilename;

    private String filePath;

    private Long fileSize;

    private Integer chunkCount;

    private Integer status;

    private String fileHash;

    private String errorMessage;

    private LocalDateTime createTime;

    private LocalDateTime updateTime;
}
