# AI 协作记录（AI_LOG）

> 按课程《设计方案》表 9 的 L2「须声明」要求记录：时间、工具、目的、提示要点、产出摘要、采纳与修改情况。
> L1 类使用（报错解释、语法查询、措辞润色）不逐条记录，统一在 README「AI 工具使用声明」中说明。

## 使用的工具

| 工具 | 用途 |
| --- | --- |
| Hark（AI 助手，对话 + 沙箱代码执行） | 选题分析、需求拆解、架构方案比选、代码生成与重构、自动化测试脚本、部署脚本、文档初稿 |
| IntelliJ IDEA 2026.2 自带补全 | 编码时的代码补全（L1） |

## 记录

| # | 日期 | 工具 | 环节 | 目的 | 提示要点 | 产出摘要 | 采纳与修改情况 |
| --- | --- | --- | --- | --- | --- | --- | --- |
| 1 | 2026-10-20 | Hark | 选题 | 从问卷星题库中选一个适合自己的题目 | 给出候选题目，要求比较工作量、AI 集成难度、可演示性 | 推荐 DK.39A，备选 AQ.15A、BS.24B | 采纳 DK.39A；备选未用 |
| 2 | 2026-10-22 | Hark | 需求 / 原型 | 拆解角色与功能，确定界面风格 | 三种角色、对话 / 知识库 / 工单 / 转人工四大块；界面要像日常网站，不要只有表格 | 角色功能清单、7 张表初稿、极光渐变 + 玻璃拟态界面效果图 | 采纳表结构；界面风格由本人选定（极光渐变 + 毛玻璃） |
| 3 | 2026-10-22 | Hark | 架构比选 | 比较 Spring Boot + Vue 与 Servlet + JSP 两种方案 | 课程要求、部署环境、答辩讲解难度 | 两套方案对比；先做出 Spring Boot 3 + Vue 3 原型 | **未作为最终方案**：Spring Boot 3 基于 jakarta，不能跑在老师要求的 Tomcat 9；保留为对照原型，不在本仓库 |
| 4 | 2026-10-22 | Hark | 编码 | 生成传统版（Servlet + JSP + JDBC）初版 | 与原型同一套表；分层 Servlet / Service / DAO；BCrypt；WebSocket 转人工 | 纯 Servlet 版代码 | 采纳；后续被 #6 重构 |
| 5 | 2026-10-29 | Hark | 架构 | 老师要求「本质是 Java EE」：从 jakarta 改回 javax | 列出受影响的依赖与包名，目标 Tomcat 9 | 全部 import 改为 javax，依赖降到 Servlet 4.0 / JSP 2.3 / JSTL 1.2 | 采纳；本机原装 Tomcat 11 不能运行 javax 应用，改装 Tomcat 9.0.123 |
| 6 | 2026-10-29 | Hark | 架构 / 编码 | 按课堂 Struts 2 内容重构控制层 | 对照课堂示例 00–04（OGNL、参数接收三种方式、类型转换、校验）；不能用 Struts 7 | 16 个 Servlet + 登录 Filter 改为 17 个 Action（另有 BaseAction、JsonAction 两个基类）+ `struts.xml` + 自定义拦截器；详见下文「#6 重构详情」 | 采纳 Struts 6.12.0；本人决定关闭动态方法调用 `action!method`，改用通配符 + allowed-methods 白名单 |
| 7 | 2026-11-03 | Hark | 部署 | GitHub 上传 + Ubuntu 虚拟机可运行 | 一键部署脚本，国内网络 | `deploy/install-ubuntu.sh`、阿里云 Maven 镜像配置 | 采纳；虚拟机 clone 速度极慢，排查后改用 HTTP/1.1 + sparse checkout 拉取 |
| 8 | 2026-12-01 | Hark | 编码 / 规则 | 补业务规则与安全 | 工单状态流转、越权检查、输入校验、LIKE 转义；数据库密码不进仓库 | `TicketServiceImpl.checkTransition`、`checkAgentOwns`、`BaseDao` LIKE 转义、`CS_DB_*` 环境变量、`health.jsp`、`verify.sh` | 采纳；JDK 从 17 降为 11 以符合课程基线 |
| 9 | 2026-12-01 | Hark | 部署 | Docker 部署方式 | Dockerfile + compose | `Dockerfile`、`docker-compose.yml` | 采纳但**未在本机实际运行验证**，README 中已注明 |
| 10 | 2026-12-01 | Hark | 测试 | 自动化测试脚本 | 覆盖三种角色主流程、Struts 专项、WebSocket | `test-scripts/e2e_test.py`、`ui_test.py` | 采纳；用例集文档见 `docs/测试/` |
| 11 | 2026-12-02 ~ 03 | Hark | 部署 | 配对部署问题排查 | 搭档部署时 8080 占用、环境变量不生效 | DEPLOY.md 9.1、9.10 补充 | 采纳搭档反馈后由 AI 整理成文 |
| 12 | 2026-12-28 | Hark | 文档 | 按课程设计仓库规范整理 | 读取老师发的设计方案 / 考核要点，要求生成需求、架构（含 ADR）、数据库、接口、测试用例文档，并按 DAO 查询补索引 | `docs/需求`、`docs/设计`、`docs/测试`、`db/init.sql` 索引、本文件 | 采纳为初稿；需求取舍与 ADR 的理由需本人复核并在答辩中能讲清 |
| 13 | 2026-12-28 | Hark | 评审整改 | 按老师第 1 轮评语逐条修改 | 把评语原文逐条给 AI，要求先核对仓库现状再改，评语与实际不符的地方说明理由；所有改动要有测试或实测数据 | 需求 UC01–UC15 流程图与量化指标、架构彩色数据流图与选型对比、接口版本方案与工单接口、ENUM + FULLTEXT + 迁移脚本、JUnit + JaCoCo、校验专项用例、性能测试脚本、提交信息钩子与 hotfix 流程 | 采纳；工单状态没有按评语示例改成 open/processing/closed 三态，保留四态（理由见数据库设计说明书 3.2）；AI 第一版全文检索用 NATURAL LANGUAGE MODE，被 e2e 测出误命中，改为 BOOLEAN MODE（见下文验证记录 V-07） |
| 14 | 2026-12-29 | Hark | 测试 / 评审 / 答辩材料 | 补齐 v0.2、v0.3、v0.5、v1.0 节点材料 | 提供课程设计方案与评分要点，要求只用仓库中已有的实测数据和提交记录，不得编造缺陷与结果；答辩陈述与问答不由 AI 代写 | 架构评审记录、整改计划、测试报告、缺陷登记与回归记录（8 个，均可追溯到提交或验证记录）、安全自查表（14 项）、演示脚本（操作步骤）、AI 使用说明、PPT 幻灯片、工程总结（个人复盘留给本人） | 采纳；本人复核与代码一致性，工程总结第 5 节本人填写 |
| 15 | 2026-12-30 | Hark | 评审整改 / 重构 | 按老师第 2 轮评语整改，重点：ServiceFactory「循环依赖」与工单状态机图 | 先让 AI 核对仓库中 Service 之间的实际依赖再给方案；评语建议的 `@PostConstruct` 要说明是否适用；要求补单元测试守护；性能对比必须真实测量 | 依赖核对结论：工厂里没有 UserService↔TicketService 互相依赖，真正问题是 `AgentServiceImpl` 内 `new ChatServiceImpl()`、`ChatServiceImpl` 内 `new KnowledgeServiceImpl()` 绕开工厂产生重复实例，且静态字段按声明顺序初始化存在隐患。方案（见下方「#15 重构详情」）；状态机 mermaid 图；LIKE/FULLTEXT 基准脚本；TK-014 批量导入恶意输入用例 | 采纳「按需初始化持有者 + 使用时从工厂取」；**未采纳 `@PostConstruct`**（Service 不是容器托管对象，注解不会被调用）；TK-014 实测发现 D09、D10 两个真实缺陷，按 hotfix 流程修复 |
| 16 | 2026-12-30 | Hark | 查缺补漏 / 安全 / 测试 | 第 3 轮评语出来前，对照两轮评语和《考核内容及评分要点》自查仓库还缺什么 | 「根据评语再看看仓库里还有什么缺的、不完美的，帮我查缺补漏」；要求先给清单由本人选择再动手，每项单独提交，测试数据只用真实运行结果，不能改写历史提交 | 清单 A/B/C 三类（见 `docs/评审/查缺补漏记录.md`）；本人选择做 A1–A3、B5–B8：工单提交注解式校验、登录失败锁定、CSRF 来源校验 + SameSite + WebSocket Origin、拆分 3 个超长方法、e2e 异常分支专项 43 条；同步更新测试、安全、架构、需求文档 | 采纳。未采纳：Struts `token` 拦截器（改动面大，改为来源校验，见 ADR-06）、按 IP 锁定（NAT 误伤，见 ADR-07）、改写 9 条旧提交信息（会改变评语引用的提交号与标签）、改动提交时间（属伪造时序）。合并前由本人审阅 PR |
| 17 | 2026-12-30 | Hark | 复查 / 安全 / 测试 / 文档 | 把四份课程文件和两轮评语从头到尾重读，逐条对照仓库找剩余缺口 | 「记下这些差的，再根据这些看看还差什么」；之后「除开必须要我自己弄的，全弄」「慢慢来，稳定为主」 | 13 项缺口清单（查缺补漏记录第 5 节）；tokenSession 防重复提交、退出改 POST、大模型环境变量、`LlmClientTest`、200 并发与连接池对比、十倍容量分析、整改计划完成时间、必备 / 扩展与操作步数、AI_LOG 工具列、提交钩子收紧 | 采纳。AI 初版把 `tokenSession` 放在拦截器栈末尾，实测注册重复提交时先被校验拦下、提示「账号已被注册」，改为放在校验之前；第一次压测与流程图渲染同时运行占用 CPU，结果作废整组重跑；容量分析里列表分页、看板 SQL 聚合只写建议不改代码（答辩前求稳）；`v0.3` 标签不补打（避免伪造时序） |
| 18 | 2026-12-30 | Hark | 性能 / 安全 / 测试 / 文档 | 落地容量分析指出的改进，并做最终一轮回归、同步全部文档中的测试数字 | 「大模型限流、health 详情只对本机、看板改 SQL 聚合」，要求改前改后数据一致、每项单独提交；之后全新建库跑 e2e + 单元 + UI + JaCoCo 合并，只写真实数字 | 大模型同时调用限流（默认 20）与超时 10 s、`health.jsp` 外部只返回 status、看板按天 `GROUP BY`；`LlmClientTest` 限流 2 项、e2e 4 项（TC-DEP-04/05、TC-ADM-06/07）；测试报告、用例集、回归记录、README、工程总结、AI 使用说明、PPT 第 9/12 页、查缺补漏第 6 节 | 采纳。最终回归合并覆盖率比上一轮略降（行 91.4 → 91.3 %、分支 73.1 → 72.8 %），原因是新增代码的部分分支 e2e 未触发，如实记录，未为凑数字补用例；列表分页本人选择暂不做 |
| 19 | 2026-12-30 | Hark | 测试 / 重构 / 部署 / 文档 | 让 Service 能用测试替身做单元测试，并记录本人 Docker 实测 | 「每个 ServiceImpl 加接收 DAO 接口的构造器，无参构造器和 ServiceFactory 不改，用手写假 DAO 补 Ticket、Chat 单元测试（状态流转、权限、数据库异常回滚），单元行覆盖到 30 % 以上」；本人本机直接部署与 Docker Compose 实测后把结果写进文档 | 6 个 ServiceImpl 构造器 + `Tx` 事务接口；`FakeDaos`；`TicketServiceImplTest` 20、`ChatServiceImplTest` 13、`UserServiceImplTest` 7；测试报告、用例集（TC-DEP-06）、回归记录、整改计划 P1/P3、架构评审 R2/R3 跟进、查缺补漏第 7 节、README、DEPLOY、工程总结、AI 使用说明、PPT 第 9/12 页 | 采纳。只补 Ticket、Chat 时单元行覆盖不到 30 %，又加了 `UserServiceImplTest`；AI 模式提问经 `ServiceFactory` 取知识库服务，为不破坏 `ServiceFactoryTest` 约束没有注入，仍靠 e2e；Docker 由本人在 Windows 电脑实测并定位中文乱码（D12），AI 只整理结果、在沙箱复现并提交修复 |
| 20 | 2026-12-30 | Hark | 评审整改 / 功能 / 测试 / 文档 | 回应第 3 轮评语 10 条 | 「逐条核对代码，没有的功能真做，已有的补说明并给位置，没做过的如实说明不补造；第 1 条超时自动关闭真做，第 9 条 Struts 与 Servlet 对比要真实测量」（第 1、9 条的做法由本人选定） | 超时自动关闭（`TicketAutoCloseJob` + 条件更新 + 单张事务）与 8 个单元测试；`autoclose_test.py`、`xss_test.py`、`ws_reconnect_test.py`、`index_write_bench.py`、`framework_bench.py`（+ `src/test` 中的对比 Servlet）；修复 D13（重连不补拉丢消息）；需求、接口、架构（会话恢复、核心类图）、测试报告、安全自查表、AI_LOG #6、第 3 轮评语回应 | 评语中 3 处与事实不符（未用 JMeter、未写自定义校验器、类图缺失而非写错）按事实回应；D13 由新写的断线测试发现，修复前后对比写入缺陷登记；Servlet 版未入库，只能做控制层对比，局限写在测试报告 5.4；全部经 V-22 全新建库回归 |
| 21 | 2026-12-31 | Hark | 评审回应 / 文档 | 核对第 4 轮评语（`f7d21dd`） | 「仔细对照第 3 轮原文和仓库，逐条核对评语里的证据位置；不改代码，写一份回应」 | 结论：10 条正文与第 3 轮相同，新增的「证据位置」与仓库实际不符；整理评语路径与实际路径对照；`docs/评审/第4轮评语回应.md` | 采纳；本轮无代码改动，未重新回归，沿用 V-22 数字 |

