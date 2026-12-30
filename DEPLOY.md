# DEPLOY.md —— 智服 AI（cs-jsp）从零部署指南

> 目标：一个没有参与开发的人，照着本文能在一台新的 Linux 服务器或 Windows 电脑上把项目跑起来并验证。Windows 用户直接看 **第 8A 节**。
> 技术基线：**Java EE 8（`javax.*`）+ Struts 2.6.x + Tomcat 9 + JDK 11 + Maven 3.8+ + MySQL 8**。
> **不能用 Tomcat 10/10.1/11，也不能用 Struts 7**（它们是 `jakarta.*`，本项目会 404 / ClassNotFoundException）。

部署后的访问地址：`http://<服务器IP>:<端口>/cs/`，健康检查：`http://<服务器IP>:<端口>/cs/health.jsp`。
演示账号（密码都是 `123456`）：管理员 `admin`、客服 `agent01`、用户 `user01`。

---

## 0. 三种部署方式，选一种

| 方式 | 适合 | 入口 |
| --- | --- | --- |
| A. Linux 手动部署（Tomcat 9 + war） | 云服务器 / 虚拟机，想看清每一步 | 本文第 1–6 节 |
| B. Ubuntu 一键脚本 | Ubuntu 22.04/24.04 新机器，有 sudo | `sudo bash deploy/install-ubuntu.sh`（第 7 节） |
| C. Docker Compose | 装了 Docker 的机器 | `docker compose up -d --build`（第 8 节） |
| D. Windows 手动部署 | Windows 10/11 电脑（课堂同学最常见） | `setenv.bat` + `startup.bat`（第 8A 节） |

---

## 1. 环境前提（方式 A）

| 组件 | 版本要求 | 检查命令 | 期望输出 |
| --- | --- | --- | --- |
| JDK | **11**（8 不行：代码按 release 11 编译） | `java -version` | `openjdk version "11.x"` |
| Maven | 3.8 及以上 | `mvn -v` | `Apache Maven 3.8+`，且 `Java version: 11.x` |
| Tomcat | **9.0.x**（推荐 9.0.80 以上） | `$CATALINA_HOME/bin/version.sh` | `Server version: Apache Tomcat/9.0.x` |
| MySQL | 8.0 / 8.4 | `mysql --version` | `Ver 8.x` |
| 端口 | 8080（Tomcat）、3306（MySQL）未被占用 | `ss -lntp \| grep -E ':8080\|:3306'` | 没有输出（或只有你自己的 MySQL） |
| git、curl | 任意 | `git --version`、`curl --version` | 有版本号 |

Ubuntu 安装示例：
```bash
sudo apt update
sudo apt install -y openjdk-11-jdk-headless maven mysql-server git curl
# Tomcat 9（不要用 apt 里的 tomcat10）
cd /opt && sudo curl -fLO https://archive.apache.org/dist/tomcat/tomcat-9/v9.0.123/bin/apache-tomcat-9.0.123.tar.gz
sudo tar -xzf apache-tomcat-9.0.123.tar.gz && sudo mv apache-tomcat-9.0.123 tomcat9
```
> 下载慢可以换成 `https://mirrors.aliyun.com/apache/tomcat/tomcat-9/` 下对应版本。

## 2. 获取代码并构建

```bash
git clone https://github.com/jli077128-boop/javaee-cd-2026-24110741072-lijiahui.git
cd javaee-cd-2026-24110741072-lijiahui
mvn -B clean package                 # 国内网络慢可加：-s deploy/maven-settings.xml（阿里云镜像）
ls -l target/cs.war                  # 约 11 MB
```
看到 `BUILD SUCCESS` 和 `Building war: .../target/cs.war` 即成功。war 文件名固定为 `cs.war`（pom 里 `finalName=cs`），所以**上下文路径是 `/cs`**。

## 3. 初始化数据库

