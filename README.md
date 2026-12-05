# ziyuan77-web-java

Java (Spring Boot) rewrite of **[ziyuan77-web_flask](https://github.com/felixchioa/ziyuan77-web_flask)**.

The original site is a Flask + Flask-SocketIO + MongoDB application that serves ~85
pages (home page, "daily" diary, chat/message board, 90+ browser tools, four board
games and an admin area).  This repository keeps the complete HTTP/JSON surface,
all templates and all browser assets, and re-implements the server side with
Spring Boot.  Pages look and behave exactly like the Python version.

```
原始项目 (Flask)                     本项目 (Java)
──────────────────────────────────────────────────────────────
main.py + app/__init__.py      →    WebJavaApplication
app/routes.py (2100 行)        →    controller/  (8 个 @Controller)
app/network.py                 →    service/NetworkService
app/daily.py                   →    service/DailyService
app/mappings.py                →    service/GeoLocationService + geo/location-maps.json
app/utils/system_monitor.py    →    service/SystemMonitorService
app/logger.py                  →    logback (application.yml pattern)
app/db_config.py               →    spring-boot-starter-data-mongodb
Flask-SocketIO                 →    WebSocket /ws + socket-shim.js
render_template(...)           →    Thymeleaf templates (unchanged HTML)
```

## 功能

| Area | Content |
| --- | --- |
| 首页 / Content | `/`, `/daily`, `/update`, `/projects`, `/tools`, `/text`, `/feedback` |
| 在线工具 | 单位换算、编码/哈希、JSON/HTML/CSS/JS 格式化、二维码、正则、crontab、时钟、记事本、绘图… (全部 90+ 工具页面) |
| 小游戏 | 五子棋 `/gomoku`、象棋 `/xiangqi`、跳棋 `/checkers`、围棋 `/go` (含内置 AI) |
| 聊天 | 注册/登录、好友、公共留言板、私聊 (`/chat`, `/get_messages`) |
| 网络诊断 | `/api/ping`、`/api/tcping`、`/api/dns`、`/api/website`、`/api/ports`、`/scan_ports` |
| 管理后台 | `/admin`、系统监控 `/admin/system`、房间管理 `/admin/gomoku`、日常管理 `/admin/daily`、日志 `/admin/logs`、反馈 `/admin/feedback`、用户 `/admin/users` |
| SEO / 校验文件 | `/robots.txt`、`/sitemap_location.xml`、`/BingSiteAuth.xml`、腾讯校验文件 |

## 环境要求

* JDK 21
* Maven 3.9 (或直接使用仓库自带的 `./mvnw`)
* MongoDB 5+ (既有的 `chat` 数据库可以直接复用)

## 运行

```bash
# 1. 配置环境变量（可选，缺省值见 application.yml / .env.example）
cp .env.example .env

# 2. 构建并运行
./mvnw package
java -jar target/web-java.jar

# 或者直接
./mvnw spring-boot:run
```

打开 <http://localhost:8080>。

### 单文件 jar

`./mvnw package` 只会产出一个**自包含的可执行 jar**，不需要额外安装 Tomcat，也不需要
外部目录里的模板/静态资源：

```
target/web-java.jar    ≈ 67 MB
├── BOOT-INF/classes/      应用 class + templates/ (93 个页面) + static/ (css/js/图片/音频)
├── BOOT-INF/lib/          45 个依赖 jar（Spring Boot、Mongo 驱动、dnsjava…）
└── META-INF/MANIFEST.MF   Main-Class: JarLauncher / Start-Class: WebJavaApplication
```

直接把该文件拷到任意目录即可运行（已在空目录单独验证：页面、静态资源、音频、WebSocket
全部正常）：

```bash
java -jar web-java.jar                       # 默认 8080
java -jar web-java.jar --server.port=8099    # 换端口

# 连接已有的 MongoDB / 修改密码
MONGO_URI=mongodb://root:password@db:27017/chat \
ADMIN_PASSWORD=changeit \
java -jar web-java.jar

# 日志默认写到 ./logs/app.log（可用 LOG_DIRECTORY 指定，管理后台 /admin/logs 读取同一目录）
LOG_DIRECTORY=/var/log/ziyuan77 java -jar web-java.jar
```

说明：

* 运行环境只要 **JRE 21+**（`java -version` 检查）；
* jar 里的 35 MB 是小站的音频资源，因此体积偏大；如不需要可删除
  `src/main/resources/static/audio/` 后重新打包（页面只是用 `<audio>` 播放，缺失时静默失败）；
* Docker 镜像同样基于这个 jar（`Dockerfile` 多阶段构建 → `eclipse-temurin:21-jre`）。

管理员入口：<http://localhost:8080/admin/login>，默认密码 `admin123`
（可用 `ADMIN_PASSWORD` 覆盖）。

## 测试

```bash
./mvnw verify
```

测试套件共 20 个用例，全部离线运行：

* `PageRenderTest` – 逐个渲染 80+ 页面，校验 Thymeleaf 模板和静态资源；
* `GameApiTest` – 五子棋/象棋/跳棋/围棋房间、落子、胜负判定、管理员鉴权；
* `MongoBackedApiTest` – 使用内存版 MongoDB (`mongo-java-server`) 验证注册、
  登录、好友、日常记录 CRUD、反馈、管理员登录；
* `WebSocketGameTest` – 通过真实的 WebSocket 客户端验证房间广播和 ack。

## Docker

```bash
docker compose up -d --build
```

* `web`  → <http://localhost:5101> (Spring Boot, 日志挂载在 `./volumes/logs`)
* `mongo` → 27018
* `mongo-express` → <http://localhost:8082>

## 与 Flask 版本的差异

为了在不破坏前端的前提下完成迁移，做了以下必要的调整（其余行为保持一致）：

1. **WebSocket 替代 Socket.IO**
   `Flask-SocketIO` 在 Java 侧没有同端口实现，因此新增 `/ws` 端点并使用
   `static/js/socket-shim.js`（提供与 socket.io 4.x 相同的 `io()`、`socket.on()`、
   `socket.emit(event, data, ack)` API）。7 个使用 socket 的页面只替换了一行
   `<script>` 引用，业务代码无需改动。
2. **围棋 AI**
   原项目调用外部 `gnugo` 二进制；此处内置了一个轻量的启发式引擎
   （提子 > 靠近上一手 > 避免自提），不再需要安装 gnugo。
3. **网络流量统计**
   `psutil` 的网卡计数在 JDK 中没有等价 API，Linux 下读取 `/proc/net/dev`，
   其他系统返回 0（管理后台的“网络”图表因此只在容器/Linux 上显示真实数据）。
4. **CPU 频率**
   Linux 读取 `/proc/cpuinfo`；Windows 无对应 API，返回 0 MHz。
5. **顺手修复的缺陷**
   * 首页 `</li` 标签缺失导致 Thymeleaf 解析失败（原 HTML 笔误）；
   * `/ping` 同时被“204 探针”和“网络测试页”注册（Flask 中页面永远打不开）
     → 现在按 `Accept` 头区分：浏览器得到页面，`fetch` 得到 204；
   * `/text` 被两个视图占用 → `/text` 现在是文档索引页，文本处理工具移到
     `/text_processor`；
   * `/admin/daily`、`/admin/users`、`/update`、`/join_go_game`、`/scan_ports`、
     `/speedtest`、`/api/test_limit`、`/api/logout`、`/api/admin_override`
     等前端已经引用但后端缺失的路由已补齐；
   * `admin/daily.js` 正确解析 `{success, entries}` 结构；
   * 登录密码哈希兼容 Werkzeug 的 `pbkdf2:sha256` 格式，老账号可直接登录
     （登录成功后会自动升级哈希参数）。

## 目录结构

```
src/main/java/com/ziyuan77/web
├── WebJavaApplication.java
├── config/       WebSocket、会话签名 Cookie、管理员拦截器、资源映射
├── controller/   页面、账号、聊天、四个棋类、管理后台、网络工具
├── model/        五子棋/象棋/跳棋/围棋房间、ApiResult
├── service/      游戏逻辑、Mongo 访问、网络诊断、系统监控、日志、配额
├── util/         时间、密码哈希、Mongo 扩展 JSON、响应封装
└── ws/           /ws 协议、房间注册表、事件分发
src/main/resources
├── application.yml
├── geo/location-maps.json     (原 app/mappings.py 的中文地名映射)
├── templates/                 86 个页面模板
└── static/                    css / js / images / audio (与原站点一致)
```

## 许可 / 致谢

源代码来自 <https://github.com/felixchioa/ziyuan77-web_flask>
（作者 qq@ziyuan77.com）。本仓库仅将其服务端由 Python/Flask 重写为 Java/Spring Boot。
