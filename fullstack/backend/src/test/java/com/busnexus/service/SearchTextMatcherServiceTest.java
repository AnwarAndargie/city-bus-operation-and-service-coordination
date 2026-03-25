package com.busnexus.service;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;

class SearchTextMatcherServiceTest {

    private final SearchTextMatcherService service = new SearchTextMatcherService();

    @Test
    void shouldMatchKeyword() {
        assertEquals("KEYWORD", service.matchStop("central", "Central Park Stop", "zhong xin yuan zhan"));
    }

    @Test
    void shouldMatchFullPinyin() {
        assertEquals("PINYIN_FULL", service.matchStop("zhongxin", "Central Park Stop", "zhong xin yuan zhan"));
    }

    @Test
    void shouldMatchPinyinInitials() {
        assertEquals("PINYIN_INITIAL", service.matchStop("zxyz", "Central Park Stop", "zhong xin yuan zhan"));
    }

    @Test
    void shouldReturnNoneForIllegalInput() {
        assertEquals("NONE", service.matchStop("", "Central Park Stop", "zhong xin yuan zhan"));
        assertEquals("NONE", service.matchStop("nomatch", "Central Park Stop", "zhong xin yuan zhan"));
    }
}
