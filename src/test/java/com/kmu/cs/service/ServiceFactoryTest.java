package com.kmu.cs.service;

import com.kmu.cs.service.impl.AgentServiceImpl;
import com.kmu.cs.service.impl.ChatServiceImpl;
import com.kmu.cs.service.impl.KnowledgeServiceImpl;
import com.kmu.cs.service.impl.StatsServiceImpl;
import com.kmu.cs.service.impl.TicketServiceImpl;
import com.kmu.cs.service.impl.UserServiceImpl;
import org.junit.jupiter.api.Test;

import java.lang.reflect.Field;
import java.lang.reflect.Modifier;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;

import static org.junit.jupiter.api.Assertions.*;

/** 第 2 轮评语整改：ServiceFactory 单例与“无构造期循环依赖”约束 */
class ServiceFactoryTest {

    private static final Class<?>[] IMPLS = {UserServiceImpl.class, KnowledgeServiceImpl.class, TicketServiceImpl.class,
            ChatServiceImpl.class, AgentServiceImpl.class, StatsServiceImpl.class};

    @Test
    void gettersReturnSameInstance() {
        assertSame(ServiceFactory.user(), ServiceFactory.user());
        assertSame(ServiceFactory.knowledge(), ServiceFactory.knowledge());
        assertSame(ServiceFactory.ticket(), ServiceFactory.ticket());
        assertSame(ServiceFactory.chat(), ServiceFactory.chat());
        assertSame(ServiceFactory.agent(), ServiceFactory.agent());
        assertSame(ServiceFactory.stats(), ServiceFactory.stats());
    }

    /** ServiceImpl 不允许持有任何 Service 类型的实例字段：依赖只能在使用时从工厂取，构造期就不可能互相 new 形成环 */
    @Test
    void implsHoldNoServiceFields() {
        List<String> bad = new ArrayList<>();
        for (Class<?> c : IMPLS) {
            for (Field f : c.getDeclaredFields()) {
                if (Modifier.isStatic(f.getModifiers())) continue;
                Class<?> t = f.getType();
                if (t.getPackageName().startsWith("com.kmu.cs.service")) bad.add(c.getSimpleName() + "." + f.getName());
            }
        }
        assertTrue(bad.isEmpty(), "以下字段在构造期依赖了其他 Service：" + bad);
    }

    /** 多线程同时首次获取，只会得到同一个实例（holder 由 JVM 类加载保证线程安全） */
    @Test
    void concurrentFirstAccessIsSingleton() throws Exception {
        ExecutorService pool = Executors.newFixedThreadPool(16);
        CountDownLatch start = new CountDownLatch(1);
        ConcurrentHashMap<Integer, Boolean> ids = new ConcurrentHashMap<>();
        for (int i = 0; i < 64; i++) {
            pool.submit(() -> {
                start.await();
                ids.put(System.identityHashCode(ServiceFactory.agent()), true);
                return null;
            });
        }
        start.countDown();
        pool.shutdown();
        assertTrue(pool.awaitTermination(10, TimeUnit.SECONDS));
        assertEquals(1, ids.size());
    }
}
