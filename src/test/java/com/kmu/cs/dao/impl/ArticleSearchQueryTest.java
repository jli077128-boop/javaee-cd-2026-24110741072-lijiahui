package com.kmu.cs.dao.impl;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

/** 知识库全文检索：用户输入转换为 BOOLEAN MODE 表达式（DB 评语第 2 条：FULLTEXT 索引）。 */
class ArticleSearchQueryTest {

    @Test
    void singleAndMultipleWords() {
        assertEquals("+退款", ArticleDaoImpl.toBooleanQuery("退款"));
        assertEquals("+退款 +发票", ArticleDaoImpl.toBooleanQuery("  退款   发票 "));
    }

    @Test
    void operatorsAreStripped() {
        assertEquals("+退款 +发票", ArticleDaoImpl.toBooleanQuery("-退款* (发票)"));
        assertNull(ArticleDaoImpl.toBooleanQuery("+-*\"@"));
    }

    @Test
    void shortWordsFallBackToLike() {
        assertNull(ArticleDaoImpl.toBooleanQuery("退"));
        assertNull(ArticleDaoImpl.toBooleanQuery("退款 票"));
        assertNull(ArticleDaoImpl.toBooleanQuery(""));
        assertNull(ArticleDaoImpl.toBooleanQuery(null));
    }
}
