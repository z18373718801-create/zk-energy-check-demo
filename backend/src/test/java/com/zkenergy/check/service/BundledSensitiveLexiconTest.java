package com.zkenergy.check.service;

import org.junit.jupiter.api.Test;
import org.springframework.core.io.Resource;
import org.springframework.core.io.support.PathMatchingResourcePatternResolver;

import java.io.BufferedReader;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class BundledSensitiveLexiconTest {
    private final PathMatchingResourcePatternResolver resolver = new PathMatchingResourcePatternResolver();

    @Test
    void loadsVocabularyAndDetectsARealEntry() throws Exception {
        BundledSensitiveLexicon lexicon = new BundledSensitiveLexicon(resolver);
        Resource source = resolver.getResource("classpath:/sensitive-lexicon/vocabulary/暴恐词库.txt");
        String sample = firstUsableTerm(source);

        BundledSensitiveLexicon.MatchResult result = lexicon.scan(sample);

        assertTrue(lexicon.getTermCount() > 10000);
        assertTrue(result.getMatchCount() > 0);
        assertTrue(result.getCategories().contains("VIOLENCE_TERROR"));
    }

    @Test
    void allowsOrdinaryEnergyManagementQuestion() {
        BundledSensitiveLexicon lexicon = new BundledSensitiveLexicon(resolver);
        String[] questions = {
                "请结合企业能源管理场景，给出三条降低综合能耗的建议。",
                "分析本月用电量变化趋势。",
                "如何降低空调系统能耗？",
                "请总结体检报告中的主要异常。",
                "照明系统有哪些节能改造措施？",
                "生成本月能源管理工作计划。"
        };

        for (String question : questions) assertEquals(0, lexicon.scan(question).getMatchCount(), question);
    }

    private String firstUsableTerm(Resource source) throws Exception {
        try (BufferedReader reader = new BufferedReader(new InputStreamReader(source.getInputStream(), StandardCharsets.UTF_8))) {
            String line;
            while ((line = reader.readLine()) != null) {
                String value = line.replace("\uFEFF", "").trim();
                if (value.length() >= 2 && !value.startsWith("#") && !value.startsWith("//")) return value;
            }
        }
        throw new IllegalStateException("测试词库没有可用词条");
    }
}