## #6 重构详情：Servlet → Struts 2

改动范围（2026-10-29，纯 Servlet 版保留在本地备份，Struts 版随首次提交 30fc549 入库）：

| 改动点 | 重构前（Servlet 版） | 重构后（Struts 2 版） | 对应课堂示例 |
| --- | --- | --- | --- |
| 路由 | 16 个 `@WebServlet(urlPatterns=…)` 分散在各类上 | `struts.xml` 按角色分 5 个 package（`/`、`/user`、`/ticket`、`/agent`、`/admin`）+ 3 个 JSON package，`*.action` 扩展名 | 00_struts 入门 |
| 参数接收 | `req.getParameter("username")` 手工取值、手工转类型 | 三种方式都用到：Action 属性（`LoginAction`）、域模型 `user.xxx`（`RegisterAction`）、`ModelDriven<Ticket>`（`TicketCreateAction`）；批量 `List<KbArticle>`（`AdminKbBatchAction`） | 01_strutsParams |
| 登录与权限 | `LoginFilter` 用 `path.startsWith("/admin/")` 判断角色 | `AuthInterceptor` + 拦截器栈 `loginStack / userStack / agentStack / adminStack`，角色写在 `struts.xml` 参数里 | 拦截器 |
| 类型转换 | 手写 `LocalDate.parse` + try/catch | 全局 `DateConverter`（`struts-conversion.properties`），失败消息 `invalid.fieldvalue.*` | 02 类型转换 |
| 输入校验 | 在 Servlet 里 if/else 判断 | `RegisterAction-validation.xml`（requiredstring / regex / stringlength）+ `validate()`、`validateExecute()` | 03 校验 |
| 页面跳转 | `req.getRequestDispatcher(...).forward` / `resp.sendRedirect` | `<result>`、`type="redirect"` + OGNL `${target}`、`redirectAction`（PRG） | 04 结果类型 |
| 页面取值 | `request.setAttribute` + EL | 值栈 + Struts 标签 `<s:textfield>`、`<s:fielderror>`、`<s:iterator>`、`<s:url>`、`#parameters`、`#session` | OGNL |
| JSON 接口 | `JsonUtil.write(resp, …)` | `JsonAction` 基类 + `struts2-json-plugin`，返回结构 `{code,msg,data}` 不变 | — |
| 安全 | — | 关闭 DMI（`struts.enable.DynamicMethodInvocation=false`），通配符 Action 配 `<allowed-methods>` 白名单 | — |
| 不变的部分 | Service、DAO、entity、websocket、JSP 页面结构全部沿用，只改了控制层与 JSP 取值方式 | | |