```bash
# 1) 建库 + 建应用专用账号（不要用 root 跑应用）
sudo mysql -uroot -p <<'SQL'
CREATE DATABASE IF NOT EXISTS cs_db DEFAULT CHARACTER SET utf8mb4 COLLATE utf8mb4_general_ci;
CREATE USER IF NOT EXISTS 'cs'@'localhost' IDENTIFIED BY '换成你的密码';
CREATE USER IF NOT EXISTS 'cs'@'127.0.0.1' IDENTIFIED BY '换成你的密码';
GRANT ALL PRIVILEGES ON cs_db.* TO 'cs'@'localhost';
GRANT ALL PRIVILEGES ON cs_db.* TO 'cs'@'127.0.0.1';
FLUSH PRIVILEGES;
SQL

# 2) 导入表结构 + 演示数据（会 DROP 掉 cs_db 里同名的 7 张表再重建）
mysql -uroot -p --default-character-set=utf8mb4 < db/init.sql

# 3) 检查：应有 7 张表、10 个用户
mysql -ucs -p cs_db -e "SHOW TABLES; SELECT COUNT(*) FROM sys_user;"
```

## 4. 配置数据库连接（环境变量，推荐）

应用读取顺序：**环境变量 > JVM 参数 `-Dcs.db.*` > war 内的 `dbcpconfig.properties`**。仓库里的配置文件不含密码，模板见 `src/main/resources/dbcpconfig.properties.example`。

在 Tomcat 的 `bin/setenv.sh`（没有就新建）中写：
```bash
export JAVA_HOME=/usr/lib/jvm/java-11-openjdk-amd64      # 改成你的 JDK 11 路径
export JAVA_OPTS="-Dfile.encoding=UTF-8 -Duser.timezone=Asia/Shanghai"
export CS_DB_URL='jdbc:mysql://127.0.0.1:3306/cs_db?useSSL=false&serverTimezone=Asia/Shanghai&allowPublicKeyRetrieval=true&characterEncoding=utf8'
export CS_DB_USER=cs
export CS_DB_PASSWORD='换成你的密码'
```
```bash
chmod 700 /opt/tomcat9/bin/setenv.sh      # 里面有密码，只给 Tomcat 运行用户读
```
Windows 用 `bin\setenv.bat`，写法 `set "CS_DB_PASSWORD=xxx"`。

可选：工单「已解决」超时自动关闭（接口清单 5.5），不设就用默认值：

| 环境变量 | 默认 | 说明 |
| --- | --- | --- |
| `CS_TICKET_AUTO_CLOSE_HOURS` | `72` | 「已解决」多少小时用户未确认就自动关闭；`0` 表示关闭此功能 |
| `CS_TICKET_AUTO_CLOSE_INTERVAL_SECONDS` | `600` | 多久检查一次（秒）；只有跑 `test-scripts/autoclose_test.py` 时才需要改成 `3` |

## 5. 部署并启动

```bash
cp target/cs.war /opt/tomcat9/webapps/cs.war
/opt/tomcat9/bin/startup.sh
tail -n 50 /opt/tomcat9/logs/catalina.out
```
日志里应出现这几行（版本号以实际为准）：
```
Server version name:   Apache Tomcat/9.0.x
Deploying web application archive [/opt/tomcat9/webapps/cs.war]
[智服 AI] 数据库配置来源：dbcpconfig.properties + 覆盖(CS_DB_URL, CS_DB_USER, CS_DB_PASSWORD) ...
Deployment of web application archive [/opt/tomcat9/webapps/cs.war] has finished in [xxxx] ms
Server startup in [xxxx] milliseconds
```
云服务器还要在**安全组 / 防火墙放行 8080**：`sudo ufw allow 8080/tcp`，并在云控制台的安全组里添加入方向 TCP 8080。

## 6. 验证

```bash
curl -s http://localhost:8080/cs/health.jsp         # 应返回 "status": "UP"，db.status = "OK"
bash deploy/verify.sh http://localhost:8080/cs      # 7 项检查全部 [PASS]，退出码 0
```
然后用**另一台电脑或手机**浏览器打开 `http://<服务器公网IP>:8080/cs/`，用 `user01 / 123456` 登录 → 提交工单 → 换 `agent01` 登录处理 → `user01` 看到状态变化。

`verify.sh` 检查项：health.jsp=UP、数据库连通、登录页 200、静态资源 200、未登录访问被 302 拦截、演示账号能登录、登录后首页 200。

---

## 7. 方式 B：Ubuntu 一键脚本

