package com.kmu.cs.util;

import java.sql.SQLException;

/**
 * 事务边界的最小抽象：生产环境用 {@link #JDBC}（委托 DBUtil 的 ThreadLocal 手动事务），
 * 单元测试传入记录调用的假实现，就能在不连数据库的情况下验证「出错时回滚、成功时提交」。
 */
public interface Tx {
    void begin() throws SQLException;

    void commit();

    void rollback();

    /** 默认实现：DBUtil.beginTx / commit / rollback */
    Tx JDBC = new Tx() {
        @Override
        public void begin() throws SQLException { DBUtil.beginTx(); }

        @Override
        public void commit() { DBUtil.commit(); }

        @Override
        public void rollback() { DBUtil.rollback(); }
    };
}