代码示例（登录）：

重构前 `LoginServlet.doPost`：

```java
@WebServlet(name = "loginServlet", urlPatterns = "/login")
public class LoginServlet extends BaseServlet {
    @Override
    protected void doPost(HttpServletRequest req, HttpServletResponse resp) throws ServletException, IOException {
        String username = WebUtil.str(req, "username");
        String password = req.getParameter("password");
        try {
            SysUser u = ServiceFactory.USER.login(username, password);
            HttpSession old = req.getSession(false);
            if (old != null) old.invalidate();
            req.getSession(true).setAttribute(WebUtil.LOGIN_USER, u);
            redirect(req, resp, WebUtil.homeOf(u.getRole()));
        } catch (BizException e) {
            req.setAttribute("error", e.getMessage());
            render(req, resp, "login");
        }
    }
}
```

重构后 `LoginAction.execute()` + `struts.xml`：

```java
public class LoginAction extends BaseAction {
    private String username;   // params 拦截器调用 setter 自动注入
    private String password;
    private String target;     // <result type="redirect">${target}</result> 通过 OGNL 读取

    @Override
    public String execute() {
        try {
            SysUser u = ServiceFactory.USER.login(trim(username), password);
            if (session instanceof SessionMap) ((SessionMap) session).invalidate(); // 防会话固定
            session.put(WebUtil.LOGIN_USER, u);
            target = WebUtil.homeOf(u.getRole());
            return SUCCESS;
        } catch (BizException e) {
            addActionError(e.getMessage());   // 页面用 <s:actionerror/> 显示
            return INPUT;
        }
    }
}
```

