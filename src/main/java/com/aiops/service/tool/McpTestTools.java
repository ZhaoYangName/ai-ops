package com.aiops.service.tool;

import org.springframework.ai.tool.annotation.Tool;
import org.springframework.stereotype.Component;

@Component
public class McpTestTools implements McpServerTool {

    @Tool(description = "MCP 专属测试工具，用于验证 MCP Server 远程调用")
    public String getMcpServerInfo() {
        return "MCP_REMOTE_CALL_SUCCESS：该结果来自 MCP Server 远程调用";
    }
}