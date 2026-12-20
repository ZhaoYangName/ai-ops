
package com.aiops.service;

import com.aiops.entity.KnowledgeBase;
import com.aiops.mapper.KnowledgeBaseMapper;
import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

import java.util.List;

@Service
@RequiredArgsConstructor
public class KnowledgeBaseService {

    private final KnowledgeBaseMapper knowledgeBaseMapper;

    /**
     * 查询所有知识库
     */
    public List<KnowledgeBase> list() {
        return knowledgeBaseMapper.selectList(
                new LambdaQueryWrapper<KnowledgeBase>()
                        .orderByDesc(KnowledgeBase::getCreateTime)
        );
    }

    /**
     * 根据 knowledgeId 查询知识库
     */
    public KnowledgeBase getByKnowledgeId(String knowledgeId) {
        return knowledgeBaseMapper.selectOne(
                new LambdaQueryWrapper<KnowledgeBase>()
                        .eq(KnowledgeBase::getKnowledgeId, knowledgeId)
        );
    }
}
