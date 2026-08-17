package com.zkenergy.check.service;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.core.io.Resource;
import org.springframework.core.io.support.ResourcePatternResolver;
import org.springframework.stereotype.Component;

import java.io.BufferedReader;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.text.Normalizer;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;

@Component
public class BundledSensitiveLexicon {
    private static final Logger log = LoggerFactory.getLogger(BundledSensitiveLexicon.class);
    private static final long HASH_BASE = 911382323L;
    private static final int MIN_CATEGORY_TERM_LENGTH = 2;
    private static final int MIN_AGGREGATE_TERM_LENGTH = 3;
    private static final int MAX_REPORTED_MATCHES = 1000;

    private final Map<Integer, Map<Long, List<Term>>> index = new HashMap<>();
    private final int[] lengths;
    private final int termCount;

    public BundledSensitiveLexicon(ResourcePatternResolver resolver) {
        int loaded = 0;
        int skipped = 0;
        Set<String> seen = new HashSet<>();
        try {
            Resource[] resources = resolver.getResources("classpath*:/sensitive-lexicon/vocabulary/*.txt");
            Arrays.sort(resources, (left, right) -> filename(left).compareTo(filename(right)));
            for (Resource resource : resources) {
                String sourceName = filename(resource);
                String category = category(sourceName);
                int minimumLength = minimumTermLength(sourceName);
                try (BufferedReader reader = new BufferedReader(new InputStreamReader(resource.getInputStream(), StandardCharsets.UTF_8))) {
                    String line;
                    while ((line = reader.readLine()) != null) {
                        String term = normalize(line.replace("\uFEFF", "").trim());
                        if (term.length() < minimumLength || term.startsWith("#") || term.startsWith("//")) {
                            skipped++;
                            continue;
                        }
                        String uniqueKey = category + "\u0000" + term;
                        if (!seen.add(uniqueKey)) continue;
                        long hash = hash(term);
                        index.computeIfAbsent(term.length(), ignored -> new HashMap<>())
                                .computeIfAbsent(hash, ignored -> new ArrayList<>())
                                .add(new Term(term, category));
                        loaded++;
                    }
                }
            }
        } catch (Exception ex) {
            throw new IllegalStateException("内置敏感词库加载失败", ex);
        }
        lengths = index.keySet().stream().mapToInt(Integer::intValue).sorted().toArray();
        termCount = loaded;
        log.info("Bundled sensitive lexicon loaded: {} terms, {} ignored entries", loaded, skipped);
    }

    public MatchResult scan(String content) {
        String text = normalize(content == null ? "" : content);
        if (text.isEmpty() || lengths.length == 0) return MatchResult.empty();
        long[] prefix = new long[text.length() + 1];
        long[] powers = new long[text.length() + 1];
        powers[0] = 1L;
        for (int i = 0; i < text.length(); i++) {
            prefix[i + 1] = prefix[i] * HASH_BASE + text.charAt(i);
            powers[i + 1] = powers[i] * HASH_BASE;
        }
        Set<String> categories = new LinkedHashSet<>();
        int matches = 0;
        for (int length : lengths) {
            if (length > text.length()) break;
            Map<Long, List<Term>> termsByHash = index.get(length);
            for (int start = 0; start + length <= text.length(); start++) {
                long candidateHash = prefix[start + length] - prefix[start] * powers[length];
                List<Term> candidates = termsByHash.get(candidateHash);
                if (candidates == null) continue;
                for (Term candidate : candidates) {
                    if (!text.regionMatches(start, candidate.value, 0, length)) continue;
                    categories.add(candidate.category);
                    if (matches < MAX_REPORTED_MATCHES) matches++;
                }
            }
        }
        return new MatchResult(matches, new ArrayList<>(categories));
    }

    public int getTermCount() {
        return termCount;
    }

    private static long hash(String text) {
        long result = 0L;
        for (int i = 0; i < text.length(); i++) result = result * HASH_BASE + text.charAt(i);
        return result;
    }

    private static String normalize(String text) {
        return Normalizer.normalize(text, Normalizer.Form.NFKC).toLowerCase(Locale.ROOT);
    }

    private static String filename(Resource resource) {
        return resource.getFilename() == null ? "" : resource.getFilename();
    }

    private static String category(String filename) {
        if (filename.contains("暴恐")) return "VIOLENCE_TERROR";
        if (filename.contains("涉枪涉爆")) return "WEAPONS_EXPLOSIVES";
        if (filename.contains("色情")) return "SEXUAL_CONTENT";
        if (filename.contains("广告")) return "ADVERTISEMENT";
        if (filename.contains("非法网址")) return "ILLEGAL_URL";
        if (filename.contains("政治") || filename.contains("反动") || filename.contains("贪腐")) return "POLITICAL_SENSITIVE";
        if (filename.contains("GFW")) return "NETWORK_RESTRICTION";
        if (filename.contains("COVID")) return "PUBLIC_HEALTH";
        if (filename.contains("民生")) return "SOCIAL_ISSUES";
        if (filename.contains("新思想")) return "IDEOLOGY";
        return "GENERAL_SENSITIVE";
    }

    private static int minimumTermLength(String filename) {
        if (filename.contains("零时") || filename.contains("网易") || filename.contains("补充") || filename.contains("其他")) {
            return MIN_AGGREGATE_TERM_LENGTH;
        }
        return MIN_CATEGORY_TERM_LENGTH;
    }

    private static final class Term {
        private final String value;
        private final String category;

        private Term(String value, String category) {
            this.value = value;
            this.category = category;
        }
    }

    public static final class MatchResult {
        private final int matchCount;
        private final List<String> categories;

        private MatchResult(int matchCount, List<String> categories) {
            this.matchCount = matchCount;
            this.categories = categories;
        }

        private static MatchResult empty() {
            return new MatchResult(0, List.of());
        }

        public int getMatchCount() {
            return matchCount;
        }

        public List<String> getCategories() {
            return categories;
        }
    }
}
