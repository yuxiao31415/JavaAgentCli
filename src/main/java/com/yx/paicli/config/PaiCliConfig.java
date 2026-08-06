package com.yx.paicli.config;

import com.fasterxml.jackson.annotation.JsonIgnore;
import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.SerializationFeature;
import lombok.Data;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.io.BufferedReader;
import java.io.File;
import java.io.FileReader;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Arrays;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Set;
import java.util.function.Function;

@Data
@JsonIgnoreProperties(ignoreUnknown = true)
public class PaiCliConfig {

    private static final String DEFAULT_PROVIDER_PROPERTY = "paicli.defaultProvider";
    private static final String DEFAULT_PROVIDER_ENV = "PAICLI_DEFAULT_PROVIDER";
    private static final String BUILTIN_DEFAULT_PROVIDER = "glm";

    private static final Path CONFIG_DIR = Path.of(System.getProperty("user.home"), ".paicli");
    private static final Path CONFIG_FILE = CONFIG_DIR.resolve("config.json");
    private static final ObjectMapper MAPPER = new ObjectMapper().enable(SerializationFeature.INDENT_OUTPUT);

    private static final Logger LOG = LoggerFactory.getLogger(PaiCliConfig.class);

    private static final String LLM_CLIENT_TYPE_PROPERTY = "paicli.llmClientType";
    private static final String LLM_CLIENT_TYPE_ENV = "PAICLI_LLM_CLIENT_TYPE";
    private static final String LOG_LEVEL_PROPERTY = "paicli.logLevel";
    private static final String LOG_LEVEL_ENV = "PAICLI_LOG_LEVEL";

    /**
     * LLM 客户端类型可选值。
     */
    public enum LlmClientType {
        SPRING_AI("springai"),
        OK_HTTP("okhttp"),
        LANGCHAIN4J("langchain4j");

        private final String value;

        LlmClientType(String value) {
            this.value = value;
        }

        public String getValue() {
            return value;
        }

        public static LlmClientType fromString(String str) {
            if (str == null || str.isBlank()) {
                return null;
            }
            String normalized = str.trim().toLowerCase();
            return Arrays.stream(values())
                    .filter(t -> t.value.equals(normalized))
                    .findFirst()
                    .orElse(null);
        }
    }

    private String defaultProvider = BUILTIN_DEFAULT_PROVIDER;
    private Map<String, ProviderConfig> providers = new LinkedHashMap<>();

    @JsonIgnore
    private boolean defaultProviderConfigured;

    /** LLM 客户端类型: "springai"、"okhttp"、"langchain4j"，默认 "springai" */
    private String llmClientType = LlmClientType.SPRING_AI.getValue();

    /** 日志级别覆盖: "TRACE"、"DEBUG"、"INFO"、"WARN"、"ERROR"，null 表示不覆盖 */
    private String logLevel;

    /**
     * Effective default provider.
     * Priority: -D paicli.defaultProvider > config.json > PAICLI_DEFAULT_PROVIDER env > .env > "glm".
     */
    public String getActiveProvider() {
        String value = System.getProperty(DEFAULT_PROVIDER_PROPERTY);
        if (hasText(value)) {
            return value.trim();
        }

        if (defaultProviderConfigured && hasText(defaultProvider)) {
            return defaultProvider;
        }

        value = System.getenv(DEFAULT_PROVIDER_ENV);
        if (hasText(value)) {
            return value.trim();
        }

        value = readFromDotEnv(DEFAULT_PROVIDER_ENV);
        if (hasText(value)) {
            return value.trim();
        }

        return defaultProvider;
    }

    public String getApiKey() {
        return getApiKey(getActiveProvider());
    }

    public String getApiKey(String provider) {
        return resolveString(provider, "API_KEY", ProviderConfig::getApiKey);
    }

    public String getModel() {
        return getModel(getActiveProvider());
    }

    public String getModel(String provider) {
        return resolveString(provider, "MODEL", ProviderConfig::getModel);
    }

    public String getBaseUrl() {
        return getBaseUrl(getActiveProvider());
    }

    public String getBaseUrl(String provider) {
        return resolveString(provider, "BASE_URL", ProviderConfig::getBaseUrl);
    }

    public double getTemperature() {
        return getTemperature(getActiveProvider());
    }

    public double getTemperature(String provider) {
        ProviderConfig pc = providers.get(provider);
        return pc != null ? pc.getTemperature() : 0.7;
    }

    public int getMaxTokens() {
        return getMaxTokens(getActiveProvider());
    }

    public int getMaxTokens(String provider) {
        ProviderConfig pc = providers.get(provider);
        return pc != null ? pc.getMaxTokens() : 8192;
    }

    public Set<String> getProviderNames() {
        return providers.keySet();
    }

