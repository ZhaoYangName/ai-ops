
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
     * 获取所有注册的 AI 工具
     */
    public Object[] getTools() {
        return tools.toArray();
    }

    /**
     * 获取当前注册的工具数量
     */
    public int getToolCount() {
        return tools.size();
    }
}
