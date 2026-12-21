
package com.aiops.config;

import com.aiops.service.tool.AiToolRegistry;
import org.springframework.ai.tool.ToolCallbackProvider;
import org.springframework.ai.tool.method.MethodToolCallbackProvider;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration
public class McpServerConfig {

    /**
     * 将 AI-OPS 现有工具注册为 MCP Server 对外提供的工具
     */
    @Bean
    public ToolCallbackProvider aiOpsMcpTools(
            AiToolRegistry aiToolRegistry) {

        return MethodToolCallbackProvider.builder()
                .toolObjects(aiToolRegistry.getTools())
                .build();
    }
}