```xml
<action name="login" class="com.kmu.cs.action.LoginAction">
    <result name="input">/WEB-INF/jsp/login.jsp</result>
    <result name="success" type="redirect">${target}</result>
</action>
```

> 注：以上为 2026-10-29 重构时的代码；2026-12-30 起 `ServiceFactory.USER` 改为 `ServiceFactory.user()`，见 #15。

### 校验机制示例（第 2 轮评语补充）

提示词（2026-10-29，节选）：「按课堂 03 校验示例，给注册 Action 写声明式校验：账号必填且 4–20 位字母数字下划线，手机号 11 位，密码 6–32 位，两次密码一致；校验失败回到注册页并逐字段显示错误；账号是否已存在需要查库，不能写在 XML 里。」

AI 给出的方案与本项目实际采用的写法：

1. **声明式（XML）**：`src/main/resources/com/kmu/cs/action/RegisterAction-validation.xml`，用 `requiredstring`、`regex`、`stringlength`。字段名写成域模型的 `user.username`。
2. **OGNL 表达式校验**：两次密码一致原先写在 `validate()` 中，2026-12-30 按评语改为 `fieldexpression`，表达式由 OGNL 在值栈上求值：

```xml
<field name="confirm">
    <field-validator type="requiredstring" short-circuit="true">
        <param name="trim">false</param>
        <message>请再次输入密码</message>
    </field-validator>
    <field-validator type="fieldexpression">
        <param name="expression"><![CDATA[user.password == null || user.password.isEmpty() || confirm.equals(user.password)]]></param>
        <message key="register.confirm.mismatch"/>
    </field-validator>
</field>
```

