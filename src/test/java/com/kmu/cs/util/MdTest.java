package com.kmu.cs.util;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

/** 知识库答案渲染：先转义再渲染，防止存储型 XSS（安全自查项）。 */
class MdTest {

    @Test
    void escapesHtml() {
        assertEquals("&lt;script&gt;alert(&#39;x&#39;)&lt;/script&gt;", Md.escape("<script>alert('x')</script>"));
        assertEquals("", Md.escape(null));
    }

    @Test
    void scriptInAnswerIsNotExecutable() {
        String html = Md.render("**注意** <img src=x onerror=alert(1)>");
        assertTrue(html.contains("<strong>注意</strong>"));
        assertFalse(html.contains("<img"));
    }

    @Test
    void lists() {
        String html = Md.render("步骤：\n1. 打开订单\n2. 点击退款\n- 备注");
        assertTrue(html.contains("<ol><li>打开订单</li><li>点击退款</li></ol>"), html);
        assertTrue(html.contains("<ul><li>备注</li></ul>"), html);
    }
}
