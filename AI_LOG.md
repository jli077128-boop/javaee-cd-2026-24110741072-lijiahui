# AI 协作记录（AI_LOG）

> 按课程《设计方案》表 9 的 L2「须声明」要求记录：时间、工具、目的、提示要点、产出摘要、采纳与修改情况。
> L1 类使用（报错解释、语法查询、措辞润色）不逐条记录，统一在 README「AI 工具使用声明」中说明。

## 使用的工具

| 工具 | 用途 |
| --- | --- |
| Hark（AI 助手，对话 + 沙箱代码执行） | 选题分析、需求拆解、架构方案比选、代码生成与重构、自动化测试脚本、部署脚本、文档初稿 |
| IntelliJ IDEA 2026.2 自带补全 | 编码时的代码补全（L1） |

## 记录

| # | 日期 | 环节 | 目的 | 提示要点 | 产出摘要 | 采纳与修改情况 |
| --- | --- | --- | --- | --- | --- | --- |
| 1 | 2026-10-20 | 选题 | 从问卷星题库中选一个适合自己的题目 | 给出候选题目，要求比较工作量、AI 集成难度、可演示性 | 推荐 DK.39A，备选 AQ.15A、BS.24B | 采纳 DK.39A；备选未用 |
| 2 | 2026-10-22 | 需求 / 原型 | 拆解角色与功能，确定界面风格 | 三种角色、对话 / 知识库 / 工单 / 转人工四大块；界面要像日常网站，不要只有表格 | 角色功能清单、7 张表初稿、极光渐变 + 玻璃拟态界面效果图 | 采纳表结构；界面风格由本人选定（极光渐变 + 毛玻璃） |
| 3 | 2026-10-22 | 架构比选 | 比较 Spring Boot + Vue 与 Servlet + JSP 两种方案 | 课程要求、部署环境、答辩讲解难度 | 两套方案对比；先做出 Spring Boot 3 + Vue 3 原型 | **未作为最终方案**：Spring Boot 3 基于 jakarta，不能跑在老师要求的 Tomcat 9；保留为对照原型，不在本仓库 |
| 4 | 2026-10-22 | 编码 | 生成传统版（Servlet + JSP + JDBC）初版 | 与原型同一套表；分层 Servlet / Service / DAO；BCrypt；WebSocket 转人工 | 纯 Servlet 版代码 | 采纳；后续被 #6 重构 |
| 5 | 2026-10-29 | 架构 | 老师要求「本质是 Java EE」：从 jakarta 改回 javax | 列出受影响的依赖与包名，目标 Tomcat 9 | 全部 import 改为 javax，依赖降到 Servlet 4.0 / JSP 2.3 / JSTL 1.2 | 采纳；本机原装 Tomcat 11 不能运行 javax 应用，改装 Tomcat 9.0.123 |
| 6 | 2026-10-29 | 架构 / 编码 | 按课堂 Struts 2 内容重构控制层 | 对照课堂示例 00–04（OGNL、参数接收三种方式、类型转换、校验）；不能用 Struts 7 | Servlet 全部改为 Action；自定义 AuthInterceptor、DateConverter、校验 XML、ModelDriven、List 批量绑定 | 采纳 Struts 6.12.0；关闭动态方法调用 `action!method`，使用通配符 + allowed-methods 白名单 |
| 7 | 2026-11-03 | 部署 | GitHub 上传 + Ubuntu 虚拟机可运行 | 一键部署脚本，国内网络 | `deploy/install-ubuntu.sh`、阿里云 Maven 镜像配置 | 采纳；虚拟机 clone 速度极慢，排查后改用 HTTP/1.1 + sparse checkout 拉取 |
| 8 | 2026-12-01 | 编码 / 规则 | 补业务规则与安全 | 工单状态流转、越权检查、输入校验、LIKE 转义；数据库密码不进仓库 | `TicketServiceImpl.checkTransition`、`checkAgentOwns`、`BaseDao` LIKE 转义、`CS_DB_*` 环境变量、`health.jsp`、`verify.sh` | 采纳；JDK 从 17 降为 11 以符合课程基线 |
| 9 | 2026-12-01 | 部署 | Docker 部署方式 | Dockerfile + compose | `Dockerfile`、`docker-compose.yml` | 采纳但**未在本机实际运行验证**，README 中已注明 |
| 10 | 2026-12-01 | 测试 | 自动化测试脚本 | 覆盖三种角色主流程、Struts 专项、WebSocket | `test-scripts/e2e_test.py`、`ui_test.py` | 采纳；用例集文档见 `docs/测试/` |
| 11 | 2026-12-02 ~ 03 | 部署 | 配对部署问题排查 | 搭档部署时 8080 占用、环境变量不生效 | DEPLOY.md 9.1、9.10 补充 | 采纳搭档反馈后由 AI 整理成文 |
| 12 | 2026-12-28 | 文档 | 按课程设计仓库规范整理 | 读取老师发的设计方案 / 考核要点，要求生成需求、架构（含 ADR）、数据库、接口、测试用例文档，并按 DAO 查询补索引 | `docs/需求`、`docs/设计`、`docs/测试`、`db/init.sql` 索引、本文件 | 采纳为初稿；需求取舍与 ADR 的理由需本人复核并在答辩中能讲清 |

## 未采纳的 AI 建议汇总

1. 以 Spring Boot 3 + Vue 3 作为最终方案（不符合 javax / Tomcat 9 要求）。
2. 使用 Struts 7（jakarta 命名空间）。
3. 只依赖大模型回答（离线无法演示、答案不可控），改为知识库优先、大模型可选。
