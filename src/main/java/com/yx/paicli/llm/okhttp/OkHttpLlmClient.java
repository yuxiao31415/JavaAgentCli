package com.yx.paicli.llm.okhttp;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.yx.paicli.config.PaiCliConfig;
import com.yx.paicli.llm.model.ChatMessage;
import com.yx.paicli.llm.model.ChatOptions;
import com.yx.paicli.llm.model.LlmClient;
import com.yx.paicli.llm.performance.PerformanceLogger;
import okhttp3.MediaType;
import okhttp3.OkHttpClient;
import okhttp3.Request;
import okhttp3.RequestBody;
import okhttp3.Response;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Consumer;

/**
 * 基于 OkHttp 原生 HTTP 客户端的 {@link LlmClient} 实现。
 * <p>
 * 直接通过 HTTP POST 请求调用 OpenAI 兼容 API，使用 Jackson 进行 JSON 序列化/反序列化，
 * 不依赖任何 AI 框架，提供最轻量级的 LLM 调用方式。
 * </p>
 */
public class OkHttpLlmClient implements LlmClient {

    private static final Logger log = LoggerFactory.getLogger(OkHttpLlmClient.class);
    private static final MediaType JSON = MediaType.parse("application/json; charset=utf-8");

    private final OkHttpClient httpClient;
    private final PaiCliConfig config;
    private final ObjectMapper objectMapper;

    public OkHttpLlmClient(OkHttpClient httpClient, PaiCliConfig config, ObjectMapper objectMapper) {
        this.httpClient = httpClient;
        this.config = config;
        this.objectMapper = objectMapper;
    }

    @Override
    public String chat(List<ChatMessage> messages, ChatOptions options) {
        long startTime = System.currentTimeMillis();
        String model = resolveModel(options);
        String baseUrl = config.getBaseUrl();

        try {
            String jsonBody = buildRequestBody(messages, options, false);
            log.debug("同步调用 LLM (OkHttp): model={}, 消息数={}", model, messages.size());
            log.info("LLM 请求: client=okhttp, model={}, 消息数={}, temperature={}, maxTokens={}",
                    model, messages.size(),
                    getEffectiveTemperature(options),
                    getEffectiveMaxTokens(options));

            Request request = new Request.Builder()
                    .url(baseUrl + "/v1/chat/completions")
                    .header("Authorization", "Bearer " + config.getApiKey())
                    .header("Content-Type", "application/json")
                    .post(RequestBody.create(jsonBody, JSON))
                    .build();

            try (Response response = httpClient.newCall(request).execute()) {
                long elapsed = System.currentTimeMillis() - startTime;

                if (!response.isSuccessful()) {
                    String errorBody = response.body() != null ? response.body().string() : "(无响应体)";
                    log.error("LLM API 错误: status={}, body={}", response.code(), errorBody);
                    throw new RuntimeException(String.format(
                            "LLM API 返回错误 (HTTP %d): %s", response.code(), errorBody));
                }

                String responseBody = response.body() != null ? response.body().string() : "";
                String content = extractContent(responseBody);
                log.info("LLM 响应: client=okhttp, model={}, 耗时={}ms", model, elapsed);
                PerformanceLogger.logSyncCall("okhttp", model, elapsed);
                return content;
            }
        } catch (IOException e) {
            log.error("LLM API 网络请求失败: {}", e.getMessage(), e);
            throw new RuntimeException("LLM API 网络请求失败: " + e.getMessage(), e);
        }
    }

    @Override
    public void chatStream(List<ChatMessage> messages, Consumer<String> onToken, ChatOptions options) {
        long startTime = System.currentTimeMillis();
        String model = resolveModel(options);
        String baseUrl = config.getBaseUrl();
        long firstTokenTime = -1;

        try {
            String jsonBody = buildRequestBody(messages, options, true);
            log.debug("流式调用 LLM (OkHttp): model={}, 消息数={}", model, messages.size());
            log.info("LLM 流式请求: client=okhttp, model={}, 消息数={}, temperature={}, maxTokens={}",
                    model, messages.size(),
                    getEffectiveTemperature(options),
                    getEffectiveMaxTokens(options));

            Request request = new Request.Builder()
                    .url(baseUrl + "/v1/chat/completions")
                    .header("Authorization", "Bearer " + config.getApiKey())
                    .header("Content-Type", "application/json")
                    .post(RequestBody.create(jsonBody, JSON))
                    .build();

            try (Response response = httpClient.newCall(request).execute()) {
                if (!response.isSuccessful()) {
                    String errorBody = response.body() != null ? response.body().string() : "(无响应体)";
                    log.error("LLM 流式 API 错误: status={}, body={}", response.code(), errorBody);
                    throw new RuntimeException(String.format(
                            "LLM 流式 API 返回错误 (HTTP %d): %s", response.code(), errorBody));
                }

                if (response.body() == null) {
                    return;
                }

                try (BufferedReader reader = new BufferedReader(
                        new InputStreamReader(response.body().byteStream(), StandardCharsets.UTF_8))) {
                    String line;
                    while ((line = reader.readLine()) != null) {
                        String token = parseSseLine(line);
                        if (token != null) {
                            if (firstTokenTime < 0) {
                                firstTokenTime = System.currentTimeMillis();
                            }
                            onToken.accept(token);
                        }
                    }
                }

                long elapsed = System.currentTimeMillis() - startTime;
                long ttft = firstTokenTime > 0 ? firstTokenTime - startTime : -1;
                log.info("LLM 流式响应: client=okhttp, model={}, TTFT={}ms, 总耗时={}ms", model, ttft, elapsed);
                PerformanceLogger.logStreamCall("okhttp", model, ttft, elapsed);
            }
        } catch (IOException e) {
            log.error("LLM 流式 API 网络请求失败: {}", e.getMessage(), e);
            throw new RuntimeException("LLM 流式 API 网络请求失败: " + e.getMessage(), e);
        }
    }

