package com.yx.paicli.config;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.openai.client.OpenAIClient;
import com.openai.client.OpenAIClientImpl;
import com.openai.core.ClientOptions;
import com.openai.core.http.HttpClient;
import com.yx.paicli.llm.langchain4j.LangChain4jLlmClient;
import com.yx.paicli.llm.model.LlmClient;
import com.yx.paicli.llm.okhttp.OkHttpLlmClient;
import com.yx.paicli.llm.springai.SpringAiLlmClient;
import dev.langchain4j.model.openai.OpenAiChatModel;
import dev.langchain4j.model.openai.OpenAiStreamingChatModel;
import okhttp3.OkHttpClient;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.ai.chat.client.ChatClient;
import org.springframework.ai.openai.OpenAiChatOptions;
import org.springframework.ai.openai.http.okhttp.SpringAiOpenAiHttpClient;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import java.time.Duration;

/**
 * LLM 客户端配置。
 * <p>
 * 根据 {@link PaiCliConfig#getLlmClientType()} 动态创建对应的 {@link LlmClient} Bean。
 * 支持三种实现：
 * <ul>
 *   <li>{@code springai} — Spring AI（默认）</li>
 *   <li>{@code okhttp} — OkHttp 原生 HTTP 客户端</li>
 *   <li>{@code langchain4j} — LangChain4j 框架</li>
 * </ul>
 * </p>
 */
@Configuration
public class LlmClientConfig {

    private static final Logger log = LoggerFactory.getLogger(LlmClientConfig.class);

    // ===================== Spring AI Beans（始终创建，兼容现有逻辑） =====================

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
    public org.springframework.ai.openai.OpenAiChatModel openAiChatModel(OpenAIClient client, PaiCliConfig config) {
        OpenAiChatOptions options = OpenAiChatOptions.builder()
                .model(config.getModel())
                .temperature(config.getTemperature())
                .maxTokens(config.getMaxTokens())
                .apiKey(config.getApiKey())
                .baseUrl(config.getBaseUrl())
                .build();

        log.info("创建 OpenAiChatModel: model={}", config.getModel());
        return org.springframework.ai.openai.OpenAiChatModel.builder()
                .openAiClient(client)
                .options(options)
                .build();
    }

    @Bean
    public ChatClient chatClient(org.springframework.ai.openai.OpenAiChatModel chatModel) {
        return ChatClient.builder(chatModel).build();
    }

    // ===================== OkHttp 客户端 Bean =====================

    /**
     * 共享的 OkHttpClient 单例，配置超时和连接池。
     */
    @Bean
    public OkHttpClient okHttpClient() {
        log.info("创建 OkHttpClient 实例（超时: 连接30s, 读写120s）");
        return new OkHttpClient.Builder()
                .connectTimeout(Duration.ofSeconds(30))
                .readTimeout(Duration.ofSeconds(120))
                .writeTimeout(Duration.ofSeconds(30))
                .build();
    }

    // ===================== LangChain4j Beans（仅 langchain4j 模式使用） =====================

    @Bean
    public OpenAiChatModel langChain4jChatModel(PaiCliConfig config) {
        String baseUrl = config.getBaseUrl();
        String apiKey = config.getApiKey();
        String model = config.getModel();
        Double temperature = config.getTemperature();
        Integer maxTokens = config.getMaxTokens();

        log.info("创建 LangChain4j OpenAiChatModel: baseUrl={}, model={}", baseUrl, model);
        return OpenAiChatModel.builder()
                .apiKey(apiKey)
                .baseUrl(baseUrl)
                .modelName(model)
                .temperature(temperature)
                .maxTokens(maxTokens)
                .build();
    }

    @Bean
    public OpenAiStreamingChatModel langChain4jStreamingChatModel(PaiCliConfig config) {
        String baseUrl = config.getBaseUrl();
        String apiKey = config.getApiKey();
        String model = config.getModel();
        Double temperature = config.getTemperature();
        Integer maxTokens = config.getMaxTokens();

        log.info("创建 LangChain4j OpenAiStreamingChatModel: baseUrl={}, model={}", baseUrl, model);
        return OpenAiStreamingChatModel.builder()
                .apiKey(apiKey)
                .baseUrl(baseUrl)
                .modelName(model)
                .temperature(temperature)
                .maxTokens(maxTokens)
                .build();
    }

    // ===================== LlmClient 主 Bean（根据配置切换实现） =====================

    @Bean
    public LlmClient llmClient(PaiCliConfig config,
                                ChatClient chatClient,
                                OkHttpClient okHttpClient,
                                ObjectMapper objectMapper,
                                OpenAiChatModel langChain4jChatModel,
                                OpenAiStreamingChatModel langChain4jStreamingChatModel) {
        PaiCliConfig.LlmClientType clientType = config.getLlmClientType();
        log.info("LLM 客户端类型: {}", clientType.getValue());

        return switch (clientType) {
            case SPRING_AI -> {
                log.info("创建 LlmClient (Spring AI 实现)");
                yield new SpringAiLlmClient(chatClient);
            }
            case OK_HTTP -> {
                log.info("创建 LlmClient (OkHttp 实现)");
                yield new OkHttpLlmClient(okHttpClient, config, objectMapper);
            }
            case LANGCHAIN4J -> {
                log.info("创建 LlmClient (LangChain4j 实现)");
                yield new LangChain4jLlmClient(langChain4jChatModel, langChain4jStreamingChatModel);
            }
        };
    }
}