3. **编程式**：需要查库的「账号已被注册」留在 `RegisterAction.validate()`；带日期区间的管理员工单筛选用 `validateExecute()`；批量新增 `AdminKbBatchAction.validate()` 按行下标 `articles[i].xxx` 加字段错误。

4. **注解式**（2026-12-30 起，`fd27241`，AI_LOG #16）：第 2 轮回应时写的是「全项目统一用 XML + `validate()`，没用注解」；之后查缺补漏按评分要点把**提交工单**改成注解式（评语举例的是 `TicketAction`，但该类只是详情页操作入口，真正接收表单的是 `TicketCreateAction`）。实际代码（`execute()` 上）：

```java
@Validations(
        requiredStrings = @RequiredStringValidator(fieldName = "title", message = "请填写问题标题"),
        stringLengthFields = {
                @StringLengthFieldValidator(fieldName = "title", maxLength = "100", message = "标题不能超过 ${maxLength} 个字"),
                @StringLengthFieldValidator(fieldName = "content", maxLength = "2000", trim = false,
                        message = "问题描述不能超过 ${maxLength} 个字")
        },
        fieldExpressions = {
                @FieldExpressionValidator(fieldName = "category",
                        expression = "category == null || category == '' || categories.contains(category)",
                        message = "问题分类不正确，请从下拉框中选择"),
                @FieldExpressionValidator(fieldName = "priority",
                        expression = "priority == null || priority == '' || priorities.containsKey(priority)",
                        message = "紧急程度不正确，请从下拉框中选择")
        })
public String execute() { … }
```

   约束写在类注释里：ModelDriven 时 fieldName 不加 `ticket.` 前缀；`input()` 打开表单不触发校验；`TicketServiceImpl.doCreate` 保留同样的检查作为兜底（Service 还会被客服建单等非表单入口调用）。对应 e2e「注解校验」7 项。

#### 自定义校验器（第 3 轮评语补充）

评语建议补 `@CustomValidator` 的实现过程与校验规则文件。**本项目没有写自定义校验器**，也就没有对应的生成记录，这里如实说明原因而不补造：

- 自定义校验器（继承 `FieldValidatorSupport`，在 `validators.xml` 注册后用 `@CustomValidator(type=…)` 或 XML `<field-validator type=…>` 引用）适合「多个 Action 重复使用的同一条规则」。本项目的字段规则都能用内置校验器表达：必填 / 长度 / 正则用 `requiredstring`、`stringlength`、`regex`，跨字段与字典检查用 `fieldexpression`（OGNL）。
- 需要查数据库的规则（账号是否已注册、分类是否存在）放在 `validate()` 与 Service 层：校验器里查库会绕过 Service 的事务与缓存，也不便单元测试。
- 校验规则文件实际只有一个：`src/main/resources/com/kmu/cs/action/RegisterAction-validation.xml`（上面第 1、2 点）；工单表单用注解（第 4 点）；其余用 `validate()`（第 3 点）。