```bash
git clone https://github.com/jli077128-boop/javaee-cd-2026-24110741072-lijiahui.git && cd javaee-cd-2026-24110741072-lijiahui
sudo CS_DB_PASSWORD='换成你的密码' bash deploy/install-ubuntu.sh            # 首次部署
sudo bash deploy/install-ubuntu.sh --reset-db                                # 同时重置演示数据
bash deploy/verify.sh http://localhost:8080/cs
```
脚本安装 OpenJDK 11、Maven、MySQL、Tomcat 9（`/opt/tomcat9`，systemd 服务 `tomcat9`），数据库账号通过 systemd `Environment=CS_DB_*` 注入。
日志 `sudo tail -f /opt/tomcat9/logs/catalina.out`，重启 `sudo systemctl restart tomcat9`。

## 8. 方式 C：Docker Compose

```bash
git clone https://github.com/jli077128-boop/javaee-cd-2026-24110741072-lijiahui.git && cd javaee-cd-2026-24110741072-lijiahui
printf 'MYSQL_ROOT_PASSWORD=换一个\nCS_DB_PASSWORD=换一个\n' > .env
docker compose up -d --build        # db: mysql:8.4（首次自动执行 db/init.sql）；app: tomcat:9.0-jdk11
docker compose logs -f app          # 看到 Server startup in ... 即可
bash deploy/verify.sh http://localhost:8080/cs
```
- 8080 被占用：`APP_PORT=8090 docker compose up -d`，访问 `http://<IP>:8090/cs/`。
- 重置数据：`docker compose down -v`（会删除数据卷）后重新 `up`。
- 实测（2026-12-30，作者 Windows 电脑）：`docker compose up -d --build` 首次构建约 9 分钟（拉镜像 + Maven 下载依赖），`cs-mysql` healthy 后 `cs-app` 启动；用 8090 端口访问正常，`health.jsp` 为 UP；`docker compose down -v` 后重新 `up -d` 会重新执行 `db/init.sql`。首次实测发现数据库中文乱码（D12：镜像自动执行脚本时客户端按 latin1），`init.sql` 首行已加 `SET NAMES utf8mb4;`；**以前用旧脚本建过库的，执行 `docker compose down -v` 清掉数据卷再 `up -d`**。
- 首次拉取 `mysql:8.4` 若报 `failed to resolve reference ... EOF`，是访问 Docker Hub 的网络问题，重试或配置镜像加速后再执行。
- 通过映射端口访问 `health.jsp` 只返回 `status`（请求来自 Docker 网桥，不算本机，属预期）；排查时看 `docker compose logs app`。

## 8A. 方式 D：Windows 10/11 手动部署

> 作者在 **Windows 11 + Eclipse Temurin JDK 11.0.33 + Maven 3.9.16 + Tomcat 9.0.123 + MySQL 8.4.13（端口 3307）** 上按本节实测通过（2026-12-03）。下面路径以 `D:\apache-tomcat-9.0.123` 为例，换成你自己的；**路径里不要有中文和空格**。
> 以下命令都在 **cmd**（命令提示符）里执行，不是 PowerShell。

**1）检查环境**
```bat
java -version
mvn -v
mysql --version
D:\apache-tomcat-9.0.123\bin\version.bat
```
期望：`11.x`、`Apache Maven 3.8+`（其中 `Java version: 11.x`）、`Ver 8.x`、`Apache Tomcat/9.0.x`。
`mysql` 不是内部命令时，用完整路径，例如 `"C:\Program Files\MySQL\MySQL Server 8.4\bin\mysql.exe"`。

**2）获取代码并打包**
```bat
git clone https://github.com/jli077128-boop/javaee-cd-2026-24110741072-lijiahui.git
cd javaee-cd-2026-24110741072-lijiahui
mvn -B clean package -s deploy\maven-settings.xml
dir target\cs.war
```
期望：`BUILD SUCCESS`，`target\cs.war` 存在（约 11 MB）。

**3）建库建账号、导入数据**：SQL 与第 3 节相同。MySQL 不在 3306 时加 `-P 端口`：
```bat
mysql -uroot -p -P 3306 --default-character-set=utf8mb4 < db\init.sql
mysql -ucs -p -P 3306 cs_db -e "SELECT COUNT(*) FROM sys_user;"
```
期望：最后一条输出 `10`。