    /**
     * 构建 OpenAI 兼容的 Chat Completions JSON 请求体。
     */
    private String buildRequestBody(List<ChatMessage> messages, ChatOptions options, boolean stream)
            throws JsonProcessingException {
        Map<String, Object> body = new HashMap<>();
        body.put("model", resolveModel(options));
        body.put("messages", convertMessages(messages));
        body.put("temperature", getEffectiveTemperature(options));
        body.put("max_tokens", getEffectiveMaxTokens(options));
        body.put("stream", stream);
        return objectMapper.writeValueAsString(body);
    }

    /**
     * 将内部 ChatMessage 列表转换为 OpenAI 兼容的 messages JSON 数组。
     */
    List<Map<String, String>> convertMessages(List<ChatMessage> messages) {
        List<Map<String, String>> result = new ArrayList<>(messages.size());
        for (ChatMessage msg : messages) {
            Map<String, String> m = new HashMap<>();
            m.put("role", msg.role());
            m.put("content", msg.content());
            result.add(m);
        }
        return result;
    }

    /**
     * 解析 SSE 数据行，提取 delta.content。
     *
     * @param line SSE 原始行
     * @return token 内容，若行为空、注释或 [DONE] 则返回 null
     */
    String parseSseLine(String line) {
        if (line == null || line.isBlank()) {
            return null;
        }
        if (line.startsWith(":")) {
            return null;
        }
        if (!line.startsWith("data:")) {
            return null;
        }

        String data = line.substring(5).trim();
        if (data.isEmpty()) {
            return null;
        }
        if ("[DONE]".equals(data)) {
            return null;
        }

        try {
            Map<String, Object> root = objectMapper.readValue(data, Map.class);
            @SuppressWarnings("unchecked")
            List<Map<String, Object>> choices = (List<Map<String, Object>>) root.get("choices");
            if (choices == null || choices.isEmpty()) {
                return null;
            }
            @SuppressWarnings("unchecked")
            Map<String, Object> delta = (Map<String, Object>) choices.get(0).get("delta");
            if (delta == null) {
                return null;
            }
            Object content = delta.get("content");
            return content != null ? content.toString() : null;
        } catch (Exception e) {
            log.debug("解析 SSE 行失败，跳过: {}", line, e);
            return null;
        }
    }

    /**
     * 从 JSON 响应体中提取 choices[0].message.content。
     */
    private String extractContent(String responseBody) {
        try {
            Map<String, Object> root = objectMapper.readValue(responseBody, Map.class);
            @SuppressWarnings("unchecked")
            List<Map<String, Object>> choices = (List<Map<String, Object>>) root.get("choices");
            if (choices == null || choices.isEmpty()) {
                throw new RuntimeException("LLM 响应中没有 choices 字段");
            }
            @SuppressWarnings("unchecked")
            Map<String, Object> message = (Map<String, Object>) choices.get(0).get("message");
            if (message == null) {
                throw new RuntimeException("LLM 响应中没有 message 字段");
            }
            Object content = message.get("content");
            return content != null ? content.toString() : "";
        } catch (JsonProcessingException e) {
            throw new RuntimeException("解析 LLM 响应 JSON 失败", e);
        }
    }

    /**
     * 解析模型名称：优先使用 ChatOptions 中的 model，其次使用 PaiCliConfig 中的默认值。
     */
    private String resolveModel(ChatOptions options) {
        if (options != null && options.getModel() != null && !options.getModel().isBlank()) {
            return options.getModel();
        }
        return config.getModel();
    }

    private double getEffectiveTemperature(ChatOptions options) {
        return (options != null) ? options.getTemperature() : config.getTemperature();
    }

    private int getEffectiveMaxTokens(ChatOptions options) {
        return (options != null) ? options.getMaxTokens() : config.getMaxTokens();
    }
}
