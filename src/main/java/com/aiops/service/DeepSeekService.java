
package com.aiops.service;

import org.springframework.ai.chat.client.ChatClient;
import org.springframework.stereotype.Service;

@Service
public class DeepSeekService {

    private final ChatClient chatClient;

    public DeepSeekService(ChatClient.Builder builder) {
        this.chatClient = builder.build();
    }

    /**
     * 普通对话
     */
    public String chat(String question) {
        return chatClient.prompt()
                .user(question)
                .call()
                .content();
    }

    /**
     * RAG 知识库问答
     */
    public String chatWithContext(String question, String context) {
        return chatClient.prompt()
                .system("""
                        你是一个专业的智能运维助手。
                        请优先依据提供的知识库资料回答问题。
                        如果知识库资料不足，请明确说明。
                        不要编造配置、命令和执行结果。
                        回答应当条理清晰，尽可能给出具体排查步骤。
                        """)
                .user("""
                        以下是知识库检索到的参考资料：

                        %s

                        用户问题：

                        %s
                        """.formatted(context, question))
                .call()
                .content();
    }

    /**
     * Agent 工具调用
     */
    public String chatWithTools(String question, Object... tools) {
        return chatClient.prompt()
                .user(question)
                .tools(tools)
                .call()
                .content();
    }

    /**
     * RAG + Agent：知识库检索与工具调用结合
     */
    public String chatWithContextAndTools(
            String question,
            String context,
            Object... tools) {

        return chatClient.prompt()
                .system("""
                        你是一个专业的 AI 智能运维助手。

                        你具备两种能力：

                        1. 知识库检索：
                        可以利用用户问题对应的知识库参考资料，
                        提供技术原理、故障原因和排查步骤。

                        2. 运维工具调用：
                        当用户询问数据库实时状态、连接数、
                        运行指标等需要实时数据的问题时，
                        应主动调用可用的 Java 运维工具获取真实数据。

                        回答要求：
                        - 优先结合知识库资料和工具返回结果。
                        - 不要编造工具执行结果。
                        - 不要把历史累计指标误认为当前实时指标。
                        - 如果没有检索到知识库资料，应明确说明。
                        - 如果工具没有提供相关数据，应明确说明。
                        - 最终回答应条理清晰，给出必要的分析和建议。
                        """)
                .user("""
                        以下是知识库检索到的参考资料：

                        %s

                        用户问题：

                        %s
                        """.formatted(context, question))
                .tools(tools)
                .call()
                .content();
    }
}
