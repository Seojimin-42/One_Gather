package com.capstone.backend.config;

import org.springframework.ai.tool.ToolCallback;
import org.springframework.ai.tool.ToolCallbackProvider;
import org.springframework.boot.ApplicationRunner;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration
public class McpTestConfig {

    @Bean
    public ApplicationRunner mcpToolTest(ToolCallbackProvider toolCallbackProvider) {

        return args -> {
            ToolCallback[] toolCallbacks = toolCallbackProvider.getToolCallbacks();

            System.out.println("==========================");
            System.out.println("[MCP] 연결된 도구 목록");

            for (ToolCallback toolCallback : toolCallbacks) {

                System.out.println(
                        "[MCP] 도구 이름 : "
                                + toolCallback.getToolDefinition().name()
                );

                System.out.println(
                        "[MCP] 도구 설명 : "
                                + toolCallback.getToolDefinition().description()
                );
            }

            System.out.println(
                    "[MCP] 전체 도구 개수 : " + toolCallbacks.length
            );

            System.out.println("==========================");
        };
    }
}
