package com.kmu.cs.service.impl;

import com.kmu.cs.dao.ChatMessageDao;
import com.kmu.cs.dao.ChatSessionDao;
import com.kmu.cs.dao.TicketDao;
import com.kmu.cs.dao.TicketRecordDao;
import com.kmu.cs.dao.UserDao;
import com.kmu.cs.entity.ChatMessage;
import com.kmu.cs.entity.ChatSession;
import com.kmu.cs.entity.SysUser;
import com.kmu.cs.entity.Ticket;
import com.kmu.cs.entity.TicketRecord;
import com.kmu.cs.util.Tx;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

/**
 * 手写的内存版 DAO 与事务（测试替身），只实现被测 Service 用到的行为，不连数据库。
 * failNextInsert = true 时下一次 insert 抛 RuntimeException，模拟数据库异常，用来验证事务回滚。
 */
final class FakeDaos {
    private FakeDaos() {
    }

    static SysUser user(long id, String role, String nickname, int status) {
        SysUser u = new SysUser();
        u.setId(id);
        u.setUsername(role.toLowerCase() + id);
        u.setNickname(nickname);
        u.setRole(role);
        u.setStatus(status);
        return u;
    }

    /** 记录 begin / commit / rollback 的调用顺序 */
    static final class FakeTx implements Tx {
        final List<String> calls = new ArrayList<>();

        @Override
        public void begin() { calls.add("begin"); }

        @Override
        public void commit() { calls.add("commit"); }

        @Override
        public void rollback() { calls.add("rollback"); }
    }

    static final class Tickets implements TicketDao {
        final Map<Long, Ticket> rows = new LinkedHashMap<>();
        boolean failNextInsert;
        int updates;
        /** 模拟「查出待关闭列表之后、条件更新之前」有人改了这张工单 */
        java.util.function.Consumer<Long> beforeConditionalClose;
        private long seq;

        @Override
        public Ticket findById(Long id) { return rows.get(id); }

        @Override
        public List<Ticket> listByUser(Long userId) {
            return rows.values().stream().filter(t -> t.getUserId().equals(userId)).collect(Collectors.toList());
        }

        @Override
        public List<Ticket> listByAssignee(Long agentId, String status) {
            return rows.values().stream().filter(t -> agentId.equals(t.getAssigneeId())
                    && (status == null || status.equals(t.getStatus()))).collect(Collectors.toList());
        }

        @Override
        public List<Ticket> listAll(String status, String keyword) { return new ArrayList<>(rows.values()); }

        @Override
        public String maxNoLike(String prefix) {
            return rows.values().stream().map(Ticket::getTicketNo).filter(n -> n != null && n.startsWith(prefix))
                    .max(String::compareTo).orElse(null);
        }

        @Override
        public long insert(Ticket t) {
            if (failNextInsert) {
                failNextInsert = false;
                throw new RuntimeException("数据库插入失败：模拟连接中断");
            }
            t.setId(++seq);
            rows.put(t.getId(), t);
            return t.getId();
        }

        @Override
        public void update(Ticket t) {
            updates++;
            rows.put(t.getId(), t);
        }

        @Override
        public long countByStatus(String status) {
            return rows.values().stream().filter(t -> status.equals(t.getStatus())).count();
        }

        @Override
        public Map<String, Long> groupByStatus() { return Map.of(); }

        @Override
        public Map<String, Long> groupByCategory() { return Map.of(); }

        @Override
        public List<Long> listResolvedIdsBefore(java.time.LocalDateTime cutoff) {
            return rows.values().stream()
                    .filter(t -> "RESOLVED".equals(t.getStatus()) && t.getUpdateTime() != null && t.getUpdateTime().isBefore(cutoff))
                    .map(Ticket::getId).collect(Collectors.toList());
        }

        @Override
        public int closeIfResolvedBefore(Long id, java.time.LocalDateTime cutoff, java.time.LocalDateTime now) {
            if (beforeConditionalClose != null) beforeConditionalClose.accept(id);
            Ticket t = rows.get(id);
            if (t == null || !"RESOLVED".equals(t.getStatus()) || t.getUpdateTime() == null || !t.getUpdateTime().isBefore(cutoff)) return 0;
            t.setStatus("CLOSED");
            t.setUpdateTime(now);
            updates++;
            return 1;
        }
    }

    static final class Records implements TicketRecordDao {
        final List<TicketRecord> rows = new ArrayList<>();
        boolean failNextInsert;