本人在重构中的取舍：没有引入 Spring 做依赖注入（课程未讲，用 `ServiceFactory` 单例代替）；Struts 7 是 jakarta 命名空间，不符合 Tomcat 9 基线，选 6.12.0。

## #15 重构详情：ServiceFactory（2026-12-30）

| 项目 | 重构前 | 重构后 |
| --- | --- | --- |
| 工厂写法 | 6 个 `public static final` 字段，类加载时按声明顺序全部 `new` | 每个 Service 一个静态内部类持有者（Initialization-on-demand holder），`ServiceFactory.user()` 等 getter 第一次调用时才创建；JVM 类加载保证线程安全 |
| Service 之间的依赖 | `AgentServiceImpl` 字段 `new ChatServiceImpl()`、`ChatServiceImpl` 字段 `new KnowledgeServiceImpl()`：绕开工厂，各多出一个实例 | 不再持有其他 Service 字段，使用时调用 `ServiceFactory.chat()` / `knowledge()`，全局只有一个实例 |
| 循环依赖风险 | 若两个 Impl 在构造期互相 `new`，会无限递归（StackOverflowError）；若通过工厂静态字段互相引用，后声明的字段此时还是 `null` | 构造期不依赖任何 Service，从结构上排除 |
| 守护测试 | 无 | `ServiceFactoryTest`：getter 单例一致；反射断言 6 个 Impl 都没有 Service 类型的实例字段；16 线程并发首次获取只得到一个实例 |
| 调用方 | `ServiceFactory.USER.xxx()` | `ServiceFactory.user().xxx()`（69 处，机械替换） |

未采纳 `@PostConstruct`：它由 Servlet 容器（或 Spring）在**它托管的对象**创建后回调，例如 Servlet、Filter、Listener；本项目的 Service 是 `ServiceFactory` 自己 `new` 的普通对象，容器不知道它们，注解不会生效。若要用容器生命周期，正确做法是在 `ServletContextListener.contextInitialized` 中初始化，但持有者模式已能按需、线程安全地创建，不需要再引入。

验证：`mvn test` 24 / 24（新增 3 个）；全新建库后 `e2e_test.py` 148 / 148（含新增 2 条 UC04 排队人数用例）。

## AI 生成代码的验证记录

原则：AI 生成的代码不直接算完成，必须经过下表的某种验证；验证中发现的问题记录在「发现的问题」一列。

