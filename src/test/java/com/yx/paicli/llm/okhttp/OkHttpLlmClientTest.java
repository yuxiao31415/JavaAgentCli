package com.yx.paicli.llm.okhttp;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.yx.paicli.llm.model.ChatMessage;
import okhttp3.OkHttpClient;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;

/**
 * OkHttpLlmClient 单元测试。
 * <p>
 * 测试 SSE 解析、消息转换等纯逻辑方法。HTTP 调用部分由 MockWebServer 集成测试覆盖（task 7.3）。
 */
class OkHttpLlmClientTest {

    private OkHttpLlmClient client;

    @BeforeEach
    void setUp() {
        client = new OkHttpLlmClient(
                new OkHttpClient.Builder().build(),
                new com.yx.paicli.config.PaiCliConfig(),
                new ObjectMapper()
        );
    }

    @Test
    void testParseSseLine_content() {
        String line = "data: {\"choices\":[{\"delta\":{\"content\":\"你好\"}}]}";
        String token = client.parseSseLine(line);
        assertEquals("你好", token);
    }

    @Test
    void testParseSseLine_done() {
        assertNull(client.parseSseLine("data: [DONE]"));
    }

    @Test
    void testParseSseLine_empty() {
        assertNull(client.parseSseLine(""));
        assertNull(client.parseSseLine(null));
    }

    @Test
    void testParseSseLine_comment() {
        assertNull(client.parseSseLine(": ping"));
    }

    @Test
    void testParseSseLine_malformedJson() {
        String line = "data: {invalid json}";
        String token = client.parseSseLine(line);
        assertNull(token);
    }

    @Test
    void testParseSseLine_noContent() {
        String line = "data: {\"choices\":[{\"delta\":{\"role\":\"assistant\"}}]}";
        String token = client.parseSseLine(line);
        assertNull(token);
    }

    @Test
    void testConvertMessages() {
        List<ChatMessage> messages = List.of(
                ChatMessage.system("你是一个助手"),
                ChatMessage.user("你好"),
                ChatMessage.assistant("你好，有什么可以帮你？")
        );

        List<Map<String, String>> result = client.convertMessages(messages);
        assertEquals(3, result.size());
        assertEquals("system", result.get(0).get("role"));
        assertEquals("你是一个助手", result.get(0).get("content"));
        assertEquals("user", result.get(1).get("role"));
        assertEquals("你好", result.get(1).get("content"));
        assertEquals("assistant", result.get(2).get("role"));
        assertEquals("你好，有什么可以帮你？", result.get(2).get("content"));
    }
}
