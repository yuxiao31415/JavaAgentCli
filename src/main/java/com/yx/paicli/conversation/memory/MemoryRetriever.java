package com.yx.paicli.conversation.memory;

import com.huaban.analysis.jieba.JiebaSegmenter;
import com.huaban.analysis.jieba.SegToken;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.util.*;
import java.util.stream.Collectors;

/**
 * 记忆检索器，提供关键词检索、语义检索和混合排序能力。
 * <p>
 * 支持三种检索范围：
 * <ul>
 *   <li>{@code current-session} — 仅当前会话关联的记忆</li>
 *   <li>{@code all-sessions} — 所有会话的记忆</li>
 *   <li>{@code long-term-only} — 仅长期记忆（排除中期摘要）</li>
 * </ul>
 * 混合排序公式：score = 0.4 × keyword_match + 0.6 × semantic_similarity
 * </p>
 */
public class MemoryRetriever {

    private static final Logger log = LoggerFactory.getLogger(MemoryRetriever.class);

    // 搜索范围常量
    public static final String SCOPE_CURRENT_SESSION = "current-session";
    public static final String SCOPE_ALL_SESSIONS = "all-sessions";
    public static final String SCOPE_LONG_TERM_ONLY = "long-term-only";

    // 混合排序权重
    private static final double KEYWORD_WEIGHT = 0.4;
    private static final double SEMANTIC_WEIGHT = 0.6;
    private static final double DEFAULT_SIMILARITY_THRESHOLD = 0.5;

    private final MemoryStore memoryStore;
    private final JiebaSegmenter segmenter;

    public MemoryRetriever(MemoryStore memoryStore) {
        this.memoryStore = memoryStore;
        this.segmenter = new JiebaSegmenter();
    }

    /**
     * 检索记忆条目。
     *
     * @param query     查询文本
     * @param scope     搜索范围（current-session / all-sessions / long-term-only）
     * @param sessionId 当前会话 ID（仅 SCOPE_CURRENT_SESSION 时使用）
     * @param limit     最大返回数量
     * @return 按相关度降序排列的搜索结果列表
     */
    public List<SearchResult> retrieve(String query, String scope, String sessionId, int limit) {
        if (query == null || query.isBlank()) {
            return List.of();
        }

        // 确定候选记忆
        List<MemoryEntry> candidates = getCandidates(scope, sessionId);
        if (candidates.isEmpty()) {
            return List.of();
        }

        // Jieba 分词
        List<String> queryTokens = tokenize(query);
        log.debug("查询分词: {} → {}", query, queryTokens);

        // 计算每个候选记忆的得分
        Map<String, double[]> tfidfVectors = buildTfidfVectors(candidates);

        List<SearchResult> results = new ArrayList<>();
        for (MemoryEntry entry : candidates) {
            double keywordScore = computeKeywordScore(entry, queryTokens);
            double semanticScore = computeSemanticScore(entry, queryTokens, candidates, tfidfVectors);
            double finalScore = KEYWORD_WEIGHT * keywordScore + SEMANTIC_WEIGHT * semanticScore;

            if (finalScore >= DEFAULT_SIMILARITY_THRESHOLD) {
                String excerpt = generateExcerpt(entry.getContent(), queryTokens, 100);
                results.add(new SearchResult(
                        entry, keywordScore, semanticScore, finalScore, excerpt
                ));
            }
        }

        // 按分数降序排列，截取 limit 条
        results.sort((a, b) -> Double.compare(b.finalScore, a.finalScore));
        if (results.size() > limit) {
            results = results.subList(0, limit);
        }

        log.debug("检索完成: 查询=\"{}\", 范围={}, 结果={}条", query, scope, results.size());
        return results;
    }

    /**
     * 获取候选记忆列表。
     */
    private List<MemoryEntry> getCandidates(String scope, String sessionId) {
        return switch (scope != null ? scope : SCOPE_ALL_SESSIONS) {
            case SCOPE_CURRENT_SESSION -> {
                if (sessionId == null) yield List.of();
                yield memoryStore.findBySessionId(sessionId);
            }
            case SCOPE_LONG_TERM_ONLY -> memoryStore.findAllValid().stream()
                    .filter(e -> !MemoryEntry.TYPE_SUMMARY.equals(e.getType()))
                    .collect(Collectors.toList());
            default -> memoryStore.findAllValid();
        };
    }

    // ========== 关键词检索 ==========

    /**
     * 基于 Jieba 分词 + 多关键词匹配计算关键词得分。
     */
    private double computeKeywordScore(MemoryEntry entry, List<String> queryTokens) {
        String content = entry.getContent().toLowerCase();
        int matchCount = 0;

        for (String token : queryTokens) {
            if (token.length() >= 2 && content.contains(token.toLowerCase())) {
                matchCount++;
            }
        }

        if (matchCount == 0) return 0.0;

        double ratio = (double) matchCount / queryTokens.size();
        // 为精确匹配和高匹配比例提供加分
        if (ratio >= 0.8) return 0.9;
        if (ratio >= 0.5) return 0.7;
        if (ratio >= 0.3) return 0.5;
        return 0.3;
    }

    // ========== 语义检索（TF-IDF + 余弦相似度） ==========

