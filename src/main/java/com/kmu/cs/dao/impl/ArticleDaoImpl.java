package com.kmu.cs.dao.impl;

import com.kmu.cs.dao.ArticleDao;
import com.kmu.cs.dao.BaseDao;
import com.kmu.cs.entity.KbArticle;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

public class ArticleDaoImpl extends BaseDao implements ArticleDao {

    private static final String SELECT = "SELECT a.*, c.name AS category_name FROM kb_article a LEFT JOIN kb_category c ON a.category_id = c.id ";

    /** 关键字达到 ngram_token_size（默认 2）才走全文索引 */
    static final int FULLTEXT_MIN_LEN = 2;

    /**
     * 用户输入 → 全文检索 BOOLEAN MODE 表达式。
     * 先去掉 + - > < ( ) ~ * " @ 等布尔运算符（防止用户输入改变查询语义），按空格拆词，每个词加 + 表示「必须包含」。
     * ngram 分词下每个词按短语匹配，结果与 LIKE '%词%' 一致，但走索引并能按相关度排序。
     * 任一词不足 2 个字时返回 null，调用方退回 LIKE。
     */
    static String toBooleanQuery(String keyword) {
        if (keyword == null) return null;
        String cleaned = keyword.replaceAll("[+\\-><()~*\"@]", " ").trim();
        if (cleaned.isEmpty()) return null;
        StringBuilder b = new StringBuilder();
        for (String w : cleaned.split("\\s+")) {
            if (w.length() < FULLTEXT_MIN_LEN) return null;
            if (b.length() > 0) b.append(' ');
            b.append('+').append(w);
        }
        return b.toString();
    }

    private static final RowMapper<KbArticle> MAPPER = rs -> {
        KbArticle a = new KbArticle();
        a.setId(rs.getLong("id"));
        a.setCategoryId(rs.getLong("category_id"));
        a.setQuestion(rs.getString("question"));
        a.setAnswer(rs.getString("answer"));
        a.setKeywords(rs.getString("keywords"));
        a.setHitCount(rs.getInt("hit_count"));
        a.setStatus(rs.getInt("status"));
        a.setCreateTime(getTime(rs, "create_time"));
        a.setUpdateTime(getTime(rs, "update_time"));
        a.setCategoryName(rs.getString("category_name"));
        return a;
    };

    @Override
    public List<KbArticle> list(Long categoryId, String keyword, boolean onlyEnabled) {
        StringBuilder sql = new StringBuilder(SELECT).append("WHERE 1=1");
        List<Object> args = new ArrayList<>();
        if (categoryId != null) {
            sql.append(" AND a.category_id = ?");
            args.add(categoryId);
        }
        String k = keyword == null ? "" : keyword.trim();
        String boolQuery = toBooleanQuery(k);
        boolean fullText = boolQuery != null;
        if (fullText) {
            // 全文索引 ft_article_qa(question, answer)，ngram 分词；keywords 同义词列仍用 LIKE 兜底
            sql.append(" AND (MATCH(a.question, a.answer) AGAINST (? IN BOOLEAN MODE) OR a.keywords LIKE ?)");
            args.add(boolQuery);
            args.add(like(k));
        } else if (!k.isEmpty()) {
            // 单个字低于 ngram_token_size(2)，全文索引查不到，退回 LIKE
            sql.append(" AND (a.question LIKE ? OR a.keywords LIKE ? OR a.answer LIKE ?)");
            String l = like(k);
            args.add(l);
            args.add(l);
            args.add(l);
        }
        if (onlyEnabled) sql.append(" AND a.status = 1");
        if (fullText) {
            sql.append(" ORDER BY MATCH(a.question, a.answer) AGAINST (? IN BOOLEAN MODE) DESC, a.hit_count DESC, a.id");
            args.add(boolQuery);
        } else {
            sql.append(" ORDER BY a.hit_count DESC, a.id");
        }
        return query(sql.toString(), MAPPER, args.toArray());
    }

    @Override
    public List<KbArticle> hot(int limit) {
        return query(SELECT + "WHERE a.status = 1 ORDER BY a.hit_count DESC LIMIT ?", MAPPER, limit);
    }

    @Override
    public KbArticle findById(Long id) {
        return queryOne(SELECT + "WHERE a.id = ?", MAPPER, id);
    }

    @Override
    public long insert(KbArticle a) {
        LocalDateTime now = LocalDateTime.now();
        return insert("INSERT INTO kb_article (category_id, question, answer, keywords, hit_count, status, create_time, update_time) VALUES (?,?,?,?,0,?,?,?)",
                a.getCategoryId(), a.getQuestion(), a.getAnswer(), a.getKeywords(), a.getStatus() == null ? 1 : a.getStatus(), now, now);
    }

    @Override
    public void update(KbArticle a) {
        update("UPDATE kb_article SET category_id = ?, question = ?, answer = ?, keywords = ?, status = ?, update_time = ? WHERE id = ?",
                a.getCategoryId(), a.getQuestion(), a.getAnswer(), a.getKeywords(), a.getStatus(), LocalDateTime.now(), a.getId());
    }

    @Override
    public void delete(Long id) {
        update("DELETE FROM kb_article WHERE id = ?", id);
    }

    @Override
    public void updateStatus(Long id, int status) {
        update("UPDATE kb_article SET status = ?, update_time = ? WHERE id = ?", status, LocalDateTime.now(), id);
    }

    @Override
    public void increaseHit(Long id) {
        update("UPDATE kb_article SET hit_count = hit_count + 1 WHERE id = ?", id);
    }

    @Override
    public long countByCategory(Long categoryId) {
        return count("SELECT COUNT(*) FROM kb_article WHERE category_id = ?", categoryId);
    }
}
