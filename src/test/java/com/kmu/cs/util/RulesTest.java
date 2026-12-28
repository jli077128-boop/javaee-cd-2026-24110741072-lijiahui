package com.kmu.cs.util;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

/** 规则版 AI：工单自动分类与优先级（UC05 / F11），推荐话术（UC09 / F10）。 */
class RulesTest {

    @Test
    void classifyByKeyword() {
        assertArrayEquals(new String[]{"退款售后", "HIGH"}, Rules.classify("我想申请退款"));
        assertArrayEquals(new String[]{"账号安全", "URGENT"}, Rules.classify("账号被盗了"));
        assertArrayEquals(new String[]{"物流配送", "MEDIUM"}, Rules.classify("快递三天没动"));
    }

    @Test
    void classifyFallback() {
        assertArrayEquals(new String[]{"其他", "MEDIUM"}, Rules.classify("你好"));
        assertArrayEquals(new String[]{"其他", "MEDIUM"}, Rules.classify(null));
    }

    @Test
    void everyCategoryHasThreeSuggestions() {
        for (String c : Dict.TICKET_CATEGORIES) {
            if ("其他".equals(c)) continue;
            assertEquals(3, Rules.SUGGEST.getOrDefault(c, Rules.SUGGEST.get("default")).size(), c);
        }
        assertEquals(3, Rules.SUGGEST.get("default").size());
    }
}
