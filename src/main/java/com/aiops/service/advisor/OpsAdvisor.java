package com.aiops.service.advisor;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.ai.chat.client.ChatClientRequest;
import org.springframework.ai.chat.client.ChatClientResponse;

import org.springframework.ai.chat.client.advisor.api.AdvisorChain;
import org.springframework.ai.chat.client.advisor.api.BaseAdvisor;
import org.springframework.core.Ordered;

public class OpsAdvisor implements BaseAdvisor {

    private static final Logger log =
            LoggerFactory.getLogger(OpsAdvisor.class);

    private static final String START_TIME =
            OpsAdvisor.class.getName() + ".startTime";

    private static final String SECURITY_RULES = """

            【运维安全规则】
            1. 所有数据库诊断操作必须优先使用只读工具。
            2. 未经用户明确授权，不得执行数据修改、DDL、删除或会话终止操作。
            3. 涉及参数调整时，必须提示变更审批和回滚方案。
            4. 不得编造工具没有返回的诊断数据。
            5. 必须区分实时数据、历史数据和累计统计数据。
            """;

    @Override
    public ChatClientRequest before(
            ChatClientRequest request,
            AdvisorChain chain) {

        // 记录请求开始时间
        long startTime = System.nanoTime();

        // 将开始时间放入本次请求的上下文
        return request.mutate()
                .prompt(request.prompt().augmentSystemMessage(SECURITY_RULES))
                .context(START_TIME, startTime)
                .build();
    }

    @Override
    public ChatClientResponse after(
            ChatClientResponse response,
            AdvisorChain chain) {

        // 从响应上下文中取出开始时间
        Object start = response.context().get(START_TIME);

        if (start instanceof Long startTime) {
            long durationMs =
                    (System.nanoTime() - startTime) / 1_000_000;

            log.info("OpsAdvisor 执行完成，耗时：{} ms", durationMs);
        }

        return response;
    }

    @Override
    public int getOrder() {
        // 在 Tool Calling 循环之前执行
        return Ordered.HIGHEST_PRECEDENCE + 100;
    }
}