    /**
     * 为候选记忆构建 TF-IDF 向量。
     */
    private Map<String, double[]> buildTfidfVectors(List<MemoryEntry> candidates) {
        // 构建词汇表
        Set<String> vocabulary = new LinkedHashSet<>();
        List<List<String>> allTokens = new ArrayList<>();

        for (MemoryEntry entry : candidates) {
            List<String> tokens = tokenize(entry.getContent());
            allTokens.add(tokens);
            vocabulary.addAll(tokens);
        }

        List<String> vocabList = new ArrayList<>(vocabulary);
        int docCount = candidates.size();
        Map<String, double[]> vectors = new LinkedHashMap<>();

        for (int i = 0; i < docCount; i++) {
            List<String> tokens = allTokens.get(i);
            double[] vector = new double[vocabList.size()];

            // TF: 词频
            Map<String, Integer> termFreq = new HashMap<>();
            for (String t : tokens) {
                termFreq.merge(t, 1, Integer::sum);
            }

            // TF-IDF
            for (int j = 0; j < vocabList.size(); j++) {
                String term = vocabList.get(j);
                int tf = termFreq.getOrDefault(term, 0);
                if (tf == 0) continue;

                // IDF: 逆文档频率
                long docsWithTerm = allTokens.stream().filter(t -> t.contains(term)).count();
                double idf = Math.log((double) docCount / (1 + docsWithTerm)) + 1;

                vector[j] = tf * idf;
            }

            vectors.put(candidates.get(i).getId(), vector);
        }

        return vectors;
    }

    /**
     * 计算语义相似度得分（余弦相似度）。
     */
    private double computeSemanticScore(MemoryEntry entry, List<String> queryTokens,
                                        List<MemoryEntry> candidates,
                                        Map<String, double[]> tfidfVectors) {
        double[] entryVector = tfidfVectors.get(entry.getId());
        if (entryVector == null) return 0.0;

        // 构建查询向量（简化：使用 TF 作为权重）
        Map<String, Integer> queryFreq = new HashMap<>();
        for (String t : queryTokens) {
            queryFreq.merge(t, 1, Integer::sum);
        }

        double[] queryVector = new double[entryVector.length];
        Set<String> allTerms = new LinkedHashSet<>();
        for (MemoryEntry c : candidates) {
            allTerms.addAll(tokenize(c.getContent()));
        }
        List<String> vocabList = new ArrayList<>(allTerms);

        for (int i = 0; i < vocabList.size() && i < queryVector.length; i++) {
            queryVector[i] = queryFreq.getOrDefault(vocabList.get(i), 0);
        }

        // 余弦相似度
        double dotProduct = 0.0;
        double normA = 0.0;
        double normB = 0.0;

        int dim = Math.min(entryVector.length, queryVector.length);
        for (int i = 0; i < dim; i++) {
            dotProduct += entryVector[i] * queryVector[i];
            normA += entryVector[i] * entryVector[i];
            normB += queryVector[i] * queryVector[i];
        }

        if (normA == 0 || normB == 0) return 0.0;

        return dotProduct / (Math.sqrt(normA) * Math.sqrt(normB));
    }

    // ========== 辅助方法 ==========

    /**
     * 使用 Jieba 进行中文分词。
     */
    private List<String> tokenize(String text) {
        if (text == null || text.isBlank()) {
            return List.of();
        }
        return segmenter.process(text, JiebaSegmenter.SegMode.SEARCH).stream()
                .map(t -> t.word)
                .filter(w -> w.length() >= 2)
                .map(String::toLowerCase)
                .distinct()
                .collect(Collectors.toList());
    }

    /**
     * 生成带高亮标记的摘要片段。
     */
    private String generateExcerpt(String content, List<String> queryTokens, int maxLength) {
        if (content.length() <= maxLength) {
            return content;
        }

        // 找到第一个匹配关键词的位置，取前后文本
        int bestPos = 0;
        String lower = content.toLowerCase();
        for (String token : queryTokens) {
            if (token.length() >= 2) {
                int pos = lower.indexOf(token.toLowerCase());
                if (pos >= 0) {
                    bestPos = Math.max(0, pos - 20);
                    break;
                }
            }
        }

        int end = Math.min(bestPos + maxLength, content.length());
        int start = Math.max(0, end - maxLength);
        String excerpt = content.substring(start, end);

        return (start > 0 ? "..." : "") + excerpt + (end < content.length() ? "..." : "");
    }

    // ========== 内部类型 ==========

    /**
     * 检索结果，包含匹配的记忆条目、各类得分和上下文摘要。
     */
    public record SearchResult(
            MemoryEntry entry,
            double keywordScore,
            double semanticScore,
            double finalScore,
            String excerpt
    ) {
        /**
         * 判断匹配类型。
         */
        public String matchType() {
            if (keywordScore > 0.5 && semanticScore > 0.5) return "hybrid";
            if (keywordScore > semanticScore) return "keyword";
            return "semantic";
        }

        @Override
        public String toString() {
            return String.format("SearchResult[score=%.2f, type=%s, excerpt=\"%s\"]",
                    finalScore, matchType(), excerpt);
        }
    }
}
