package com.kmu.cs.service;

import com.kmu.cs.service.impl.AgentServiceImpl;
import com.kmu.cs.service.impl.ChatServiceImpl;
import com.kmu.cs.service.impl.KnowledgeServiceImpl;
import com.kmu.cs.service.impl.StatsServiceImpl;
import com.kmu.cs.service.impl.TicketServiceImpl;
import com.kmu.cs.service.impl.UserServiceImpl;

/**
 * Service 工厂，代替 Spring 的依赖注入：所有 Action/Servlet 共享同一套无状态的 Service 单例。
 *
 * <p>第 2 轮评语整改（见 docs/评审/第2轮评语回应.md）：
 * <ul>
 *   <li>改为“按需初始化持有者”（Initialization-on-demand holder）：每个 Service 放在自己的静态内部类里，
 *       第一次调用 getter 时才由 JVM 加载并创建，类加载本身保证线程安全，且不同 Service 的初始化互不牵连，
 *       不再依赖本类静态字段的声明顺序。</li>
 *   <li>Service 之间的依赖一律在<b>使用时</b>通过本工厂获取（如 ChatServiceImpl 调 {@link #knowledge()}），
 *       构造器里不再 new 其他 ServiceImpl，因此不会出现重复实例，也不可能形成构造期循环依赖。</li>
 *   <li>不使用 {@code @PostConstruct}：它只对 Servlet 容器 / Spring 等容器托管的对象生效，
 *       这里的 Service 是普通 Java 对象，由本工厂 new 出来，容器不会回调该注解。</li>
 * </ul>
 * 约束由单元测试 ServiceFactoryTest 守护：单例一致、ServiceImpl 不持有其他 Service 类型的字段。
 */
public final class ServiceFactory {
    private ServiceFactory() {
    }

    private static final class UserHolder { static final UserService I = new UserServiceImpl(); }
    private static final class KnowledgeHolder { static final KnowledgeService I = new KnowledgeServiceImpl(); }
    private static final class TicketHolder { static final TicketService I = new TicketServiceImpl(); }
    private static final class ChatHolder { static final ChatService I = new ChatServiceImpl(); }
    private static final class AgentHolder { static final AgentService I = new AgentServiceImpl(); }
    private static final class StatsHolder { static final StatsService I = new StatsServiceImpl(); }

    public static UserService user() { return UserHolder.I; }
    public static KnowledgeService knowledge() { return KnowledgeHolder.I; }
    public static TicketService ticket() { return TicketHolder.I; }
    public static ChatService chat() { return ChatHolder.I; }
    public static AgentService agent() { return AgentHolder.I; }
    public static StatsService stats() { return StatsHolder.I; }
}