**4）写 `bin\setenv.bat`**（Tomcat 的 `catalina.bat` 启动时会自动调用它；没有就新建）：
```bat
notepad D:\apache-tomcat-9.0.123\bin\setenv.bat
```
内容（端口、密码换成你自己的）：
```bat
set "CS_DB_URL=jdbc:mysql://localhost:3306/cs_db?useSSL=false&serverTimezone=Asia/Shanghai&allowPublicKeyRetrieval=true&characterEncoding=utf8"
set "CS_DB_USER=cs"
set "CS_DB_PASSWORD=换成你的密码"
set "JAVA_OPTS=%JAVA_OPTS% -Dfile.encoding=UTF-8 -Duser.timezone=Asia/Shanghai"
```
- **每行都必须写成 `set "名=值"`（引号包住整个 名=值）**：URL 里的 `&` 在 cmd 中是命令分隔符，不加引号会被截断。
- 每个 `set` 单独一行，保存时编码选 ANSI 或 UTF-8 均可（内容只有英文）。

**5）部署并启动**
```bat
set "CATALINA_HOME=D:\apache-tomcat-9.0.123"
copy target\cs.war %CATALINA_HOME%\webapps\
%CATALINA_HOME%\bin\startup.bat
```
- 第一行必须**单独执行**后再执行后面的命令（原因见 9.9）。
- 会弹出一个 Tomcat 窗口，看到 `Server startup in [xxxx] milliseconds` 即启动完成；不要关这个窗口。

**6）验证**（Windows 自带 `curl.exe`）
```bat
curl.exe -s http://localhost:8080/cs/health.jsp
```
期望：`"status": "UP"`，`db.status` 为 `OK`，`tables` 为 7，`users` 为 10，`configSource` 为 `dbcpconfig.properties + 覆盖(CS_DB_URL, CS_DB_USER, CS_DB_PASSWORD)`。
然后浏览器打开 `http://localhost:8080/cs/`，用 `user01 / 123456` 登录。`deploy/verify.sh` 是 bash 脚本，Windows 下可在 Git Bash 中运行，或只用上面的 health.jsp 加浏览器验证。

**7）改配置后重启**（shutdown 与 startup 分两行执行）
```bat
set "CATALINA_HOME=D:\apache-tomcat-9.0.123"
%CATALINA_HOME%\bin\shutdown.bat
%CATALINA_HOME%\bin\startup.bat
```

---

## 9. 常见问题（故障分支）

