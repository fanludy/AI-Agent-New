# ai-news-agent-web

基于 Spring Boot 的个性化智能资讯 Web 应用。项目从 `MyHomeworkApp` Android 源码迁移而来，保留新闻阅读、负向偏好、长期记忆、Chunk RAG、Agent Tool Calling、推荐解释和可审计 Trace，并将 Android 专属能力替换为浏览器与服务端实现。

## 技术栈

- JDK 21、Maven、Spring Boot 3.3.5
- Spring MVC、Thymeleaf、原生 CSS/JavaScript
- Spring Security Session、BCrypt
- Spring Data JPA；开发环境默认 H2，可切换 MySQL
- DeepSeek Chat Completions、智谱 Embedding、天行新闻（`real` Profile，可选）

## 直接运行（推荐先用 dev）

`dev` 是默认 Profile，不需要联网或 API Key，内置 6 条演示新闻、确定性 Embedding 和可复现的 Tool Calling 模型。

```powershell
mvn clean spring-boot:run
```

打开 `http://localhost:8080`，注册一个 6–20 位数字账号并登录。数据默认保存到 `./data/ai-news-agent.mv.db`。

推荐验收顺序：

1. 注册、登录并进入“智能资讯”。
2. 打开“开源 AI Agent 进入企业工作流”，系统会写入 `KnowledgeMemory` 并创建 `ArticleChunk`。
3. 在详情页执行本文问答、长期记忆回响、立场棱镜和蝴蝶效应。
4. 回到资讯页标记“不感兴趣”，确认相应主题被过滤。
5. 进入“AI Agent”手动运行，查看推荐解释、站内通知和 Agent Trace。

## IntelliJ IDEA

1. 使用 **File → Open** 选择本目录的 `pom.xml`。
2. Project SDK 与 Maven Runner JRE 均选择 JDK 21。
3. 等待 Maven 索引完成。
4. 运行 `com.example.newsagent.AiNewsAgentWebApplication`。
5. 若 8080 被占用，在 Run Configuration 添加 `--server.port=8081`。

不要把 Android 工程作为该项目的模块导入；本项目是独立 Maven Web 工程。

## real Profile

真实服务的密钥只从环境变量读取，源码和 YAML 不保存密钥。空密钥不会阻止应用启动；只有实际调用对应能力时才会返回“服务未配置”。

```powershell
$env:DEEPSEEK_API_KEY="你的 DeepSeek Key"
$env:EMBEDDING_API_KEY="你的智谱 Key"
$env:TIANAPI_KEY="你的天行数据 Key"
mvn spring-boot:run "-Dspring-boot.run.profiles=real"
```

默认端点与模型位于 `src/main/resources/application-real.yml`：

- DeepSeek：`https://api.deepseek.com/chat/completions`，`deepseek-v4-flash`
- Embedding：`https://open.bigmodel.cn/api/paas/v4/embeddings`，`embedding-3`
- 新闻：`https://apis.tianapi.com/generalnews/index`

切换 MySQL 时再设置：

```powershell
$env:DB_URL="jdbc:mysql://localhost:3306/ai_news_agent?useUnicode=true&characterEncoding=utf8&serverTimezone=Asia/Shanghai"
$env:DB_USERNAME="root"
$env:DB_PASSWORD="你的数据库密码"
mvn spring-boot:run "-Dspring-boot.run.profiles=real"
```

首次使用 MySQL 前请自行创建空数据库 `ai_news_agent`。JPA 会维护表结构。

## 功能与路由

| 功能 | 路由 |
| --- | --- |
| 注册 / 登录 / 登出 | `/register`、`/login`、`/logout` |
| 分类新闻与负向偏好 | `/news`、`/news/dislike` |
| 文章详情与自动索引 | `/news/detail?url=...` |
| 本文 Chunk RAG | `POST /api/rag/ask` |
| 长期记忆回响 | `POST /api/memory/echo` |
| 立场棱镜 / 蝴蝶效应 | `POST /api/stance-prism`、`POST /api/butterfly` |
| 手动 Agent | `/agent`、`POST /agent/run` |
| 推荐解释 / Trace | `/recommendation/explanation`、`/agent/traces` |
| 站内通知 / 个人配置 | `/notifications`、`/profile` |

所有用户数据查询都带 `userId`；未登录请求由 Spring Security 重定向到登录页。表单和 JSON 请求均启用 CSRF 防护。

## Agent 约束

Agent 只注册四个工具：

1. `ReadUserHistory`：读取当前用户近期阅读与被屏蔽偏好。
2. `SearchMemory`：在该用户历史文章 Chunk 中做向量检索。
3. `SearchNews`：获取真实候选新闻，不产生通知副作用。
4. `SendNotification`：校验候选和统一策略后写入站内通知。