        @Override
        public List<TicketRecord> listByTicket(Long ticketId) {
            return rows.stream().filter(r -> r.getTicketId().equals(ticketId)).collect(Collectors.toList());
        }

        @Override
        public long insert(TicketRecord r) {
            if (failNextInsert) {
                failNextInsert = false;
                throw new RuntimeException("数据库插入失败：模拟连接中断");
            }
            r.setId((long) rows.size() + 1);
            rows.add(r);
            return r.getId();
        }
    }

    static final class Users implements UserDao {
        final Map<Long, SysUser> rows = new LinkedHashMap<>();

        Users add(SysUser u) {
            rows.put(u.getId(), u);
            return this;
        }

        @Override
        public SysUser findById(Long id) { return rows.get(id); }

        @Override
        public SysUser findByUsername(String username) {
            return rows.values().stream().filter(u -> u.getUsername().equals(username)).findFirst().orElse(null);
        }

        @Override
        public List<SysUser> list(String role, String keyword) { return new ArrayList<>(rows.values()); }

        @Override
        public long insert(SysUser u) {
            if (u.getId() == null) u.setId(rows.keySet().stream().mapToLong(Long::longValue).max().orElse(0) + 1);
            if (u.getStatus() == null) u.setStatus(1);
            rows.put(u.getId(), u);
            return u.getId();
        }

        @Override
        public void updateStatus(Long id, int status) { rows.get(id).setStatus(status); }

        @Override
        public void updatePassword(Long id, String hash) { rows.get(id).setPassword(hash); }

        @Override
        public void updateOnline(Long id, int online) { rows.get(id).setOnline(online); }

        @Override
        public long countByRole(String role) {
            return rows.values().stream().filter(u -> role.equals(u.getRole())).count();
        }

        @Override
        public long countOnlineAgents() { return 0; }
    }

    static final class Sessions implements ChatSessionDao {
        final Map<Long, ChatSession> rows = new LinkedHashMap<>();
        int updates;
        private long seq;

        ChatSession add(long userId, String mode, String status) {
            ChatSession s = new ChatSession();
            s.setUserId(userId);
            s.setTitle("会话" + (seq + 1));
            s.setMode(mode);
            s.setStatus(status);
            s.setAiSolved(1);
            insert(s);
            return s;
        }

        @Override
        public ChatSession findById(Long id) { return id == null ? null : rows.get(id); }

        @Override
        public List<ChatSession> listByUser(Long userId, int limit) {
            return rows.values().stream().filter(s -> s.getUserId().equals(userId)).limit(limit).collect(Collectors.toList());
        }

        @Override
        public List<ChatSession> listQueueAndMine(Long agentId) { return new ArrayList<>(); }

        @Override
        public Map<LocalDate, long[]> dailyCounts(LocalDateTime from) { return Map.of(); }

        @Override
        public long insert(ChatSession s) {
            s.setId(++seq);
            rows.put(s.getId(), s);
            return s.getId();
        }

        @Override
        public void update(ChatSession s) {
            updates++;
            rows.put(s.getId(), s);
        }

        /** 排在 id 之前、仍在排队的会话数 */
        @Override
        public long countQueueBefore(Long id) {
            return rows.values().stream().filter(s -> s.getId() < id && "QUEUE".equals(s.getStatus())).count();
        }

        @Override
        public long countQueue() {
            return rows.values().stream().filter(s -> "QUEUE".equals(s.getStatus())).count();
        }
    }

    static final class Messages implements ChatMessageDao {
        final List<ChatMessage> rows = new ArrayList<>();

        @Override
        public List<ChatMessage> listBySession(Long sessionId) {
            return rows.stream().filter(m -> m.getSessionId().equals(sessionId)).collect(Collectors.toList());
        }

        @Override
        public List<ChatMessage> listAfter(Long sessionId, Long afterId) {
            long a = afterId == null ? 0 : afterId;
            return rows.stream().filter(m -> m.getSessionId().equals(sessionId) && m.getId() > a).collect(Collectors.toList());
        }

        @Override
        public List<ChatMessage> lastN(Long sessionId, int n) {
            List<ChatMessage> all = listBySession(sessionId);
            return all.subList(Math.max(0, all.size() - n), all.size());
        }

        @Override
        public long insert(ChatMessage m) {
            m.setId((long) rows.size() + 1);
            rows.add(m);
            return m.getId();
        }
    }
}