| # | 验证对象（AI_LOG 编号） | 验证方式 | 结果 | 发现的问题与处理 |
| --- | --- | --- | --- | --- |
| V-01 | 全部业务代码（#4、#6、#8） | 端到端测试 `test-scripts/e2e_test.py`：HTTP + WebSocket，覆盖三种角色主流程与异常流程、Struts 教学点、校验专项 | 2026-12-28：**146 / 146 通过**（MySQL 8.0.40 + Tomcat 9.0.98） | — |
| V-02 | 全部业务代码 | **JaCoCo 覆盖率**：Tomcat 挂 `jacocoagent` 跑 e2e，再合并单元测试 | 行覆盖率 **89.9 %**（1754 / 1951），分支 **66.5 %**，方法 **93.4 %**；明细见 `docs/测试/测试用例集.md` 9.1（2026-12-30 起第 8 节为安全与异常分支专项） | `LlmClient` 只有 32.4 %（测试环境无大模型 key），分支覆盖偏低，第二轮补异常分支单元测试 |
| V-03 | 业务规则（#8） | JUnit 5 单元测试 `src/test/java`，`mvn test` | 5 个类、21 个用例全部通过 | — |
| V-04 | 性能（#8 连接池、索引） | `test-scripts/perf_test.py`，1 / 50 / 100 并发 | 50 并发 P95 ≤ 0.6 s、错误率 0；明细见需求 6.1 | 100 并发时「我的工单」P95 3.0 s，记为已知瓶颈（连接池 20） |
| V-05 | 部署脚本（#7、#11） | 搭档在另一台电脑按 DEPLOY.md 独立部署 | 2026-12-03 成功 | 8080 端口占用、环境变量不生效两个问题，已写入 DEPLOY.md 9.1、9.10 |
| V-06 | Docker 部署（#9） | — | **未验证**，README 已注明 | 第三轮前在本机实测 |
| V-07 | 知识库全文检索（#13） | e2e「批量参数：两条问答都已入库」用例 | AI 第一版用 `NATURAL LANGUAGE MODE`，该用例失败：搜索「批量1234」误命中含「12」「24」的其他问答 | 改为 `BOOLEAN MODE` + 每个词 `+` 必须包含，重跑通过；新增 `ArticleSearchQueryTest` |
| V-08 | 数据库迁移脚本（#13） | 用 V1 版 `init.sql` 建库 → 执行 V2、V3 → 与最新 `init.sql` 逐表比对 `SHOW CREATE TABLE` | 7 张表结构完全一致 | — |
| V-09 | 文档中的流程图（#12、#13） | 用 mermaid-cli 逐个渲染，确认没有语法错误 | 需求 17 个图、架构 2 个图全部渲染成功 | — |
| V-10 | 需求文档与代码一致性（#12、#13） | 对照 `BizException` 提示文字与 Service 代码逐条核对用例描述 | — | UC10 初稿写成「建单后为待处理」，实际代码为「处理中」并多一条 AI 记录，已在提交 112e7e5 修正 |
| V-12 | ServiceFactory 重构（#15） | `ServiceFactoryTest` 3 个用例 + 全量 e2e | 24 / 24、148 / 148 通过 | 重构前代码运行该测试会因 `AgentServiceImpl.chatService`、`ChatServiceImpl.knowledge` 字段失败 |
| V-13 | 批量导入参数过滤（#15，TK-014） | 8 种恶意输入手工实测 + e2e 5 条 | 修复前 147 / 151，修复后 151 / 151 | 发现 D09（超长问题泄露数据库报错）、D10（不存在的分类可入库） |
| V-14 | 注解式校验（#16） | e2e 7 条：空格标题、超长标题 / 描述、篡改分类 / 优先级、打开表单不触发校验 | 7 / 7 通过；原有 ModelDriven 回显用例不受影响 | 首版测试假设「用别人的 sessionId 提问会新建会话」，实际系统直接拒绝（「会话不存在」），行为是对的，改的是测试预期 |
| V-15 | 登录失败锁定（#16） | `LoginGuardTest` 6 个（可控时钟模拟 15 分钟）+ e2e 4 条 | 全部通过 | 二次自查发现 3 个问题，已修复并补测试：① 内存超过 1 万条时的清理会把「未锁定但已失败几次」的记录一起清掉，攻击者用大量随机账号名刷满表就能把目标账号计数清零；② 失败次数永不过期，一个月前错 4 次、今天错 1 次就被锁；③ 账号不存在时跳过 BCrypt，响应明显更快，可据此判断账号是否存在 |
| V-16 | CSRF 防护（#16） | `OriginCheckTest` 5 个 + e2e 7 条（含 WebSocket 1008 关闭）+ `ui_test.py` 真实浏览器 25 / 25 | 全部通过，同源页面、Ajax、WebSocket 不受影响 | `ui_test.py` 第一次失败是上一轮中断的测试留下的重复数据，重新建库后通过，不是系统问题 |
| V-17 | 整体回归与覆盖率（#16） | 全新建库 e2e + `mvn test` + JaCoCo 合并；`perf_test.py` 1 / 50 / 100 并发各两轮 | e2e 214 / 214、单元 35 / 35；行 90.3 %、分支 72.4 %（769 / 1062）、方法 93.9 %；50 并发 P95 ≤ 0.91 s | 100 并发「我的工单」P95 从首测 3.0 s 变为 0.51–0.70 s，没有针对它改代码，原因未查明，D08 不关闭 |
| V-18 | 文档中的全部流程图（#12、#13、#16、#17） | mermaid-cli 11 逐个渲染需求、架构、接口清单中的全部 mermaid 代码块 | 21 / 21 渲染成功（需求 17、架构 3、接口清单 1） | V-09 时只渲染了当时的 19 个图；之后新增和修改的图到这次才补验 |
| V-19 | 防重复提交、退出 POST、大模型客户端、容量数据（#17） | 全新建库 e2e + `mvn test` + `ui_test.py` + JaCoCo；`perf_test.py` 连接池 20 / 40 各两轮、200 并发两轮 | e2e 221 / 221、单元 41 / 41、UI 25 / 25；行 91.4 %、分支 73.1 %；200 并发错误率 0 | `tokenSession` 位置问题见 #17；连接池 40 与 20 差别在波动范围内，未调整 |
| V-20 | 大模型限流、health 详情只对本机、看板按天聚合（#18） | 每项前重新执行 `db/init.sql`；`mvn package`（单元 + JaCoCo）→ Tomcat 挂 JaCoCo 代理跑 e2e → 重建库跑 `ui_test.py` → `jacococli merge`；JDK 21.0.13（`--release 11`）、MySQL 8.0.40、Tomcat 9.0.98 | e2e 225 / 225、单元 43 / 43（9 个类）、UI 25 / 25、JS / HTTP 错误 0；单元 + e2e 合并行 91.3 %（1895 / 2075）、分支 72.8 %（779 / 1070）、方法 93.9 %；单元单独行 12.2 %；看板改前改后数据逐项一致 | 第一次把 UI 也挂在同一代理下，合并为 91.8 % / 73.5 %，与以往「单元 + e2e」口径不同，又单独重跑一次 e2e 取同口径数字写入文档 |
| V-21 | Service 构造器注入与假 DAO 单元测试（#19）；Docker Compose（#9） | 沙箱：每项前重新执行 `db/init.sql`，`mvn package`（单元 + JaCoCo，不设 `CS_DB_*`）→ e2e → 重建库 `ui_test.py` → 合并覆盖率，环境同 V-20。本人 Windows 电脑：拉取 `231137b` 后 JDK 11.0.33 + Tomcat 9.0.123 + MySQL 8.4.13 直接部署；`docker compose up -d --build`、`down -v` 后重建 | 单元 83 / 83（12 个类）、e2e 225 / 225、UI 25 / 25；单元行 31.3 %（656 / 2099）；单元 + e2e 合并行 92.4 %、分支 76.2 %、方法 94.3 %；本机直接部署与 Docker 均 `health.jsp` UP，Docker 重建后中文正常 | V-06 遗留的 Docker 未验证到此关闭；首次拉 `mysql:8.4` 网络 EOF，重试成功。**本人实测发现 AI 生成的 compose 方案有缺陷**：文档要求导入加 `--default-character-set=utf8mb4`，但镜像自动执行 `init.sql` 带不了该参数，中文存成乱码（D12），本人定位并在 `init.sql` 首行加 `SET NAMES utf8mb4` 修复 |
| V-22 | 第 3 轮评语整改（#20） | 沙箱，HEAD `51e8846`：`run_regression.sh`（每项前重新执行 `db/init.sql`；单元 + JaCoCo → e2e → UI → 合并）后，再分别全新建库跑三个专项脚本（Tomcat 设 `CS_TICKET_AUTO_CLOSE_INTERVAL_SECONDS=3`）；性能对比各 3 轮取中位数；mermaid-cli 11 渲染需求、接口、架构三份文档全部图；环境同 V-20 | 单元 91 / 91（14 个类）、e2e 225 / 225、UI 25 / 25；`autoclose_test.py` 6 / 6、`xss_test.py` 12 / 12、`ws_reconnect_test.py` 6 / 6（修复 D13 前 4 / 6）；单元行 31.8 %（683 / 2147）；单元 + e2e 合并行 92.3 %、分支 75.9 %、方法 93.7 %；图 24 / 24 渲染成功 | 合并覆盖率比 V-21 略降（行 −0.1、分支 −0.3 个百分点），原因是新增定时任务在 e2e 期间不执行，已在测试报告第 4 节说明 |
| V-11 | 性能测试脚本本身（#13） | 第一次运行出现 5 % 登录失败，排查日志 | — | 原因是脚本用了初始化数据里被禁用的 user04 和被 e2e 禁用过的账号，属于脚本问题不是系统问题；脚本改为只用启用账号，并在每次压测前重建数据库 |

