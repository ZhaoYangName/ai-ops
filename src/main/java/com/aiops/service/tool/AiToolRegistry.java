package com.aiops.service.tool;

import org.springframework.stereotype.Component;

import java.util.List;

@Component
public class AiToolRegistry {

    private final List<AiTool> tools;

    public AiToolRegistry(List<AiTool> tools) {
        this.tools = tools;
    }

    /**
     * 获取全部工具，供 MCP Server 暴露
     */
    public Object[] getTools() {
        System.out.println("[LocalTools] 本地工具数量：" + tools.size());
        return tools.toArray();
    }

    public int getToolCount() {
        return tools.size();
    }
}