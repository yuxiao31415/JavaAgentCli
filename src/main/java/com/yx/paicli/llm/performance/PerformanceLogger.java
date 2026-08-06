package com.yx.paicli.llm.performance;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * 性能指标日志工具类，负责记录 LLM 调用的性能数据。
 * <p>
 * 所有日志通过专用的 "com.yx.paicli.llm.performance" logger 输出，
 * 在 logback 配置中路由到独立的 performance.log 文件。
 * </p>
 */
public final class PerformanceLogger {

    private static final Logger log = LoggerFactory.getLogger(PerformanceLogger.class);

    private PerformanceLogger() {
        // 工具类，禁止实例化
    }

    /**
     * 记录同步调用的性能指标。
     *
     * @param clientType 客户端类型（springai / okhttp / langchain4j）
     * @param model      模型名称
     * @param elapsedMs  总耗时（毫秒）
     */
    public static void logSyncCall(String clientType, String model, long elapsedMs) {
        log.info("type=sync client={} model={} elapsedMs={}", clientType, model, elapsedMs);
    }

    /**
     * 记录流式调用的性能指标。
     *
     * @param clientType 客户端类型（springai / okhttp / langchain4j）
     * @param model      模型名称
     * @param ttftMs     首 token 延迟（毫秒），-1 表示无 token 到达
     * @param elapsedMs  总耗时（毫秒）
     */
    public static void logStreamCall(String clientType, String model, long ttftMs, long elapsedMs) {
        log.info("type=stream client={} model={} ttftMs={} elapsedMs={}", clientType, model, ttftMs, elapsedMs);
    }
}
