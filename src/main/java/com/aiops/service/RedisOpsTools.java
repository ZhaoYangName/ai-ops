package com.aiops.service;

import org.springframework.ai.tool.annotation.Tool;
import org.springframework.stereotype.Component;

import java.util.HashMap;
import java.util.Map;

@Component
public class RedisOpsTools {

    @Tool(description = "查询Redis服务运行状态，包括连接状态、版本和运行时长")
    public Map<String, Object> getRedisStatus() {

        Map<String, Object> result = new HashMap<>();

        result.put("status", "正常");
        result.put("version", "7.2.4");
        result.put("connectedClients", 128);
        result.put("uptime", "15天");

        return result;
    }
}