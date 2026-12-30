package com.kmu.cs.util;

import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;

import java.io.InputStream;
import java.io.InputStreamReader;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.List;
import java.util.Map;
import java.util.Properties;
import java.util.concurrent.Semaphore;

/**
 * 大模型客户端：调用 OpenAI 兼容的 /chat/completions 接口（DeepSeek、通义千问、Kimi、智谱等都兼容）。
 * llm.properties 里 api-key 为空时 enabled() 返回 false，系统自动改用“知识库关键词匹配”回答。
 *
 * 配置优先级：环境变量 CS_LLM_BASE_URL / CS_LLM_API_KEY / CS_LLM_MODEL &gt; llm.properties。
 * 和数据库密码（CS_DB_*）同一个做法：key 只放在部署机器的环境变量里，不写进仓库里的配置文件，避免误提交。
 *
 * 限流（架构设计说明书 5.1 第 2 项）：调用是同步的，等待期间占着一个 Tomcat 线程。同时调用数超过
 * CS_LLM_MAX_CONCURRENT（默认 20）时不排队，直接抛 {@link BusyException}，调用方退回知识库答案；
 * 超时默认 10 秒（CS_LLM_TIMEOUT_SECONDS 或 llm.timeout-seconds）。这样外部接口再慢，也只会占住 20 个线程。
 */
public final class LlmClient {

    private static final String BASE_URL;
    private static final String API_KEY;
    private static final String MODEL;
    private static final int TIMEOUT;
    private static final Semaphore PERMITS;
    private static final HttpClient HTTP = HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(10)).build();

    static {
        Properties p = new Properties();
        try (InputStream in = LlmClient.class.getClassLoader().getResourceAsStream("llm.properties")) {
            if (in != null) p.load(new InputStreamReader(in, StandardCharsets.UTF_8));
        } catch (Exception ignored) {
        }
        BASE_URL = pick(System.getenv("CS_LLM_BASE_URL"), p.getProperty("llm.base-url", "")).replaceAll("/+$", "");
        API_KEY = pick(System.getenv("CS_LLM_API_KEY"), p.getProperty("llm.api-key", ""));
        MODEL = pick(System.getenv("CS_LLM_MODEL"), p.getProperty("llm.model", "deepseek-chat"));
        TIMEOUT = Integer.parseInt(pick(System.getenv("CS_LLM_TIMEOUT_SECONDS"), p.getProperty("llm.timeout-seconds", "10")));
        PERMITS = new Semaphore(Integer.parseInt(pick(System.getenv("CS_LLM_MAX_CONCURRENT"), p.getProperty("llm.max-concurrent", "20"))));
    }

    private LlmClient() {
    }

    /** 环境变量非空就用环境变量，否则用配置文件里的值 */
    static String pick(String env, String prop) {
        if (env != null && !env.isBlank()) return env.trim();
        return prop == null ? "" : prop.trim();
    }

    public static boolean enabled() {
        return !API_KEY.isEmpty() && !BASE_URL.isEmpty();
    }

    /** 一次性返回完整回答；messages 形如 [{role:system,content:..},{role:user,content:..}] */
    public static String chat(List<Map<String, String>> messages) throws Exception {
        return chat(PERMITS, BASE_URL, API_KEY, MODEL, TIMEOUT, messages);
    }

    /** 同时调用已达上限：不排队，让调用方马上退回知识库答案 */
    public static final class BusyException extends RuntimeException {
        BusyException() {
            super("大模型同时调用数已达上限，本次改用知识库回答");
        }
    }

    /** 先拿许可再发请求；拿不到立即抛 BusyException，请求结束（成功、报错、超时）都归还许可 */
    static String chat(Semaphore permits, String baseUrl, String apiKey, String model, int timeoutSeconds,
                       List<Map<String, String>> messages) throws Exception {
        if (!permits.tryAcquire()) throw new BusyException();
        try {
            return chat(baseUrl, apiKey, model, timeoutSeconds, messages);
        } finally {
            permits.release();
        }
    }

    /**
     * 实际发请求的方法，地址、key、超时都作为参数传入，单元测试可以指向本机的假服务。
     * 非 200、超时、返回格式不对都会抛异常，由调用方（ChatServiceImpl.answer）退回知识库答案。
     */
    static String chat(String baseUrl, String apiKey, String model, int timeoutSeconds,
                       List<Map<String, String>> messages) throws Exception {
        JsonObject body = new JsonObject();
        body.addProperty("model", model);
        body.addProperty("temperature", 0.5);
        JsonArray arr = new JsonArray();
        for (Map<String, String> m : messages) {
            JsonObject o = new JsonObject();
            o.addProperty("role", m.get("role"));
            o.addProperty("content", m.get("content"));
            arr.add(o);
        }
        body.add("messages", arr);
        HttpRequest req = HttpRequest.newBuilder(URI.create(baseUrl + "/chat/completions"))
                .timeout(Duration.ofSeconds(timeoutSeconds))
                .header("Content-Type", "application/json")
                .header("Authorization", "Bearer " + apiKey)
                .POST(HttpRequest.BodyPublishers.ofString(body.toString(), StandardCharsets.UTF_8))
                .build();
        HttpResponse<String> resp = HTTP.send(req, HttpResponse.BodyHandlers.ofString(StandardCharsets.UTF_8));
        if (resp.statusCode() != 200) throw new RuntimeException("大模型接口返回 " + resp.statusCode() + "：" + resp.body());
        JsonObject json = JsonParser.parseString(resp.body()).getAsJsonObject();
        return json.getAsJsonArray("choices").get(0).getAsJsonObject()
                .getAsJsonObject("message").get("content").getAsString();
    }
}
