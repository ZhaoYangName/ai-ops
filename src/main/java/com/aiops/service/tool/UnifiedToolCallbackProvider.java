
package com.aiops.service.tool;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.ai.mcp.SyncMcpToolCallbackProvider;
import org.springframework.ai.tool.ToolCallback;
import org.springframework.ai.tool.ToolCallbackProvider;
import org.springframework.ai.tool.method.MethodToolCallbackProvider;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.stereotype.Component;

import java.util.LinkedHashMap;
import java.util.Map;

@Component
public class UnifiedToolCallbackProvider implements ToolCallbackProvider {

    private static final Logger log =
            LoggerFactory.getLogger(UnifiedToolCallbackProvider.class);

    private final ToolCallback[] localToolCallbacks;

    private final ObjectProvider<SyncMcpToolCallbackProvider> mcpProvider;

    public UnifiedToolCallbackProvider(
            AiToolRegistry aiToolRegistry,
            ObjectProvider<SyncMcpToolCallbackProvider> mcpProvider) {

        this.mcpProvider = mcpProvider;

        // 将本地 @Tool 方法转换成 ToolCallback
        this.localToolCallbacks = MethodToolCallbackProvider.builder()
                .toolObjects(aiToolRegistry.getTools())
                .build()
                .getToolCallbacks();

        log.info("[UnifiedTools] 本地工具加载完成，数量：{}",
                localToolCallbacks.length);
    }

    @Override
    public ToolCallback[] getToolCallbacks() {

        // LinkedHashMap 保持顺序，同时按工具名称去重
        Map<String, ToolCallback> merged = new LinkedHashMap<>();

        // 1. 先注册本地工具，本地工具优先
        for (ToolCallback callback : localToolCallbacks) {
            String toolName = callback.getToolDefinition().name();
            merged.put(toolName, callback);
        }

        // 2. 尝试获取 MCP 远程工具
        SyncMcpToolCallbackProvider provider = mcpProvider.getIfAvailable();

        if (provider != null) {
            try {
                ToolCallback[] remoteCallbacks = provider.getToolCallbacks();

                for (ToolCallback callback : remoteCallbacks) {
                    String toolName = callback.getToolDefinition().name();

                    if (merged.containsKey(toolName)) {
                        log.debug(
                                "[UnifiedTools] 工具名称重复，保留本地工具：{}",
                                toolName
                        );
                    } else {
                        merged.put(toolName, callback);
                        log.info(
                                "[UnifiedTools] 注册 MCP 远程工具：{}",
                                toolName
                        );
                    }
                }

            } catch (Exception e) {
                log.warn(
                        "[UnifiedTools] MCP 工具发现失败，本次仅使用本地工具：{}",
                        e.getMessage()
                );

                // 让后续请求重新尝试发现工具
                try {
                    provider.invalidateCache();
                } catch (Exception cacheException) {
                    log.debug(
                            "[UnifiedTools] MCP 工具缓存清理失败：{}",
                            cacheException.getMessage()
                    );
                }
            }
        }

        log.info(
                "[UnifiedTools] 本次可用工具总数：{}",
                merged.size()
        );

        return merged.values().toArray(new ToolCallback[0]);
    }
}