    /**
     * Effective LLM client type.
     * Priority: -D paicli.llmClientType > config.json > PAICLI_LLM_CLIENT_TYPE env > .env > default "springai".
     */
    public LlmClientType getLlmClientType() {
        String value = System.getProperty(LLM_CLIENT_TYPE_PROPERTY);
        if (hasText(value)) {
            return resolveClientType(value.trim());
        }

        if (hasText(llmClientType)) {
            return resolveClientType(llmClientType.trim());
        }

        value = System.getenv(LLM_CLIENT_TYPE_ENV);
        if (hasText(value)) {
            return resolveClientType(value.trim());
        }

        value = readFromDotEnv(LLM_CLIENT_TYPE_ENV);
        if (hasText(value)) {
            return resolveClientType(value.trim());
        }

        return LlmClientType.SPRING_AI;
    }

    private LlmClientType resolveClientType(String value) {
        LlmClientType type = LlmClientType.fromString(value);
        if (type == null) {
            LOG.warn("无效的 llmClientType 值: '{}'，回退使用默认值 'springai'", value);
            return LlmClientType.SPRING_AI;
        }
        return type;
    }

    /**
     * Effective log level override.
     * Priority: -D paicli.logLevel > config.json > PAICLI_LOG_LEVEL env > .env > null (no override).
     */
    public String getLogLevel() {
        String value = System.getProperty(LOG_LEVEL_PROPERTY);
        if (hasText(value)) {
            return value.trim().toUpperCase();
        }

        if (hasText(logLevel)) {
            return logLevel.trim().toUpperCase();
        }

        value = System.getenv(LOG_LEVEL_ENV);
        if (hasText(value)) {
            return value.trim().toUpperCase();
        }

        value = readFromDotEnv(LOG_LEVEL_ENV);
        if (hasText(value)) {
            return value.trim().toUpperCase();
        }

        return null;
    }

    /**
     * Switches the persisted default provider and writes it back to config.json.
     */
    public boolean switchProvider(String provider) {
        if (!hasText(provider)) {
            return false;
        }
        String normalized = provider.toLowerCase();
        if (!providers.containsKey(normalized)) {
            return false;
        }
        this.defaultProvider = normalized;
        this.defaultProviderConfigured = true;
        save();
        return true;
    }

    /**
     * Priority for every provider value: -D > config.json > OS env > .env.
     */
    private String resolveString(String provider, String suffix, Function<ProviderConfig, String> jsonGetter) {
        String key = envKey(provider, suffix);

        String value = System.getProperty(key);
        if (hasText(value)) {
            return value.trim();
        }

        ProviderConfig pc = providers.get(provider);
        if (pc != null) {
            value = jsonGetter.apply(pc);
            if (hasText(value)) {
                return value.trim();
            }
        }

        value = System.getenv(key);
        if (hasText(value)) {
            return value.trim();
        }

        value = readFromDotEnv(key);
        if (hasText(value)) {
            return value.trim();
        }

        return null;
    }

    private static String envKey(String provider, String suffix) {
        return provider.toUpperCase() + "_" + suffix;
    }

    public static PaiCliConfig load() {
        if (!Files.exists(CONFIG_FILE)) {
            return new PaiCliConfig();
        }
        try {
            JsonNode root = MAPPER.readTree(CONFIG_FILE.toFile());
            PaiCliConfig config = MAPPER.treeToValue(root, PaiCliConfig.class);
            config.defaultProviderConfigured = root.has("defaultProvider");
            return config;
        } catch (IOException e) {
            System.err.println("Failed to load config, using defaults: " + e.getMessage());
            return new PaiCliConfig();
        }
    }

    public void save() {
        try {
            Files.createDirectories(CONFIG_DIR);
            MAPPER.writeValue(CONFIG_FILE.toFile(), this);
        } catch (IOException e) {
            System.err.println("Failed to save config: " + e.getMessage());
        }
    }

    private static boolean hasText(String value) {
        return value != null && !value.isBlank();
    }

    private static String readFromDotEnv(String key) {
        File[] envFiles = {new File(".env"), new File(System.getProperty("user.home"), ".env")};
        for (File envFile : envFiles) {
            if (!envFile.exists()) {
                continue;
            }
            try (BufferedReader reader = new BufferedReader(new FileReader(envFile))) {
                String line;
                while ((line = reader.readLine()) != null) {
                    line = line.trim();
                    if (line.isEmpty() || line.startsWith("#")) {
                        continue;
                    }
                    if (line.startsWith(key + "=")) {
                        return line.substring((key + "=").length()).trim();
                    }
                }
            } catch (IOException ignored) {
                // Ignore unreadable .env files.
            }
        }
        return null;
    }

    @Data
    @JsonIgnoreProperties(ignoreUnknown = true)
    public static class ProviderConfig {
        private String apiKey;
        private String baseUrl;
        private String model;
        private double temperature = 0.7;
        private int maxTokens = 8192;

        public ProviderConfig() {
        }

        public ProviderConfig(String apiKey, String baseUrl, String model) {
            this.apiKey = apiKey;
            this.baseUrl = baseUrl;
            this.model = model;
        }
    }
}
