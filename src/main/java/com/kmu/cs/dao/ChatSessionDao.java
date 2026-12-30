package com.kmu.cs.dao;

import com.kmu.cs.entity.ChatSession;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;

public interface ChatSessionDao {
    ChatSession findById(Long id);

    List<ChatSession> listByUser(Long userId, int limit);

    /** 客服工作台队列：排队中 + 该客服正在服务的 */
    List<ChatSession> listQueueAndMine(Long agentId);

    /**
     * 看板：从 from 起按天汇总会话，数据库只返回每天一行。
     * 值为 {会话数, AI 独立解决数, 有评分的会话数, 评分总和}。
     */
    Map<LocalDate, long[]> dailyCounts(LocalDateTime from);

    long insert(ChatSession s);

    void update(ChatSession s);

    long countQueueBefore(Long id);

    long countQueue();
}
