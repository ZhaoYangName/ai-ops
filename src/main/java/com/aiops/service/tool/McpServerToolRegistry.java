package com.aiops.service.tool;

import org.springframework.stereotype.Component;

import java.util.List;

@Component
public class McpServerToolRegistry {

    private final List<McpServerTool> tools;

    public McpServerToolRegistry(List<McpServerTool> tools) {
        this.tools = tools;
    }

    /**
     * 获取所有需要通过 MCP Server 暴露的工具
     */
    public Object[] getTools() {
        System.out.println("[McpServerTools] MCP工具数量：" + tools.size());
        return tools.toArray();
    }

    public int getToolCount() {
        return tools.size();
    }
}