package com.kmu.cs.dao;

import com.kmu.cs.entity.Ticket;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;

public interface TicketDao {
    Ticket findById(Long id);

    List<Ticket> listByUser(Long userId);

    List<Ticket> listByAssignee(Long agentId, String status);

    List<Ticket> listAll(String status, String keyword);

    String maxNoLike(String prefix);

    long insert(Ticket t);

    void update(Ticket t);

    long countByStatus(String status);

    /** status → 数量 */
    Map<String, Long> groupByStatus();

    /** category → 数量 */
    Map<String, Long> groupByCategory();

    /** 「已解决」且最后更新时间早于 cutoff 的工单 id（超时自动关闭用） */
    List<Long> listResolvedIdsBefore(LocalDateTime cutoff);

    /**
     * 条件更新：仅当工单仍是「已解决」且最后更新早于 cutoff 时改为「已关闭」。
     * 返回受影响行数（0 表示期间已被用户关闭或退回处理中），避免与人工操作并发时误关。
     */
    int closeIfResolvedBefore(Long id, LocalDateTime cutoff, LocalDateTime now);
}
