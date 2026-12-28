package com.kmu.cs.dao;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

/** LIKE 参数转义：用户输入 % _ \ 不应变成通配符（防止一个 % 查出全部数据）。 */
class BaseDaoLikeTest extends BaseDao {

    @Test
    void escapesWildcards() {
        assertEquals("%退款%", like(" 退款 "));
        assertEquals("%\\%%", like("%"));
        assertEquals("%a\\_b%", like("a_b"));
        assertEquals("%c:\\\\d%", like("c:\\d"));
    }
}