编排器保留完整 assistant tool-call 消息，再以 `role=tool` 和原始 `tool_call_id` 回填 Observation；最大执行轮数为 6。`AtomicBoolean` 防止单实例并发运行，同一用户默认冷却 10 分钟。Trace 只保存工具、输入/输出摘要、耗时和成功状态，不保存模型私有思维链。

主动通知策略只有一个配置来源：每天最多 5 条，安静时段 `00:00–08:00`。定时 Agent 默认关闭，打开方式：

```powershell
$env:APP_AGENT_SCHEDULER_ENABLED="true"
mvn spring-boot:run
```

## RAG 参数

生产默认值在 `application.yml`：

- Chunk 长度 600、重叠 100；最后 120 字优先寻找自然边界。
- 本文问答：Top 3，最低相似度 0.45。
- Agent 长期记忆：Top 3，最低相似度 0.55。
- 相关文章记忆：Top 3，最低相似度 0.55；回响触发阈值 0.62。
- 当前实现适合课程项目规模：从 JPA 读取当前用户候选，Java 暴力计算余弦相似度。向量由 `AttributeConverter` 在 `List<Double>` 与 JSON 间转换。

## Android 迁移说明

| Android 实现 | Web 端实现 |
| --- | --- |
| Activity / Fragment / XML | Spring MVC Controller / Thymeleaf / CSS / JS |
| Room Entity / DAO | JPA Entity / Repository |
| SharedPreferences | 用户隔离的 JPA 表与 Session |
| SHA-256 登录存储 | BCrypt 密码哈希 |
| Android Notification | `WebNotification` 站内通知 |
| WorkManager | Spring Scheduler（默认关闭） |
| Retrofit/OkHttp 异步回调 | Spring `RestClient` 与服务层异常边界 |
| `MyDatabaseHelper` 与 Room 并存 | 统一 Spring Data JPA |

原源码中“安静时段”和“每日上限”存在注释、日志与实现不一致的问题；Web 版统一使用 `app.policy`，默认固定为 `00:00–08:00` 与每天 5 条。Android 工程未被修改。

## 构建与测试

```powershell
mvn clean test
mvn clean package
java -jar target/ai-news-agent-web-1.0.0.jar
```

正文抽取诊断默认关闭。需要复现某篇新闻时，可临时打开 `ArticleContentService` 的 DEBUG 日志；日志只输出 URL、候选 root 指标、Block 类型、DOM path 和最多 48 个字符的摘要，不输出完整正文：

```powershell
$env:LOGGING_LEVEL_COM_EXAMPLE_NEWSAGENT_SERVICE_ARTICLECONTENTSERVICE="DEBUG"
mvn spring-boot:run "-Dspring-boot.run.profiles=real"
```

当前正文清洗版本为 `SCRAPED_CLEAN_V8`，结构化正文版本为 `STRUCTURED_ARTICLE_BODY_V5`。旧版本缓存会在详情页访问时重新抓取并替换；正文 Chunk 使用 SHA-256 记录诊断，同时逐块比较实际文本，只有内容变化才删除并重建 Embedding。

测试覆盖文本切块、余弦相似度、BCrypt 注册、鉴权新闻流、文章索引与 RAG Evidence、四工具 Agent 闭环、Trace/推荐/通知落库和跨用户 Chunk 隔离。

## 常见问题

- **`不支持发行版本 20/21`**：项目目标版本是 Java 17。执行 `mvn -v`，确认显示 Java 17；IDEA 中同时将 Project SDK、Language Level、Target bytecode 和 Maven Runner JRE 设置为 17。
- **端口 8080 被占用**：使用 `--server.port=8081`，或关闭占用进程。
- **real 模式新闻为空**：检查 `TIANAPI_KEY`、额度和天行接口返回；`dev` 模式可用于离线排查页面与业务流程。
- **RAG 没有 Evidence**：先打开文章详情完成 Chunk 索引；真实 Embedding Key 缺失时请改用 `dev` 或正确配置 `EMBEDDING_API_KEY`。
- **Agent 不发通知**：检查安静时段、每日上限、冷却期、负向偏好和最近 Trace；策略阻止属于预期行为。
- **H2 文件被占用**：先停止其他应用实例；测试使用独立内存库，不会触碰开发数据。

## 目录结构

```text
src/main/java/com/example/newsagent
├─ agent/       Agent 编排、策略、四个 Tool
├─ client/      dev 演示与 real 外部服务适配器
├─ controller/  MVC 与 JSON 接口
├─ entity/      JPA 数据模型
├─ rag/         切块、向量检索、Evidence 问答
├─ repository/  用户隔离的数据访问
├─ scheduler/   可选定时触发
└─ service/     新闻、记忆、偏好、通知与推荐业务
```