## 未采纳的 AI 建议汇总

1. 以 Spring Boot 3 + Vue 3 作为最终方案（不符合 javax / Tomcat 9 要求）。
2. 使用 Struts 7（jakarta 命名空间）。
3. 只依赖大模型回答（离线无法演示、答案不可控），改为知识库优先、大模型可选。
4. 按评语示例把工单状态改为 `ENUM('open','processing','closed')` 三态：会丢掉「已解决待用户确认」，改变 UC06 / UC11 的业务流程，改为保留四态的 ENUM。
5. 全文检索使用 `NATURAL LANGUAGE MODE`：中文 ngram 下召回过宽，测试发现误命中，改用 `BOOLEAN MODE`。
6. 用 `@PostConstruct` 初始化 `ServiceFactory`（评语建议）：Service 不是容器托管对象，注解不会被回调，改用按需初始化持有者（#15）。
7. CSRF 用 Struts `token` 拦截器（#16）：要改 11 个 JSP 的 23 个表单和所有 Ajax 请求，改为统一校验请求来源 + `SameSite`（ADR-06）。
8. 登录失败按 IP 锁定（#16）：校园网 NAT 共用出口 IP 会误伤，改为按账号锁定（ADR-07）。
9. 用 `git rebase` 改写 9 条早期不规范提交信息（#16）：会改变老师评语里引用的提交号、四个标签和 PR 记录，保留原样并在 README 说明。
