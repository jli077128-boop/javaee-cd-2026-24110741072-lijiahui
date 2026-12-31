# 智服 AI —— AI 智能对话客服与工单系统（Struts 2 版）

> Java EE 及高级开发课程设计 · 软件工程 24 级 2 班 · 李嘉辉（学号 24110741072）
> 部署文档：**[DEPLOY.md](DEPLOY.md)**（从零部署、验证脚本、故障排查）

## 题目信息

| 项目 | 内容 |
| --- | --- |
| 抽题编号 | **DK.39A** |
| 题目 | AI 智能对话客服与工单（对话 / 知识库 / 工单 / 转人工） |
| 题目类别 | 智能问答与 AI 集成 |
| 仓库 | 由原选题仓库 [cs-jsp](https://github.com/jli077128-boop/cs-jsp) 迁移而来，保留全部提交历史 |

## 仓库目录说明

| 目录 / 文件 | 内容 |
| --- | --- |
| [README.md](README.md) | 题目、技术栈、运行步骤、数据库初始化、目录说明、AI 工具使用声明 |
| [docs/需求/](docs/需求/) | [需求规格说明书](docs/需求/需求规格说明书.md)（边界、角色、用例、功能与非功能需求、验收标准） |
| [docs/设计/](docs/设计/) | [架构设计说明书](docs/设计/架构设计说明书.md)（分层图、模块、部署图、ADR）· [数据库设计说明书](docs/设计/数据库设计说明书.md) · [接口清单](docs/设计/接口清单.md) |
| [docs/测试/](docs/测试/) | [测试用例集](docs/测试/测试用例集.md) · [测试报告](docs/测试/测试报告.md) · [缺陷登记与回归记录](docs/测试/缺陷登记与回归记录.md) · [安全自查表](docs/测试/安全自查表.md) · 配对部署证据 |
| [docs/评审/](docs/评审/) | [第 1 轮评语回应](docs/评审/第1轮评语回应.md) · [第 2 轮评语回应](docs/评审/第2轮评语回应.md) · [第 3 轮评语回应](docs/评审/第3轮评语回应.md) · [第 4 轮评语回应](docs/评审/第4轮评语回应.md) · [查缺补漏记录](docs/评审/查缺补漏记录.md) · [架构评审记录](docs/评审/架构评审记录.md) · [整改计划](docs/评审/整改计划.md) |
| [docs/答辩/](docs/答辩/) | [演示脚本](docs/答辩/演示脚本.md) · [AI 使用说明](docs/答辩/AI使用说明.md) · [答辩 PPT](docs/答辩/答辩PPT.pptx) |
| [docs/工程总结报告.md](docs/工程总结报告.md) | 工程总结报告 |
| [DEPLOY.md](DEPLOY.md) | 部署说明（Ubuntu / Windows / Docker，常见问题） |
| [db/](db/) | `init.sql`：建库、建表、索引与演示数据（一键执行，始终为最新版本）；[`migration/`](db/migration/CHANGELOG.md)：表结构变更日志与 `V*.sql` 升级脚本 |
| [src/](src/) | `main/`：工程源码，按 Action → Service → DAO 分层；`test/`：JUnit 5 单元测试（`mvn test`，JaCoCo 覆盖率报告在 `target/site/jacoco/`） |
| [AI_LOG.md](AI_LOG.md) | AI 协作记录 |
| `deploy/`、`Dockerfile`、`docker-compose.yml` | Ubuntu 一键部署脚本、Docker 部署 |
| `test-scripts/` | 自动化测试脚本：`e2e_test.py`（HTTP + WebSocket）、`ui_test.py`（浏览器）、`perf_test.py`（并发性能）；第 3 轮评语专项 `autoclose_test.py`（超时自动关闭）、`xss_test.py`（批量导入 XSS）、`ws_reconnect_test.py`（WebSocket 断线恢复）；性能对比 `fulltext_bench.py`、`index_write_bench.py`、`framework_bench.py` |
| `.githooks/` | `commit-msg` 提交信息格式检查钩子 |
| `screenshots/` | 系统运行截图 |

### 分支与提交规范

#### 分支

| 分支 | 用途 | 从哪里拉出 | 合并到 |
| --- | --- | --- | --- |
| `main` | 可运行主干，每个节点版本在这里打标签 | — | — |
| `dev` | 日常集成分支 | `main` | 节点验收后经 PR 合入 `main` |
| `feature/功能名` | 新功能、评语整改（如 `feature/review-r1`） | `dev` | 经 Pull Request 合入 `dev` |
| `hotfix/问题名` | 紧急修复：`main` 上已发布版本出现影响演示或答辩的缺陷 | `main` | 同时合入 `main` 和 `dev` |

#### 紧急修复（hotfix）流程

适用场景：已经打了标签的版本（例如老师正在评阅的 `v0.5`）出现登录失败、页面 500、数据错误等阻断问题，而 `dev` 上还有未完成的功能不能一起发布。

1. 从 `main` 拉分支：`git checkout main && git pull && git checkout -b hotfix/ticket-assign-closed`
2. 只修这一个问题，并补一条能复现它的测试用例（e2e 或单元测试）。
3. 提交信息用 `fix(范围): 说明`，例如 `fix(ticket): 修复已关闭工单仍可分配`（是不是紧急修复由分支名 `hotfix/…` 体现，提交类型只用课程规定的六种）。
4. 本地跑 `mvn test` 与 `python3 test-scripts/e2e_test.py` 全部通过。
5. 开 PR 合入 `main`，在 `main` 上打补丁标签（如 `v0.5.1`），推送后在课程平台点「版本更新提醒」。
6. 再把 `hotfix/…` 合入 `dev`（或在 `dev` 上 `git cherry-pick`），保证下个版本不会把问题带回来，最后删除 hotfix 分支。

```mermaid
gitGraph
    commit id: "v0.5" tag: "v0.5"
    branch dev
    checkout dev
    commit id: "feat: 进行中的功能"
    checkout main
    branch hotfix/ticket-assign-closed
    commit id: "fix(ticket): 修复"
    checkout main
    merge hotfix/ticket-assign-closed tag: "v0.5.1"
    checkout dev
    merge hotfix/ticket-assign-closed
    commit id: "feat: 继续开发"
```

#### 提交信息

格式：`类型(范围): 说明`，类型只用课程《设计方案》规定的六种：`feat`、`fix`、`refactor`、`docs`、`test`、`chore`。说明要写清楚改了什么、为什么，不能只写「修改bug」「更新」「update」。

| 类型 | 用途 | 示例 |
| --- | --- | --- |
| `feat` | 新功能 | `feat(kb): 知识库搜索改用全文检索并按相关度排序` |
| `fix` | 修复缺陷 | `fix(ticket): 用户只能在已解决后确认关闭工单` |
| `docs` | 文档 | `docs(需求): 补全 UC01–UC15 流程图` |
| `refactor` | 重构，不改变功能 | `refactor(action): 抽取 JsonAction 基类` |
| `test` | 测试代码 | `test(e2e): 补充 Struts 校验专项用例` |
| `chore` | 构建、依赖、部署脚本、配置等杂项（性能优化按改动性质用 `feat` / `refactor`） | `chore(docker): Tomcat 启动参数增加时区` |

强制检查：克隆后执行一次 `git config core.hooksPath .githooks`，之后不符合格式或说明过于笼统的提交会被 `.githooks/commit-msg` 拒绝（合并、回滚提交自动放行）。

历史说明：2026-12-28 用该钩子检查全部历史提交，有 9 条在统一规范之前（2026-11-03 至 2026-12-01）使用了 `deploy:`、`config:`、`security:` 前缀或没有前缀，按现在的规范应分别写成 `chore(deploy):`、`chore(config):`、`fix(security):`、`feat:`。这些提交已推送并被平台抽样，改写历史会改变提交哈希，因此保留原样，只在这里说明。

2026-12-30 复查发现：钩子最初还放行了 `hotfix`、`build`、`perf`、`style`、`ci` 五种类型，与课程规定的六种不一致，历史上有 3 条 `build(...)`、1 条 `hotfix(...)`。当天起钩子只放行六种类型。按课程六种类型严格统计，`main`（`92f07a5`）的非合并提交规范率为 71 / 84 = 84.5 %；只看格式（含上述 5 种）为 75 / 84 = 89.3 %；`feature/gap-fill`（截至 `e340c80`）严格口径为 133 / 146 = 91.1 %。整改计划里早先写的 91.3 %（95 / 104）是按「只看格式」口径统计的，以这里的数字为准。

#### 里程碑标签

`v0.1` 需求冻结、`v0.2` 架构评审、`v0.5` 中期、`v1.0` 答辩；紧急修复用补丁号（`v0.5.1`）。

## 项目简介

“智服 AI”是一个面向电商/平台售后场景的**智能客服 + 工单系统**：用户先和 AI 客服对话（知识库匹配或可选的大模型），解决不了时**转人工**（WebSocket 实时聊天）或**提交工单**；客服在工作台接入会话、处理工单；管理员维护知识库、分配工单、查看数据看板。
项目使用经典 **Java EE 8（`javax.*`）+ Struts 2 MVC** 实现：Struts 2（Action / 拦截器 / OGNL / 标签库 / 校验 / 类型转换）+ JSP + DBCP 连接池 + JDBC/DAO + WebSocket，不使用 Spring，**不使用 Jakarta EE / Tomcat 10+**。

## 技术栈

| 技术 | 版本 |
| --- | --- |
| JavaEE 规范 | **Java EE 8**（`javax.servlet` Servlet 4.0、`javax.servlet.jsp` JSP 2.3 + EL 3.0、JSTL 1.2、`javax.websocket` 1.1），仓库中没有任何 `jakarta.*` |
| Web 容器 | **Apache Tomcat 9.0.x**（必须是 9；作者实测 9.0.123） |
| JDK | **11**（`maven.compiler.release=11`，符合课程 JDK 8/11 基线） |
| 构建 | Maven 3.8+（作者实测 3.9.16），打包为 `cs.war`，上下文路径 `/cs` |
| MVC 框架 | **Struts 2 框架，6.x 系列 6.12.0**（`struts2-core` + `struts2-json-plugin`，6.x 是最后一个 javax 版本线） |
| 数据库 / 连接池 | **MySQL 8**（实测 8.4.13）/ Apache Commons DBCP2 2.14，连接信息可由环境变量 `CS_DB_URL` / `CS_DB_USER` / `CS_DB_PASSWORD` 注入 |
| 页面 | JSP + **Struts 标签 `<s:…>`** + JSTL/EL，原生 JS fetch，ECharts 5 |
| 其他 | jBCrypt（密码加密）、Gson（JSON）、Remix Icon（图标） |

> **为什么是 Struts 6 而不是 Struts 7？** Struts 7 已改用 Jakarta EE（`jakarta.servlet`），只能跑在 Tomcat 10+；
> Struts 6.x 是最后一个基于 `javax.servlet` 的版本线，正好对应 Java EE 8 + Tomcat 9，和课堂上的 Struts 2 写法（`struts.xml`、`ActionSupport`、OGNL、`<s:>` 标签）一致。

## 核心功能

| 角色 | 功能 |
| --- | --- |
| 用户 | 注册/登录、帮助中心与知识库搜索、AI 智能对话、转人工实时聊天、提交工单（AI 自动分类与优先级）、查看工单进度、确认已解决并关闭、服务评价 |
| 客服 | 工作台（WebSocket 实时接入会话、AI 推荐回复）、一键建单、处理工单（状态流转 + 处理记录） |
| 管理员 | 数据看板（ECharts）、知识库管理（含批量新增）、工单管理（筛选、按日期查询、分配客服）、用户管理 |

**业务规则（不只是 CRUD）**：工单状态按“待处理 → 处理中 → 已解决 → 已关闭”流转；标记「已解决」必须填写处理说明；用户只能在「已解决」后确认关闭自己的工单；「已关闭」为终态，不能再变更状态或重新分配；客服只能处理分配给自己或尚未分配的工单（见 `service/impl/TicketServiceImpl.java`）。

## 本地开发启动（5 步）

1. 安装 JDK 11、Maven 3.8+、MySQL 8、**Tomcat 9**；
2. 建库：`mysql -uroot -p --default-character-set=utf8mb4 < db/init.sql`；
3. 配置数据库：设置环境变量 `CS_DB_URL`、`CS_DB_USER`、`CS_DB_PASSWORD`（或参考 `src/main/resources/dbcpconfig.properties.example` 在本地填写 `dbcpconfig.properties`，**不要提交密码**）；
4. IDEA 中配置 Tomcat 9 Local，部署 `cs-jsp:war exploded`，Application context 填 `/cs`（或 `mvn clean package` 后把 `target/cs.war` 放进 `webapps/`）；
5. 打开 <http://localhost:8080/cs/>，演示账号 `admin` / `agent01` / `user01`，密码 `123456`；健康检查 <http://localhost:8080/cs/health.jsp>。

部署方式（Linux 手动 / Ubuntu 一键脚本 / Docker Compose / **Windows 手动，第 8A 节**）与常见问题见 **[DEPLOY.md](DEPLOY.md)**；部署后打开 `/cs/health.jsp` 自检（Linux 还可执行 `bash deploy/verify.sh http://<IP>:8080/cs`）。

## 配对部署验证

> 课程实验六~八要求：本项目由搭档按 DEPLOY.md 独立部署。

- 本项目已由 **刘志翎**（GitHub [gushi396](https://github.com/gushi396)，学号 24110741114）于 **2026-12-03** 在 **Windows 11 + Eclipse Temurin JDK 11.0.33.1 + Maven 3.9.16 + Tomcat 9.0.124 + MySQL 8.0.46（3306）** 中按 DEPLOY.md 第 8A 节（Windows 手动）独立部署，结果：**成功**。
- 验证：`mvn -B clean package` BUILD SUCCESS；`db/init.sql` 建出 7 张表、10 个用户；`/cs/health.jsp` 返回 `status=UP`、`servletApi=4.0`；`user01 / 123456` 登录进入帮助中心。
- 部署中遇到的问题：① 8080 已被搭档自己的项目占用（DEPLOY.md 9.1），处理为在同一个 Tomcat 中追加 `/cs` 上下文；② 仓库 `dbcpconfig.properties` 密码为空，未注入 `CS_DB_*` 时 health 为 DOWN（9.2），因复用已运行的 Tomcat 无法追加环境变量，改用本地 properties 回退后恢复 UP。
- 部署记录：搭档实验六报告（[class-score-system/reports](https://github.com/gushi396/class-score-system/tree/main/reports) 中的 `24110741114刘志翎JavaEE实验6.docx`）。
- 证据截图：[health.jsp UP](docs/测试/配对部署/partner-health-up.png) · [user01 登录后首页](docs/测试/配对部署/partner-user01-login.png)
- 搭档反馈：DEPLOY.md 可复现性评分 5/5；建议补充“同一 Tomcat 追加第二个上下文”的并存部署方式，并说明“复用已运行的 Tomcat 时环境变量不会生效”；health.jsp 在公网部署时应限制访问。前两条已补进 DEPLOY.md 9.1，第三条见 DEPLOY.md 9.10。

我部署搭档项目的记录：搭档项目 <https://github.com/gushi396/class-score-system>（HEAD 46adfb0），在 Windows 11 + JDK 11.0.33 + Tomcat 9.0.123 + MySQL 8.4.13 上从 `git clone` 按其 DEPLOY.md 部署：打包、部署、curl 验证通过；演示账号登录失败的原因与文档建议已提交 [Issue #1](https://github.com/gushi396/class-score-system/issues/1)（详见实验六报告）。搭档已在 4e50eb3 / b1103e7 中恢复 `BCrypt.checkpw`。


---

## 一、架构：Struts 2 MVC

```
浏览器 ──► EncodingFilter（UTF-8）──► StrutsPrepareAndExecuteFilter（核心过滤器，/*）
                                        │   *.action → 找 struts.xml 中的 package/namespace/action
                                        │   /ws/.* 、/static/.* → excludePattern 排除，直接交给 Tomcat（WebSocket、CSS/JS）
                                        ▼
                     拦截器栈：AuthInterceptor（登录 + 角色） → defaultStack
                     （servletConfig、modelDriven、params、conversionError、validation、workflow、exception ...）
                                        ▼
                     Action（extends ActionSupport，action/ 包）── 调用 ── Service ── DAO ── DBCP 连接池 ── MySQL
                                        ▼
                     Result：dispatcher → /WEB-INF/jsp/**.jsp（OGNL + <s:> 标签）
                             redirect / redirectAction（PRG 防重复提交）
                             json（struts2-json-plugin，Ajax 接口）
```

- **Controller**：原来的 16 个 Servlet 全部换成了 `com.kmu.cs.action` 包下的 Action（不再有任何 `@WebServlet`）。
- **Model**：`service/`、`dao/`、`entity/` 三层保持不变。
- **View**：JSP 仍放在 `WEB-INF/jsp` 下，只能经 Action 转发访问；样式（极光渐变 + 玻璃拟态）完全不变。
- **WebSocket 转人工**（`websocket/ChatEndpoint`，`/ws/chat`）不经过 Struts，被 `struts.action.excludePattern` 排除。
- **请求后缀**：`struts.action.extension=action`，所有地址形如 `/cs/user/home.action`。

### struts.xml 包结构（`src/main/resources/struts.xml`，DTD 6.0）

| package | namespace | 拦截器栈 | 说明 |
| --- | --- | --- | --- |
| `cs-default`（abstract） | — | 定义 `auth`（登录 / 角色）、`csrf`（来源校验）、`formToken`（防重复提交）拦截器和 `publicStack / loginStack / userStack / agentStack / adminStack`，每个栈最前面是 `csrf` | 继承 `json-default`；全局结果 `login / forbidden / notfound / input / error`；全局异常映射 `java.lang.Exception → error` |
| `public` | `/` | publicStack（csrf + defaultStack）；`register` 另加 `formToken` | `login`、`logout`（只接受 POST）、`registerForm`、`register` |
| `user` | `/user` | userStack（role=USER）；`ticketSave` 另加 `formToken` | `home`、`chat`、`kb`、`kbDetail`、`tickets`、`ticketNew`、`ticketSave` |
| `ticket` | `/ticket` | loginStack（role=ANY） | `detail`、`update`（三种角色共用的工单详情） |
| `agent` | `/agent` | agentStack（role=AGENT） | `workbench`、`tickets` |
| `admin` | `/admin` | adminStack（role=ADMIN） | `dashboard`、`tickets`、`ticketAssign`、`users`、`user_*`、`kb`、`kb_*`、`kbBatchForm`、`kbBatch` |
| `api-chat` / `api-agent` / `api-admin` | `/api/chat` 等 | 对应角色栈 | 通配符 `*` + `method="{1}"` + `<allowed-methods>`，`<result type="json">` |

- **严格方法调用（SMI）**：关闭了动态方法调用（`action!method`），改用通配符 `user_*`、`kb_*`、`*` + `<allowed-methods>` 白名单，例如 `/admin/user_reset.action` 调用 `AdminUserAction.reset()`。
- **结果类型**：页面用默认 `dispatcher`；表单提交成功后用 `redirectAction` / `redirect`（例如 `${target}`、`${newId}` 这类 OGNL 参数）；Ajax 用 `json`（`root=result`，输出 `{code,msg,data}`）。

---

## 二、运行步骤（Windows + Tomcat 9 + MySQL 8）

> ⚠️ **必须用 Tomcat 9.0.x**。Tomcat 10/10.1/11 改成了 `jakarta.*` 包名，无法运行 `javax.*` 应用（会出现 404、`ClassNotFoundException: javax.servlet.Filter` 等）。

### 1. 准备环境
1. **JDK 11**：`java -version` 显示 11.x（课程基线 JDK 8/11，本项目按 release 11 编译）。
2. **MySQL 8**：确保服务已启动（`services.msc` → `MySQL80` 正在运行）。
3. **Tomcat 9**：<https://tomcat.apache.org/download-90.cgi> 下载 Core 的 `64-bit Windows zip`，解压到没有中文和空格的目录，例如 `D:\dev\apache-tomcat-9.0.x`。

### 2. 建库：执行 `db/init.sql`
脚本会 `CREATE DATABASE cs_db`、建 7 张表并插入演示数据（Navicat / IDEA Database / 命令行任选）：
```bat
mysql -uroot -p --default-character-set=utf8mb4 < db\init.sql
```

### 3. 配置数据库连接（推荐环境变量 `CS_DB_URL` / `CS_DB_USER` / `CS_DB_PASSWORD`，优先级高于下面的文件）
```properties
driverClassName=com.mysql.cj.jdbc.Driver
url=jdbc:mysql://localhost:3306/cs_db?useSSL=false&serverTimezone=Asia/Shanghai&allowPublicKeyRetrieval=true&characterEncoding=utf8
username=root
password=              # 仓库中留空；用环境变量 CS_DB_PASSWORD，或只在本地填写、不要提交
initialSize=5
maxTotal=20
maxIdle=10
minIdle=2
maxWaitMillis=10000
```
`util/DBUtil` 用 `BasicDataSourceFactory.createDataSource(props)` 读取它创建 DBCP2 连接池（与课堂 `02_strutsRegist` / `04_strutsConversion` 的 `dbcpconfig.properties` 写法相同）。**改完需要重新部署**。

### 4. 部署运行
- **IDEA**：`File → Open` 选仓库目录 `javaee-cd-2026-24110741072-lijiahui`（Maven 项目）→ `Run → Edit Configurations → + → Tomcat Server → Local`，Tomcat Home 选 **Tomcat 9**；Deployment 添加 `cs-jsp:war exploded`，`Application context` 填 **`/cs`**。
- **命令行**：
  ```bat
  cd javaee-cd-2026-24110741072-lijiahui
  mvn clean package
  copy target\cs.war D:\dev\apache-tomcat-9.0.x\webapps\
  D:\dev\apache-tomcat-9.0.x\bin\startup.bat
  ```
  数据库账号密码推荐写在 Tomcat 的 `bin\setenv.bat`（`set "CS_DB_PASSWORD=..."`，整行加引号），完整步骤和常见问题见 [DEPLOY.md 第 8A 节](DEPLOY.md)。
- 浏览器打开 **<http://localhost:8080/cs/>** → 自动跳到 `login.action`。登录页底部有三个演示账号按钮。

### 5. 导入 MyEclipse（与课堂项目同一个 IDE）
- **推荐**：`File → Import → Maven → Existing Maven Projects` 选仓库目录 `javaee-cd-2026-24110741072-lijiahui`，MyEclipse 会按 `pom.xml` 自动下载 Struts 等依赖，`src/main/webapp` 就是课堂项目里的 **WebRoot**；然后在 Servers 视图里添加 **Tomcat 9**，`Add Deployment` 部署本项目，Context root 填 `cs`。
- **不用 Maven 时**（和课堂项目一样的结构）：新建 Web Project（Java EE 8 / Servlet 4.0），把 `src/main/java` 和 `src/main/resources` 的内容都复制到 `src`，把 `src/main/webapp` 的内容复制到 `WebRoot`；执行一次 `mvn dependency:copy-dependencies -DincludeScope=runtime` 后，把 `target/dependency/*.jar` 放进 `WebRoot/WEB-INF/lib`（`struts2-core-6.12.0`、`ognl`、`commons-dbcp2`、`commons-pool2`、`mysql-connector-j`、`jstl` 等）。
- 两种方式都**不要**选 Tomcat 10/11 或 Jakarta EE 9+ 的项目类型。

### 6. 部署到 Ubuntu 虚拟机（一键脚本）
适用于 Ubuntu 22.04 / 24.04（VMware / VirtualBox 都行，虚拟机要能上网）。在虚拟机终端里执行：

```bash
sudo apt update && sudo apt install -y git
git clone https://github.com/jli077128-boop/javaee-cd-2026-24110741072-lijiahui.git
cd javaee-cd-2026-24110741072-lijiahui
sudo bash deploy/install-ubuntu.sh
```

脚本会自动：安装 OpenJDK 11、Maven、MySQL 8 → 创建数据库账号 `cs`（密码可用 `CS_DB_PASSWORD` 环境变量指定，默认 123456） 并导入 `db/init.sql` → 下载 Tomcat 9 到 `/opt/tomcat9` 并注册成 `tomcat9` 系统服务 → 用阿里云镜像 `mvn package` → 部署为 `/cs` 并启动。

- 结束时会打印访问地址，例如 `http://192.168.x.x:8080/cs/`，在虚拟机里或宿主机浏览器都能打开（VMware 用 NAT 或桥接网络均可）。
- 改了代码后：`git pull && sudo bash deploy/install-ubuntu.sh` 重新部署（数据保留）；加 `--reset-db` 会重置为演示数据。
- 日志：`sudo tail -f /opt/tomcat9/logs/catalina.out`；重启：`sudo systemctl restart tomcat9`。
- `git clone` 太慢时，可以在 GitHub 页面 Code → Download ZIP，拷进虚拟机解压后同样执行脚本。

### 7. Ubuntu 手动部署（逐条命令，不用脚本）
想看清每一步、或脚本中途失败时，按下面顺序在虚拟机终端执行（Ubuntu 22.04 / 24.04，Tomcat 装在 `/opt/tomcat9`）。

**① 安装 JDK 11、Maven、MySQL、Tomcat 9**
```bash
sudo apt update
sudo apt install -y openjdk-11-jdk-headless maven mysql-server git curl
java -version && mvn -v                     # Java 应为 11.x
cd /opt
sudo curl -fLO https://archive.apache.org/dist/tomcat/tomcat-9/v9.0.123/bin/apache-tomcat-9.0.123.tar.gz
sudo tar -xzf apache-tomcat-9.0.123.tar.gz && sudo mv apache-tomcat-9.0.123 tomcat9
sudo chown -R $USER /opt/tomcat9
```
> Tomcat 下载慢可换 `https://mirrors.aliyun.com/apache/tomcat/tomcat-9/` 下对应版本；不要用 apt 里的 tomcat10。

**② 获取代码并打包**
```bash
cd ~
git clone https://github.com/jli077128-boop/javaee-cd-2026-24110741072-lijiahui.git
cd javaee-cd-2026-24110741072-lijiahui
mvn -B clean package -s deploy/maven-settings.xml   # 阿里云镜像，看到 BUILD SUCCESS
ls -l target/cs.war
```

**③ 建库、建账号、导入演示数据**
```bash
sudo mysql <<'SQL'
CREATE DATABASE IF NOT EXISTS cs_db DEFAULT CHARACTER SET utf8mb4 COLLATE utf8mb4_general_ci;
CREATE USER IF NOT EXISTS 'cs'@'localhost' IDENTIFIED BY '换成你的密码';
GRANT ALL PRIVILEGES ON cs_db.* TO 'cs'@'localhost';
FLUSH PRIVILEGES;
SQL
sudo mysql --default-character-set=utf8mb4 < db/init.sql            # 会重建 cs_db 中的 7 张表
mysql -ucs -p cs_db -e "SHOW TABLES; SELECT COUNT(*) FROM sys_user;"   # 7 张表、10 个用户
```

**④ 配置数据库连接（环境变量）**
```bash
cat > /opt/tomcat9/bin/setenv.sh <<'END'
export JAVA_OPTS="-Dfile.encoding=UTF-8 -Duser.timezone=Asia/Shanghai"
export CS_DB_URL='jdbc:mysql://127.0.0.1:3306/cs_db?useSSL=false&serverTimezone=Asia/Shanghai&allowPublicKeyRetrieval=true&characterEncoding=utf8'
export CS_DB_USER=cs
export CS_DB_PASSWORD='换成你的密码'
END
chmod 700 /opt/tomcat9/bin/setenv.sh
```

**⑤ 部署并启动**
```bash
cp target/cs.war /opt/tomcat9/webapps/cs.war
/opt/tomcat9/bin/startup.sh
tail -n 50 /opt/tomcat9/logs/catalina.out   # 出现 Deployment of web application archive [.../cs.war] has finished
sudo ufw allow 8080/tcp                      # 防火墙开着时
```

**⑥ 验证**
```bash
curl -s http://localhost:8080/cs/health.jsp      # "status": "UP"，db.status = "OK"
bash deploy/verify.sh http://localhost:8080/cs   # 7 项全部 [PASS]
hostname -I                                      # 查虚拟机 IP
```
宿主机浏览器打开 `http://<虚拟机IP>:8080/cs/`，用 `user01 / 123456` 登录。

**更新与停止**：改代码后 `git pull && mvn -B clean package -s deploy/maven-settings.xml && cp target/cs.war /opt/tomcat9/webapps/`（Tomcat 自动重新部署）；停止用 `/opt/tomcat9/bin/shutdown.sh`。端口冲突、数据库连接失败等见 [DEPLOY.md 第 9 节](DEPLOY.md)。

---

## 三、课堂知识点对照表（答辩 / 写报告用）

| 课堂案例 · 知识点 | 本项目中的文件 / 页面 | 怎么演示 |
| --- | --- | --- |
| **struts.xml 配置**（package / namespace / action / result、全局结果、全局异常映射） | `src/main/resources/struts.xml`、`web.xml`（`StrutsPrepareAndExecuteFilter` + `excludePattern`） | 打开 struts.xml 讲 `cs-default` 抽象包 → 各角色包；访问任意 `*.action` |
| **00_strutsOGNL**：值栈、OGNL、`<s:property>`、`<s:iterator>`、`<s:if>/<s:elseif>/<s:else>`、`<s:url>/<s:param>/<s:a>`、`#session`、`#parameters`、`#st`（迭代状态）、OGNL Map 常量 `#{1:'启用'}` | `user/tickets.jsp`（iterator + if + url/param + `#st.index`）、`admin/users.jsp`（`#session.loginUser.id` 判断不能禁用自己、`[1].role` 取值栈下一层）、`admin/tickets.jsp`（嵌套 iterator + `#t`、`<s:date>`）、`common/user-nav.jspf` / `side-nav.jspf`（`#session.loginUser.nickname`）、`user/kb.jsp`（`#parameters.q`）、`login.jsp`（`#parameters.u.defined`）、`admin/kb-batch.jsp`（`#{1:'启用', 0:'停用'}`） | 用户登录 → 我的工单切换状态标签；知识库搜“退款”看标题里的搜索词；管理员 → 用户管理（自己那一行没有“禁用”按钮） |
| **01_strutsParams ①**：Action 属性接收参数 | `action/LoginAction.java`（`username`/`password`/`redirect` 的 setter）、`login.jsp`（`<s:form>` + `<s:textfield name="username">`） | 登录页正常登录；输错密码看 `<s:actionerror>` |
| **01_strutsParams ②**：域模型（JavaBean）接收 | `action/RegisterAction.java`（`SysUser user`）、`register.jsp`（`name="user.username"`、`user.password` …） | 注册页注册新用户，成功后 `redirectAction` 回登录页并自动填入账号 |
| **01_strutsParams ③**：`ModelDriven<T>` | `action/TicketCreateAction.java`（`implements ModelDriven<Ticket>`）、`user/ticket-new.jsp`（字段直接写 `title`、`content`、`category`、`priority`、`sessionId`） | 用户 → 提交工单（或在 AI 对话里点“生成工单”自动带出会话标题）；标题留空提交看回显 |
| **03_strutsParams**：批量参数 `List<T>`（customerBatch.jsp） | `action/AdminKbBatchAction.java`（`List<KbArticle> articles`）、`admin/kb-batch.jsp`（`articles[0].question`、`articles[1].answer` …，可“再加一行”） | 管理员 → 知识库管理 → **批量新增**，填两三行一起保存；某行缺答案时看“第 N 行”错误提示 |
| **02_strutsRegist**：输入校验（`validate()` + `Action-validation.xml`）、`input` 结果、`<s:fielderror>`/`<s:actionerror>` | `resources/com/kmu/cs/action/RegisterAction-validation.xml`（requiredstring / regex / stringlength）、`RegisterAction.validate()`（两次密码一致、账号已存在）、`register.jsp`；另有 `AdminTicketAction.validateExecute()`、`AdminKbBatchAction.validate()`；错误文字在 `messages.properties` | 注册页填账号 `ab`、密码 `123`、确认 `456`、手机号 `12345` 提交 → 每个字段下方出现红色提示（表单加了 `novalidate`，浏览器不拦截，专门演示服务端校验） |
| **注解式校验**（`@Validations` / `@RequiredStringValidator` / `@StringLengthFieldValidator` / `@FieldExpressionValidator`） | `action/TicketCreateAction.java` 的 `execute()`（ModelDriven 下 fieldName 直接写 `title`）、`user/ticket-new.jsp`（`<s:fielderror>`） | 用户 → 提交工单，标题只填空格或从开发者工具改掉分类值再提交，字段下方出现提示；和注册页的 XML 写法对照 |
| **02/04 · DBCP 连接池** | `resources/dbcpconfig.properties` + `util/DBUtil.java`（`BasicDataSourceFactory.createDataSource`） | 讲配置项；改错密码重新部署会看到 500 页提示“检查 dbcpconfig.properties” |
| **04_strutsConversion**：自定义类型转换器 + 全局注册 | `converter/DateConverter.java`（`extends StrutsTypeConverter`，`yyyy-MM-dd` ⇄ `java.util.Date`）、`resources/xwork-conversion.properties`（课堂写法）与 `struts-conversion.properties`（Struts 6 推荐写法）、`AdminTicketAction.startDate/endDate`、`admin/tickets.jsp` | 管理员 → 工单管理 → 选开始 / 结束日期筛选（显示“已按提交日期筛选”）；地址栏改成 `startDate=2026/13/45` 回车 → 显示“开始日期格式不正确”（`TypeConversionException` → conversionError 拦截器 → input） |
| **拦截器**（自定义 Interceptor + 拦截器栈） | `interceptor/AuthInterceptor.java`（`extends AbstractInterceptor`，参数 `role`）、`interceptor/CsrfInterceptor.java`（写操作校验来源）、`struts.xml` 中 `publicStack/userStack/agentStack/adminStack/loginStack` | 退出后直接访问 `/cs/user/tickets.action?status=PENDING` → 跳登录页（带 `redirect`），登录后自动回到该页；用户账号访问 `/cs/admin/users.action` → **403 无权访问**页；未登录调接口返回 401 JSON |
| **Action / ActionSupport / 结果类型** | `action/BaseAction.java`（`SessionAware` + `ServletRequestAware`，flash 提示）、`action/JsonAction.java`（json 结果）、各 Action | `redirectAction` 见注册、提交工单；`redirect` 见登录、知识库操作；`json` 见 AI 对话 |
| **Ajax + json 插件** | `struts2-json-plugin`、`ChatApiAction`、`AgentApiAction`、`static/js/app.js`（fetch 以表单格式提交，参数直接注入 Action 属性） | AI 对话、转人工、客服工作台的所有请求 |

---

## 四、演示账号（密码全部是 `123456`）

| 角色 | 账号 | 说明 |
| --- | --- | --- |
| 管理员 | `admin` | 数据看板、知识库（含批量新增）、工单（含日期筛选）、用户管理 |
| 客服 | `agent01` / `agent02` | `agent03` 已禁用 |
| 用户 | `user01`（推荐） ~ `user06` | `user04` 已禁用 |

### 推荐演示流程（约 6 分钟）
> 用户和客服要分别用两个浏览器（或普通窗口 + 无痕窗口）登录，同一浏览器共用一个 Session。
1. **注册**：故意填错 → 看字段校验；再正确注册 → 自动跳回登录页并填好账号。
2. **用户 `user01`**：首页搜索“退款”→ 智能客服提问 → **转人工**；在“我的工单”切换状态标签；提交工单（ModelDriven）。
3. **客服 `agent01`**：工作台显示“WebSocket 实时连接”→ 接入会话 → 双方实时聊天 → 一键建单；用户结束会话并五星评价。
4. **管理员 `admin`**：看板 5 个 ECharts 图表 → 知识库 **批量新增** → 工单管理 **按日期筛选**（再演示非法日期）→ 用户管理。
5. **拦截器**：用 `user01` 访问 `/cs/admin/users.action` 看 403；退出后访问 `/cs/user/tickets.action` 被拦截到登录页。

---

## 五、项目结构

```
javaee-cd-2026-24110741072-lijiahui/
├── pom.xml                         Maven（war，release 11）：struts2-core / struts2-json-plugin 6.12.0、commons-dbcp2、jstl、mysql-connector-j …
├── DEPLOY.md                       从零部署指南 + 故障分支
├── Dockerfile / docker-compose.yml tomcat:9.0-jdk11 + mysql:8.4
├── deploy/                         install-ubuntu.sh（一键部署）、verify.sh（部署后验证）、maven-settings.xml（阿里云镜像）
├── db/init.sql                    建库建表 + 演示数据
├── src/main/java/com/kmu/cs/
│   ├── action/                     Struts Action（extends ActionSupport）
│   │   ├── BaseAction / JsonAction           公共父类（SessionAware、flash 提示）/ json 接口父类
│   │   ├── LoginAction / LogoutAction / RegisterAction
│   │   ├── UserHomeAction / ChatAction / ChatApiAction / KnowledgeAction / TicketAction / TicketCreateAction
│   │   ├── TicketDetailAction                工单详情（三角色共用）
│   │   ├── AgentAction / AgentApiAction
│   │   └── AdminDashboardAction / AdminTicketAction / AdminUserAction / AdminKnowledgeAction / AdminKbBatchAction
│   ├── interceptor/                          AuthInterceptor（登录 + 角色）、CsrfInterceptor（写操作校验 Origin / Referer）
│   ├── converter/DateConverter.java          自定义类型转换器
│   ├── filter/EncodingFilter.java            UTF-8（web.xml 中排在 Struts 过滤器之前）
│   ├── listener/                             AppContextListener（初始化/关闭 DBCP，启停超时关闭任务）、OnlineUserListener（在线人数）
│   ├── job/TicketAutoCloseJob.java           定时任务：「已解决」超过 72 小时未确认自动关闭
│   ├── websocket/                            ChatEndpoint（/ws/chat）、ChatHub、HttpSessionConfigurator
│   ├── service/ + impl/                      业务层（未改动）
│   ├── dao/ + impl/                          DAO（未改动）
│   ├── entity/                               实体（未改动）
│   └── util/                                 DBUtil（DBCP + ThreadLocal 事务）、JsonUtil、LlmClient、Rules、Md、LoginGuard（登录失败锁定）、OriginCheck（CSRF 来源校验）…
├── src/main/resources/
│   ├── struts.xml                            Struts 核心配置
│   ├── com/kmu/cs/action/RegisterAction-validation.xml   声明式校验
│   ├── xwork-conversion.properties / struts-conversion.properties   全局类型转换器注册
│   ├── messages.properties                   校验 / 类型转换错误提示（\uXXXX 转义，中文写在注释里）
│   ├── dbcpconfig.properties                 DBCP 连接池
│   ├── llm.properties                        大模型（可选，推荐改用环境变量 CS_LLM_*）
│   └── simplelogger.properties               日志级别
├── src/main/webapp/                          ← 对应 MyEclipse 的 WebRoot
│   ├── index.jsp                             欢迎页（按角色跳转到 *.action）
│   ├── WEB-INF/web.xml                       EncodingFilter + StrutsPrepareAndExecuteFilter、错误页、Session 超时
│   ├── META-INF/context.xml                  Session Cookie 加 SameSite=Lax
│   ├── WEB-INF/jsp/                          所有 JSP（common / user / agent / admin / error，含新增的 admin/kb-batch.jsp、error/403.jsp、error/400.jsp）
│   └── static/                               css / js / img / vendor（不经过 Struts）
├── screenshots/                              运行截图
└── test-scripts/                             自动化测试（Python，答辩不需要）
```

### 主要 URL（前缀 `/cs`）

| 角色 | 页面 | 地址 |
| --- | --- | --- |
| 公共 | 登录 / 注册 / 退出 | `/login.action`、`/registerForm.action`（提交到 `/register.action`）、`/logout.action` |
| 用户 | 帮助中心 / 知识库 / 详情 | `/user/home.action`、`/user/kb.action?cid=&q=`、`/user/kbDetail.action?id=` |
| 用户 | AI 对话 | `/user/chat.action?sid=`（接口 `/api/chat/ask.action`、`human`、`end`、`rate`、`poll`、`sessions`） |
| 用户 | 我的工单 / 提交工单 | `/user/tickets.action?status=`、`/user/ticketNew.action?sid=` → `/user/ticketSave.action` |
| 共用 | 工单详情 / 处理 | `/ticket/detail.action?id=`、`POST /ticket/update.action` |
| 客服 | 工作台 / 我的工单 | `/agent/workbench.action`（接口 `/api/agent/*.action`）、`/agent/tickets.action?tab=pool` |
| 管理员 | 看板 / 知识库 / 批量新增 | `/admin/dashboard.action`（接口 `/api/admin/stats.action`）、`/admin/kb.action`、`/admin/kb_articleSave.action` 等、`/admin/kbBatchForm.action` |
| 管理员 | 工单 / 用户 | `/admin/tickets.action?status=&q=&startDate=&endDate=`、`/admin/ticketAssign.action`、`/admin/users.action`、`/admin/user_add.action` 等 |
| 实时 | WebSocket | `ws://localhost:8080/cs/ws/chat`（不经过 Struts） |

---

## 六、可选：接入大模型

推荐用环境变量配置（任意 OpenAI 兼容接口，优先于 `llm.properties`，key 不会进入仓库）：
```bat
:: Windows（Tomcat 的 bin\setenv.bat 或系统环境变量）
set CS_LLM_BASE_URL=https://api.deepseek.com/v1
set CS_LLM_API_KEY=sk-你的key
set CS_LLM_MODEL=deepseek-chat
```
```bash
# Linux（/opt/tomcat/bin/setenv.sh）
export CS_LLM_BASE_URL=https://api.deepseek.com/v1 CS_LLM_API_KEY=sk-你的key CS_LLM_MODEL=deepseek-chat
```
可选：`CS_LLM_TIMEOUT_SECONDS`（超时，默认 10 秒）、`CS_LLM_MAX_CONCURRENT`（同时调用上限，默认 20，超出的提问直接用知识库回答，避免外部接口慢时拖垮整个系统）。
也可以直接填 `src/main/resources/llm.properties` 的 `llm.base-url` / `llm.api-key` / `llm.model`，但**不要把填了 key 的文件提交**。
都不配置时用知识库关键词匹配回答，离线也能完整演示；配置了但调用失败（超时、key 错误、同时调用数已满）也会自动退回知识库答案。

---

## 七、常见问题

| 现象 | 解决办法 |
| --- | --- |
| 部署后全部 404，日志有 `javax.servlet` 的 `ClassNotFoundException` | 用成了 Tomcat 10/11，请换 **Tomcat 9.0.x** |
| 访问 `/cs/user/home`（没有 `.action`）404 | Struts 只处理 `*.action`，请用 `/cs/user/home.action` 或直接访问 `/cs/` |
| 页面 500，提示数据库连接失败 | MySQL 没启动，或 `CS_DB_*` 环境变量 / `dbcpconfig.properties` 账号密码不对；访问 `/cs/health.jsp` 看 `db.error`，详见 DEPLOY.md 9.2 |
| 启动日志有一行 `WARN … Instead of using deprecated xwork-conversion.properties …` | 正常。项目同时保留了课堂写法 `xwork-conversion.properties` 和 Struts 6 推荐的 `struts-conversion.properties`；删掉其中一个即可消除 |
| 想看 OGNL 详细报错 | 临时把 struts.xml 中 `struts.devMode` 改成 `true`（演示 / 提交时改回 `false`） |
| 控制台中文乱码 | Tomcat VM options 加 `-Dfile.encoding=UTF-8 -Dsun.stdout.encoding=UTF-8 -Dsun.stderr.encoding=UTF-8` |
| 用户和客服登录后互相“顶号” | 同一浏览器共用 Session，请用两个浏览器或无痕窗口 |
| 登录提示「账号已临时锁定」 | 同一账号连续输错 5 次密码会锁定 15 分钟：等锁定结束，或让管理员在「用户管理」重置密码（同时解锁），或重启 Tomcat |
| 经 Nginx 反向代理后提交表单 / 发消息返回 403 | CSRF 防护要求请求的 Origin 与 Host 一致：Nginx 加 `proxy_set_header Host $host;`，或设置环境变量 `CS_ALLOWED_ORIGINS=你的域名或IP:端口` |

---

## 八、测试情况

`test-scripts/` 中是自动化测试（Python 3 + `requests`、`websocket-client`、`playwright`；`ui_test.py` 默认使用 `/usr/bin/chromium`，可用环境变量 `CHROMIUM` 指定）：

- `e2e_test.py`：225 项 HTTP + WebSocket 测试（2026-12-30 全新建库实测 225 / 225；另有 `mvn test` 单元测试 91 项（14 个测试类，Service 用手写假 DAO，不连数据库），91 / 91 通过，单元行覆盖 31.8 %；JaCoCo 单元 + e2e 合并行覆盖 92.3 %、分支 75.9 %；Docker Compose 部署 2026-12-30 本人实测通过） —— 原有业务全流程（三种角色、AI 问答、工单流转、转人工实时聊天、知识库 / 用户 / 工单管理），以及 Struts 专项：拦截器登录跳转与回跳、403 forbidden、注册字段校验、DateConverter 合法 / 非法日期、`List<KbArticle>` 批量保存与校验、ModelDriven 回显与防篡改、注解式校验、OGNL 页面、json 结果、excludePattern；安全专项（CSRF 来源校验、WebSocket 跨站劫持、登录失败锁定）；异常分支专项（工单分配 / 状态 / 备注的拒绝路径、会话越权、账号与知识库校验）。
- `ui_test.py`：25 项真实浏览器测试并截图（`screenshots/01~21`）。
- 第 3 轮评语专项（2026-12-30 全部通过）：`autoclose_test.py` 已解决超时自动关闭 6 项（需设 `CS_TICKET_AUTO_CLOSE_INTERVAL_SECONDS=3`）、`xss_test.py` 批量导入 XSS 12 项、`ws_reconnect_test.py` WebSocket 断线恢复 6 项；性能对比脚本 `index_write_bench.py`、`framework_bench.py`，结果见测试报告 5.1.1、5.4。

运行方法：`python3 test-scripts/e2e_test.py http://localhost:8080/cs`（需先部署好应用并导入演示数据）。

最近一次部署验证（2026-12-03，**Windows 11 + JDK 11.0.33 + Tomcat 9.0.123 + MySQL 8.4.13**，命令行 `startup.bat` 启动，非 IDE）：`/cs/health.jsp` 返回 `UP`（7 张表、10 个用户），数据库连接由 `CS_DB_*` 环境变量注入；故障演练中故意把数据库密码改错，health.jsp 返回 `DOWN` 并给出 `Access denied` 根因，改回后恢复 `UP`。

---

## AI 工具使用声明

本项目使用了 AI 工具，按课程 AI 使用分级规范声明如下：

- **使用的工具**：Hark（AI 助手，用于需求拆解、方案比选、代码生成与重构、测试与部署脚本、文档初稿）；IntelliJ IDEA 自带代码补全。
- **L1 自由使用**：报错解释、API 查询、注释与文档润色，未逐条记录。
- **L2 须声明**：架构比选、数据库设计、核心业务规则、重构方案、文档初稿等，逐条记录在 [AI_LOG.md](AI_LOG.md)，包括未采纳的建议及原因。
- 所有 AI 产出均经本人在本机（Windows 11 + JDK 11 + Tomcat 9 + MySQL 8）运行验证后提交；需求取舍与架构决策由本人确认，并能在答辩中说明。