### 9.1 端口冲突
现象：`startup.sh` 后访问不到，`catalina.out` 有 `java.net.BindException: Address already in use` 或 `Failed to initialize connector [Connector[HTTP/1.1-8080]]`。
排查：`ss -lntp | grep 8080`（Windows：`netstat -ano | findstr :8080`，再用 `tasklist | findstr <PID>` 看是哪个程序）找出占用进程。
解决：停掉占用进程；或改 `conf/server.xml` 中 `<Connector port="8080"` 为 8081，**同时**把 `<Server port="8005"` 改为 8006（同机跑两个 Tomcat 时两个端口都要不同），访问地址相应改端口。
另一种做法（搭档配对部署时采用）：**不另起 Tomcat**，把 `cs.war` 复制到已在运行的那个 Tomcat 9 的 `webapps\`，作为第二个上下文 `/cs` 与原项目并存（两个 war 名不同即可）。注意：这样做时该 Tomcat 进程的环境变量在启动时就已固定，**新写的 `setenv.bat` / `CS_DB_*` 不会生效**，必须重启这个 Tomcat，或临时改用 `WEB-INF/classes/dbcpconfig.properties` 回退（仅本机，不要提交密码）；用 `health.jsp` 的 `db.configSource` 确认实际生效的是哪一种。

### 9.2 数据库连接失败
现象：`health.jsp` 返回 503 / `"status": "DOWN"`，或页面 500“数据库连接失败”；日志有 `Access denied for user`、`Communications link failure`、`Unknown database 'cs_db'`。
排查顺序：
1. MySQL 是否启动：`systemctl status mysql`、`mysql -ucs -p -h127.0.0.1 cs_db -e "select 1"`；
2. `catalina.out` 中“数据库配置来源”一行：是否显示 `覆盖(CS_DB_URL, CS_DB_USER, CS_DB_PASSWORD)`，没有说明 `setenv.sh` 没生效（文件名、路径、是否 `export`）；
3. `Access denied` → 账号密码或授权主机不对（`'cs'@'localhost'` 与 `'cs'@'127.0.0.1'` 是两个账号）；
4. `Unknown database` → 没执行 `db/init.sql`；
5. `Public Key Retrieval is not allowed` → URL 缺 `allowPublicKeyRetrieval=true`。
改完环境变量必须**重启 Tomcat**（Linux：`shutdown.sh && startup.sh`；Windows：见 8A 第 7 步）。Windows 上检查的是 `bin\setenv.bat` 是否每行都是 `set "名=值"`。

### 9.3 Tomcat 版本不对
现象：部署后所有页面 404，日志有 `java.lang.ClassNotFoundException: javax.servlet.Filter` 或 `StrutsPrepareAndExecuteFilter` 无法加载。
原因：用了 Tomcat 10/10.1/11（`jakarta.servlet`）。`$CATALINA_HOME/bin/version.sh` 确认。
解决：换 Tomcat 9.0.x。**不要**按某些 AI/搜索结果的建议把代码改成 `jakarta.*` 或升级 Struts 7——这违反本项目的 Java EE 8 基线。

### 9.4 WAR 没有解压 / 没有部署
现象：`webapps/` 下只有 `cs.war` 没有 `cs/` 目录，访问 404。
排查：`catalina.out` 是否有 `Deploying web application archive [.../cs.war]`；
- 有 `SEVERE ... Error deploying` → 看后面的异常（多为 JDK 版本不对：`UnsupportedClassVersionError ... class file version 55.0` 说明运行 Tomcat 的 JDK 低于 11）；
- 没有任何 deploy 日志 → 检查 `conf/server.xml` 的 `<Host appBase="webapps" unpackWARs="true" autoDeploy="true">`，以及 Tomcat 运行用户对 `webapps/` 是否有写权限（`chown -R tomcat:tomcat /opt/tomcat9`）；
- war 拷贝了一半 Tomcat 就开始部署 → 先停 Tomcat 再拷 war，或删掉 `webapps/cs` 目录后重启。

### 9.5 上下文路径错误
现象：`http://IP:8080/` 能打开 Tomcat 首页，但 `/cs/` 404；或者登录后 CSS 丢失。
原因与解决：
- 上下文路径由 **war 文件名**决定：`cs.war` → `/cs`，`cs-jsp-1.0.0.war` → `/cs-jsp-1.0.0`。请用 `mvn package` 生成的 `target/cs.war`，不要改名；
- IDEA 部署时 `Application context` 必须填 `/cs`；
- 想部署在根路径：把 war 改名为 `ROOT.war`（先删掉自带的 `webapps/ROOT`），访问地址变为 `http://IP:8080/`，`verify.sh` 的参数相应改为 `http://IP:8080`。

### 9.6 时间相差 8 小时
现象：工单提交时间比北京时间早 8 小时（云服务器默认 UTC）。
解决：`JAVA_OPTS` 加 `-Duser.timezone=Asia/Shanghai`（setenv.sh / systemd / Dockerfile 都已写好），重启 Tomcat。

### 9.7 中文乱码
导入 SQL 时加 `--default-character-set=utf8mb4`；JDBC URL 带 `characterEncoding=utf8`；`JAVA_OPTS` 带 `-Dfile.encoding=UTF-8`。

### 9.8 外网访问不到
本机 `curl http://localhost:8080/cs/health.jsp` 正常但手机打不开：检查云安全组入方向 8080、`ufw status`、以及访问的是公网 IP 而不是 `172.x/10.x` 内网 IP。

### 9.9 Windows 下的 Tomcat 启停问题
| 现象 | 原因 | 解决 |
| --- | --- | --- |
| `The CATALINA_HOME environment variable is not defined correctly` | 新开的 cmd 窗口里没有 `CATALINA_HOME`，又不是在 Tomcat 的 `bin` 目录下执行 | 先单独执行 `set "CATALINA_HOME=D:\apache-tomcat-9.0.123"`，或 `cd /d D:\apache-tomcat-9.0.123\bin` 再执行 |
| `set "CATALINA_HOME=..." && %CATALINA_HOME%\bin\shutdown.bat` 提示“系统找不到指定的路径”，旧 Tomcat 没停 | cmd 在执行整行之前就展开了 `%CATALINA_HOME%`，此时 `set` 还没生效 | `set` 和后面的命令**分两行**执行 |
| `shutdown.bat` 报 `Connection refused`（端口 8005） | Tomcat 本来就没在运行 | 可以忽略，直接 `startup.bat` |
| 改了 `setenv.bat` 但 health.jsp 还是旧配置 | 旧 Tomcat 没停掉，或 `setenv.bat` 不在 `bin` 目录、文件名写成了 `setenv.bat.txt` | 关掉旧的 Tomcat 窗口再启动；资源管理器打开“文件扩展名”确认文件名 |
| `type` 查看配置文件时中文注释乱码 | cmd 默认 GBK，文件是 UTF-8，只是显示问题 | 先执行 `chcp 65001` 再 `type` |

