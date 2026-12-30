package com.kmu.cs.util;

import com.sun.net.httpserver.HttpServer;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.net.InetSocketAddress;
import java.net.http.HttpTimeoutException;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.Map;
import java.util.ArrayList;
import java.util.concurrent.Callable;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.Semaphore;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.atomic.AtomicReference;

import static org.junit.jupiter.api.Assertions.*;

/**
 * LlmClient 用本机假服务（JDK 自带 HttpServer）模拟 OpenAI 兼容接口，不依赖网络和真实 key。
 * 覆盖：正常回答、请求格式、接口报错、超时、环境变量优先级。报错和超时都必须抛异常，
 * ChatServiceImpl.answer 捕获后退回知识库答案（见 ADR-04）。
 */
class LlmClientTest {

    private HttpServer server;
    private String base;
    private final AtomicReference<String> lastBody = new AtomicReference<>();
    private final AtomicReference<String> lastAuth = new AtomicReference<>();
    private final AtomicInteger hits = new AtomicInteger();
    private volatile int status = 200;
    private volatile long delayMs = 0;
    private volatile String reply = "{\"choices\":[{\"message\":{\"role\":\"assistant\",\"content\":\"您好，退款 1-3 个工作日到账\"}}]}";

    @BeforeEach
    void start() throws Exception {
        server = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
        server.createContext("/v1/chat/completions", ex -> {
            hits.incrementAndGet();
            lastBody.set(new String(ex.getRequestBody().readAllBytes(), StandardCharsets.UTF_8));
            lastAuth.set(ex.getRequestHeaders().getFirst("Authorization"));
            try { Thread.sleep(delayMs); } catch (InterruptedException ignored) { }
            byte[] out = reply.getBytes(StandardCharsets.UTF_8);
            ex.sendResponseHeaders(status, out.length);
            ex.getResponseBody().write(out);
            ex.close();
        });
        server.setExecutor(Executors.newFixedThreadPool(32)); // 默认单线程，测限流要能同时处理多个请求
        server.start();
        base = "http://127.0.0.1:" + server.getAddress().getPort() + "/v1";
    }

    @AfterEach
    void stop() {
        server.stop(0);
    }

    private static List<Map<String, String>> msgs() {
        return List.of(Map.of("role", "system", "content", "你是客服"), Map.of("role", "user", "content", "怎么退款"));
    }

    @Test
    void returnsAssistantContentAndSendsOpenAiFormat() throws Exception {
        assertEquals("您好，退款 1-3 个工作日到账", LlmClient.chat(base, "sk-test", "deepseek-chat", 5, msgs()));
        assertEquals("Bearer sk-test", lastAuth.get());
        assertTrue(lastBody.get().contains("\"model\":\"deepseek-chat\""));
        assertTrue(lastBody.get().contains("\"role\":\"user\"") && lastBody.get().contains("怎么退款"));
    }

    @Test
    void non200Throws() {
        status = 401;
        reply = "{\"error\":\"invalid api key\"}";
        Exception e = assertThrows(RuntimeException.class, () -> LlmClient.chat(base, "bad", "m", 5, msgs()));
        assertTrue(e.getMessage().contains("401"));
    }

    @Test
    void timeoutThrows() {
        delayMs = 2500;
        assertThrows(HttpTimeoutException.class, () -> LlmClient.chat(base, "k", "m", 1, msgs()));
    }

    @Test
    void malformedReplyThrows() {
        reply = "{\"choices\":[]}";
        assertThrows(Exception.class, () -> LlmClient.chat(base, "k", "m", 5, msgs()));
    }

    @Test
    void concurrentCallsBeyondLimitFailFastInsteadOfQueueing() throws Exception {
        delayMs = 1500;
        Semaphore permits = new Semaphore(20);
        ExecutorService pool = Executors.newFixedThreadPool(25);
        List<Future<String>> fs = new ArrayList<>();
        for (int i = 0; i < 25; i++) {
            Callable<String> c = () -> {
                try {
                    return LlmClient.chat(permits, base, "k", "m", 5, msgs());
                } catch (LlmClient.BusyException e) {
                    return "BUSY";
                }
            };
            fs.add(pool.submit(c));
        }
        int busy = 0;
        for (Future<String> f : fs) if ("BUSY".equals(f.get())) busy++;
        pool.shutdown();
        assertEquals(5, busy, "超过 20 个的请求应立即退回");
        assertEquals(20, hits.get(), "真正发到大模型的只有 20 个");
        assertEquals(20, permits.availablePermits(), "请求结束后许可全部归还");
    }

    @Test
    void permitReleasedAfterFailure() {
        status = 500;
        Semaphore permits = new Semaphore(1);
        assertThrows(RuntimeException.class, () -> LlmClient.chat(permits, base, "k", "m", 5, msgs()));
        assertEquals(1, permits.availablePermits());
    }

    @Test
    void envOverridesPropertiesFile() {
        assertEquals("env-key", LlmClient.pick("env-key", "file-key"));
        assertEquals("file-key", LlmClient.pick("  ", " file-key "));
        assertEquals("file-key", LlmClient.pick(null, "file-key"));
        assertEquals("", LlmClient.pick(null, null));
    }

    @Test
    void disabledWithoutKeyInTestEnvironment() {
        // 仓库里的 llm.properties 不带 key，测试环境也没设 CS_LLM_API_KEY：必须是未启用，回答走知识库
        if (System.getenv("CS_LLM_API_KEY") == null) assertFalse(LlmClient.enabled());
    }
}
