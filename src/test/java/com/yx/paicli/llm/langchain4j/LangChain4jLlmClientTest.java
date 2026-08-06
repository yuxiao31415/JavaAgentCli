package com.yx.paicli.llm.langchain4j;

import com.yx.paicli.llm.model.ChatMessage;
import dev.langchain4j.data.message.AiMessage;
import dev.langchain4j.data.message.SystemMessage;
import dev.langchain4j.data.message.UserMessage;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

/**
 * LangChain4jLlmClient 单元测试。
 * <p>
 * 测试消息转换逻辑。API 调用部分由端到端集成测试覆盖（task 7.3）。
 */
class LangChain4jLlmClientTest {

    private LangChain4jLlmClient client;

    @BeforeEach
    void setUp() {
        // 传入 null 的 model，测试中仅使用 convertMessages（不涉及网络调用）
        client = new LangChain4jLlmClient(null, null);
    }

    @Test
    void testConvertMessages_system() {
        List<ChatMessage> messages = List.of(ChatMessage.system("你是AI助手"));
        List<dev.langchain4j.data.message.ChatMessage> result = client.convertMessages(messages);
        assertEquals(1, result.size());
        assertInstanceOf(SystemMessage.class, result.get(0));
        assertEquals("你是AI助手", ((SystemMessage) result.get(0)).text());
    }

    @Test
    void testConvertMessages_user() {
        List<ChatMessage> messages = List.of(ChatMessage.user("你好"));
        List<dev.langchain4j.data.message.ChatMessage> result = client.convertMessages(messages);
        assertEquals(1, result.size());
        assertInstanceOf(UserMessage.class, result.get(0));
        assertEquals("你好", ((UserMessage) result.get(0)).singleText());
    }

    @Test
    void testConvertMessages_assistant() {
        List<ChatMessage> messages = List.of(ChatMessage.assistant("你好，有什么可以帮你？"));
        List<dev.langchain4j.data.message.ChatMessage> result = client.convertMessages(messages);
        assertEquals(1, result.size());
        assertInstanceOf(AiMessage.class, result.get(0));
        assertEquals("你好，有什么可以帮你？", ((AiMessage) result.get(0)).text());
    }

    @Test
    void testConvertMessages_mixed() {
        List<ChatMessage> messages = List.of(
                ChatMessage.system("你是AI助手"),
                ChatMessage.user("你好"),
                ChatMessage.assistant("你好！")
        );
        List<dev.langchain4j.data.message.ChatMessage> result = client.convertMessages(messages);
        assertEquals(3, result.size());
        assertInstanceOf(SystemMessage.class, result.get(0));
        assertInstanceOf(UserMessage.class, result.get(1));
        assertInstanceOf(AiMessage.class, result.get(2));
    }
}