**健康检查故障演练（作者实测）**：把 `setenv.bat` 中的 `CS_DB_PASSWORD` 故意改错并重启，`health.jsp` 返回 `"status": "DOWN"`，`db.error` 直接给出 `Access denied for user 'cs'@'localhost' (using password: YES)`；改回正确密码重启后恢复 `UP`。部署时看到 DOWN，先看 `db.error`，再按 9.2 排查。

---

### 9.10 公网部署时限制 health.jsp

`health.jsp` 不需要登录。2026-12-30 起，只有在服务器本机直连访问（`curl http://127.0.0.1:8080/cs/health.jsp`）才返回 Tomcat/JDK/MySQL 版本、数据库地址和连接失败时的错误信息；从其他机器访问、或经反向代理转发（带 `X-Forwarded-For`）时只返回 `{"status":"UP"}` 或 `DOWN`。如果还想让外网完全访问不到，可以再任选一种做法：

- 前面有 Nginx 反向代理时，只允许本机访问：

```nginx
location = /cs/health.jsp {
    allow 127.0.0.1;
    deny  all;
    proxy_pass http://127.0.0.1:8080;
}
```

  之后在服务器上用 `curl -s http://127.0.0.1:8080/cs/health.jsp` 自检，外网访问返回 403。
- 没有 Nginx、只是课堂演示：验证完成后把 `webapps/cs/health.jsp` 删除或改名（重新部署 war 会恢复，需要时再删）；云安全组只给自己的 IP 放行 8080。

（这一条来自搭档配对部署时的反馈。）

### 9.11 执行 init.sql 报 `ngram` 或 `Data truncated` 错误

- 报错位置在 `WITH PARSER ngram` 附近：数据库不是 MySQL 5.7.6+ / 8.x（例如 MariaDB 或很旧的 MySQL）。`init.sql` 从 V3 起给知识库建了中文全文索引，需要 MySQL 8（课程基线）。用 `SELECT VERSION();` 确认版本后改装 MySQL 8。
- 旧库升级：不要删库，按 `db/migration/CHANGELOG.md` 顺序执行 `V2`、`V3` 脚本；`V3` 开头的 `SELECT` 如果查出数据，说明工单表里有不在枚举内的状态值，先改正再执行 `ALTER`。

### 9.12 经 Nginx 反向代理后提交表单返回 403、实时聊天退回轮询

2026-12-30 起系统校验写操作的来源（CSRF 防护，架构 ADR-06）：请求头 `Origin` / `Referer` 必须与 `Host` 一致。Nginx 默认把 `Host` 改成 `proxy_pass` 里的地址，会导致所有表单提交返回 403；WebSocket 还需要转发 `Upgrade` 头，否则前端退回每 2.5 秒轮询一次。

```nginx
location /cs/ {
    proxy_pass http://127.0.0.1:8080;
    proxy_set_header Host $host:$server_port;     # 保留浏览器访问的域名和端口，来源校验才能通过
    proxy_http_version 1.1;                       # 以下三行：WebSocket（/cs/ws/chat）
    proxy_set_header Upgrade $http_upgrade;
    proxy_set_header Connection "upgrade";
}
```

改不了 Nginx 时，可以给 Tomcat 设环境变量白名单：`CS_ALLOWED_ORIGINS=cs.example.com,124.220.4.69:8080`（逗号分隔，写浏览器地址栏里的域名或 IP:端口）。

## 10. 停止与更新

```bash
/opt/tomcat9/bin/shutdown.sh
git pull && mvn -B clean package
rm -rf /opt/tomcat9/webapps/cs /opt/tomcat9/webapps/cs.war
cp target/cs.war /opt/tomcat9/webapps/ && /opt/tomcat9/bin/startup.sh
bash deploy/verify.sh http://localhost:8080/cs
```
