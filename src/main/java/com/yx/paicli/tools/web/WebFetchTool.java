package com.yx.paicli.tools.web;

import com.yx.paicli.tools.Tool;
import com.yx.paicli.tools.ToolParameter;
import com.yx.paicli.tools.ToolResult;
import okhttp3.OkHttpClient;
import okhttp3.Request;
import okhttp3.Response;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;

import java.time.Duration;
import java.util.List;
import java.util.Map;

/**
 * Web 请求工具，通过 HTTP GET 获取网页或 API 内容。
 * <p>
 * 复用项目中已有的 OkHttp 依赖，支持超时设置和响应内容大小限制。
 * </p>
 */
@Component
public class WebFetchTool implements Tool {

    private static final Logger log = LoggerFactory.getLogger(WebFetchTool.class);
    private static final long DEFAULT_TIMEOUT_SECONDS = 30;
    private static final int MAX_CONTENT_LENGTH = 100_000; // 100 KB

    private final OkHttpClient defaultClient;

    public WebFetchTool() {
        this.defaultClient = new OkHttpClient.Builder()
                .connectTimeout(Duration.ofSeconds(DEFAULT_TIMEOUT_SECONDS))
                .readTimeout(Duration.ofSeconds(DEFAULT_TIMEOUT_SECONDS))
                .followRedirects(true)
                .build();
    }

    @Override
    public String getName() {
        return "web_fetch";
    }

    @Override
    public String getDescription() {
        return "通过 HTTP GET 请求获取指定 URL 的内容。支持自定义超时时间，响应内容大小受限制。";
    }

    @Override
    public List<ToolParameter> getParameters() {
        return List.of(
                ToolParameter.string("url", true, "要请求的 URL 地址"),
                ToolParameter.number("timeoutSeconds", false, "请求超时秒数，默认 " + DEFAULT_TIMEOUT_SECONDS + " 秒")
        );
    }

    @Override
    public ToolResult execute(Map<String, Object> args) {
        String url = (String) args.get("url");

        if (url == null || url.isBlank()) {
            return ToolResult.error("参数 url 不能为空");
        }

        // 确保 URL 有 scheme
        if (!url.startsWith("http://") && !url.startsWith("https://")) {
            url = "https://" + url;
        }

        long timeoutSeconds = DEFAULT_TIMEOUT_SECONDS;
        Object timeoutArg = args.get("timeoutSeconds");
        if (timeoutArg instanceof Number) {
            timeoutSeconds = ((Number) timeoutArg).intValue();
        }

        OkHttpClient client = defaultClient;
        if (timeoutSeconds != DEFAULT_TIMEOUT_SECONDS) {
            client = new OkHttpClient.Builder()
                    .connectTimeout(Duration.ofSeconds(timeoutSeconds))
                    .readTimeout(Duration.ofSeconds(timeoutSeconds))
                    .followRedirects(true)
                    .build();
        }

        Request request = new Request.Builder()
                .url(url)
                .header("User-Agent", "AgentCLI-WebFetch/1.0")
                .build();

        try (Response response = client.newCall(request).execute()) {
            int statusCode = response.code();
            String body = response.body() != null ? response.body().string() : "";

            StringBuilder result = new StringBuilder();
            result.append("状态码: ").append(statusCode).append("\n");

            if (!body.isEmpty()) {
                if (body.length() > MAX_CONTENT_LENGTH) {
                    body = body.substring(0, MAX_CONTENT_LENGTH);
                    result.append(body).append("\n\n... (响应内容已截断，原长度 ")
                            .append(body.length() + (body.length() >= MAX_CONTENT_LENGTH ? "超过" : ""))
                            .append(" 限制 ").append(MAX_CONTENT_LENGTH).append(" 字符)");
                } else {
                    result.append(body);
                }
            }

            log.debug("Web 请求完成: {} ({} {})", url, statusCode, body.length());
            return ToolResult.success(result.toString());
        } catch (Exception e) {
            log.error("Web 请求失败: {}", url, e);
            return ToolResult.error("Web 请求失败: " + e.getMessage());
        }
    }
}
