package com.yx.paicli.config;

import com.openai.client.OpenAIClient;
import com.openai.client.OpenAIClientImpl;
import com.openai.core.ClientOptions;
import com.openai.core.http.HttpClient;
import com.yx.paicli.llm.model.LlmClient;
import com.yx.paicli.llm.springai.SpringAiLlmClient;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.ai.chat.client.ChatClient;
import org.springframework.ai.openai.OpenAiChatModel;
import org.springframework.ai.openai.OpenAiChatOptions;
import org.springframework.ai.openai.http.okhttp.SpringAiOpenAiHttpClient;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/**
 * LLM 客户端配置。
 * <p>
 * 根据 {@link PaiCliConfig} 动态创建 Spring AI 的 {@link OpenAiChatModel} 和 {@link ChatClient}，
 * 并包装为 {@link LlmClient} Bean。
 * </p>
 */
@Configuration
public class LlmClientConfig {

    private static final Logger log = LoggerFactory.getLogger(LlmClientConfig.class);

    @Bean
    public OpenAIClient openAiClient(PaiCliConfig config) {
        String baseUrl = config.getBaseUrl();
        String apiKey = config.getApiKey();
        log.info("配置 OpenAIClient: baseUrl={}", baseUrl);

        HttpClient httpClient = SpringAiOpenAiHttpClient.builder().build();

        ClientOptions clientOptions = ClientOptions.builder()
                .apiKey(apiKey)
                .baseUrl(baseUrl)
                .httpClient(httpClient)
                .build();
        return new OpenAIClientImpl(clientOptions);
    }

    @Bean
    public OpenAiChatModel openAiChatModel(OpenAIClient client, PaiCliConfig config) {
        OpenAiChatOptions options = OpenAiChatOptions.builder()
                .model(config.getModel())
                .temperature(config.getTemperature())
                .maxTokens(config.getMaxTokens())
                .apiKey(config.getApiKey())
                .baseUrl(config.getBaseUrl())
                .build();

        log.info("创建 OpenAiChatModel: model={}", config.getModel());
        return OpenAiChatModel.builder()
                .openAiClient(client)
                .options(options)
                .build();
    }

    @Bean
    public ChatClient chatClient(OpenAiChatModel chatModel) {
        return ChatClient.builder(chatModel).build();
    }

    @Bean
    public LlmClient llmClient(ChatClient chatClient) {
        log.info("创建 LlmClient (Spring AI 实现)");
        return new SpringAiLlmClient(chatClient);
    }
}
