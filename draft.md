# 书荒避雷针（Book-Shield）— 当前功能与技术总结

面向投递「后端 / AI 应用开发」岗位：本文只写**代码里已经落地**的能力，不把 TODO 当成成品。末尾附可直接改写进简历的表述。

---

## 1. 项目是什么

一个面向网文读者的**书籍评价与标签系统**：用户上传/检索书籍、给书打标签、写一句话点评（已读/弃文、推荐/不推荐）。主业务之外，拆出独立 AI 微服务，做两件事：

1. **上传前自动补全书籍元数据**（书名、作者、简介、标签）。
2. **把小说正文做成结构化知识，再向量检索**（章节摘要 → JSON 知识切片 → 本地 Embedding → Qdrant）。

产品定位：缓解「营销水军多、真实避雷难」——用用户标签 + 短评 + AI 结构化摘要，让检索更贴近人设/CP/雷点，而不是只搜书名。

---

## 2. 整体架构

Maven 多模块，Spring Boot 3.3.5 + Java 17：

| 模块 | 端口 | 职责 |
|------|------|------|
| `novel-common` | — | 共享 DTO、OpenFeign 契约 |
| `novel-main-service` | 8080 | 用户/书籍/标签/互动、JWT、Redis、MySQL |
| `novel-ai-service` | 8081 | 大模型调用、小说摘要管线、向量知识库 |

调用关系：

```
浏览器静态页 (index.html + app.js)
        │  HTTP
        ▼
novel-main-service  ──Feign──►  novel-ai-service
        │                         │
        ├─ MySQL (bookshell)      ├─ DeepSeek Chat Completions
        └─ Redis                  ├─ 本地 BGE (Python worker)
                                  └─ Qdrant (novel_knowledge_base)
```

主服务通过 `IAiBookClient` 调 AI 服务的 `/api/v1/book-ai/autofill`。摘要与知识库目前由 AI 服务自己的 HTTP 接口提供，尚未全部接到主业务上传流。

---

## 3. 已经实现的功能

### 3.1 用户与鉴权（main-service）

- 注册：昵称 + 密码；密码 **BCrypt** 加盐存储；登录名采用「昵称 + 自增 ID」。
- 登录：校验用户名/密码后签发 **JWT（HS256，24h）**。
- 登出：按 Token 剩余寿命写入 Redis **黑名单**；同时清掉「当前有效 Token」存根。
- 拦截器鉴权：
  - 默认接口必须带 Token。
  - `@NoAuth` 允许游客（书单、详情、互动列表）。
  - 游客用 IP + User-Agent 生成负数指纹 ID，写入 `ThreadLocal`。
  - Redis 校验：Token 是否在黑名单、是否被其他端顶号。
- `afterCompletion` 里强制 `ThreadLocal.remove()`，避免 Tomcat 线程复用串用户。

### 3.2 书籍（main-service）

- 上传书籍：书名+作者去重；记录上传者；可同时批量绑定标签。
- 修改 / 软删除：仅**上传者**可操作；逻辑删除（`status` 字段，MyBatis-Plus `@TableLogic`）。
- 分页列表：书名、作者模糊查询。
- 详情：
  - Redis 缓存书籍对象与标签列表（30 分钟）。
  - 缓存穿透：空结果写 `"NULL"`，短 TTL。
  - 浏览量：当天 UV 去重（Redis Set），计数器在 Redis 自增，**每 10 分钟定时任务回写 MySQL**。
- AI 草稿：`GET /books/ai-draft`，先查库防重复，再 Feign 调 AI 补全元数据。

### 3.3 标签与用户打标（main-service）

- 标签 CRUD：创建者才能改/删；按名称模糊搜。
- 给书打标签：用户-书-标签三元关系；重复打标拦截。
- 一本书的标签：聚合人数占比（SQL `GROUP BY` + 占比）。
- 按标签查书：先分页拿 `book_id`，再批量查书和标签（避免大表 JOIN）。
- 上传时按标签名**批量查已有标签、缺的批量插入、再批量写关联表**。
- 「我打过的标」：只能看自己的，按书分组分页。

### 3.4 用户-书互动 / 短评（main-service）

对应「避雷针」核心：不是长书评楼，而是一条互动记录。

- 新增：阅读状态（已读/弃文）、是否推荐、一句话点评。
- 同一用户对同一本书只能有一条记录。
- 改/删：只能操作自己的记录。
- 书籍侧 **原子更新** `rating_count`、`recommend_count`；详情页用 `recommend/rating` 动态算推荐率。
- 分页列出某书下的互动；批量查用户名，注销用户显示「已注销用户」。
- 变更后发 `InteractionChangedEvent`（事件已发，缓存失效监听尚未接完）。

### 3.5 流量与接口文档（main-service）

- Redis ZSet **滑动窗口限流**：同一 IP 约 1 秒内超过 3 次拒绝。
- SpringDoc OpenAPI / Swagger UI：`/swagger-ui.html`。
- 统一 `Result` + 业务异常码。
- 简易前端：登录注册、书单搜索分页、详情、打标、写互动、上传书籍。

### 3.6 AI：图书元数据自动补全（ai-service）

接口：`GET /api/v1/book-ai/autofill?bookName=&authorName=`

- Prompt 外置为 Markdown（`prompts/book_autofill.md`），启动时拆 SYSTEM / USER。
- 调 DeepSeek `chat/completions`，`response_format=json_object` 强制 JSON。
- 同名书可用作者约束；无作者则要求选知名度最高的一版。
- 防幻觉：模型可返回 `notFound=true`，服务端拦截，不把编造内容当成功。
- 超时/格式坏：返回兜底草稿（未知作者 + 默认标签），避免主流程雪崩。

### 3.7 AI：长篇小说结构化摘要（ai-service）

接口：

- `POST /api/v1/book-ai/digest` 生成
- `GET /api/v1/book-ai/digest?fileName=` 读取已落盘 JSON

管线：

1. 从 `data/book` 读 TXT（多路径探测，不依赖启动目录）。
2. 按章节标题切分（兼容 `Chapter 1` / `1、Chapter 1` 等）。
3. 超长章截断：保留章首 + 章尾。
4. 逐章调 LLM 生成短摘要；**章节检查点**写入 `*.chapters.json`，中断可续跑。
5. 摘要总长超阈值时做**分层压缩**（分批 MERGE 再全书 JSON）。
6. 输出面向「磕 CP / 人设检索」的结构化 JSON：题材标签、CP 公式、人设梗、主角档案、起承转合、search_digest。
7. 路径穿越防护：禁止 `..` 逃出源目录。
8. JSON 从 markdown 围栏中抽取；关键字段缺失则重试最多 3 次。

已有样例产物：`data/digests/破云.json`。

### 3.8 AI：向量知识库（ai-service）

接口：

- `POST /api/v1/book-ai/knowledge/index` 摘要入库
- `GET /api/v1/book-ai/knowledge/search?q=&limit=&type=` 语义检索
- `GET /api/v1/book-ai/knowledge/points` 查看已入库点

实现要点：

- 把摘要拆成三类向量点：`book_summary` / `character` / `plot`（开端/发展/高潮/结局）。
- 本地 **BGE-small-zh（512 维，L2 归一化）**：Java 拉起常驻 Python worker，stdin/stdout JSON 通信；失败自动重启。
- `embedding.enabled=false` 时走空实现，主服务仍可启动。
- **Qdrant**：余弦相似度；payload 索引 `type / book_title / character_name / plot_stage`；检索可按 type 过滤。
- 维度不匹配会重建 collection。

这是项目里最接近「RAG 前置：切分 → Embedding → 向量检索」的完整链路。尚未接到对话式问答（没有「检索结果再喂回 LLM 生成回答」这一层）。

---

## 4. 技术栈清单（按实际依赖）

### 后端主链路

- Java 17、Maven 多模块
- Spring Boot 3.3.5、Spring MVC、Validation
- Spring Cloud 2023.0.3、OpenFeign
- MyBatis-Plus 3.5.5、MySQL
- Redis（Lettuce 连接池）：缓存、UV、计数、限流、JWT 黑名单
- JWT（jjwt 0.11.5）
- Spring Security Crypto（仅 BCrypt，不是完整 Security Filter Chain）
- MapStruct、Lombok、Jackson
- SpringDoc OpenAPI 2.5
- Spring Scheduling（浏览量回写）
- 静态前端：原生 HTML / CSS / JS

### AI 链路

- DeepSeek Chat Completions（OpenAI 兼容协议，`json_object`）
- Prompt 工程：外置 Markdown 模板 + 结构化输出约束 + 拒答/兜底
- 长文本：章节切分、截断、检查点、分层摘要压缩
- 本地 Embedding：Python + PyTorch + HuggingFace Transformers（BGE）
- 向量库：Qdrant REST（collection / upsert / search / scroll / payload index）
- Java ↔ Python 进程 IPC（JSON Lines）

### 测试覆盖（已有）

- 主服务：用户、书籍、标签关系、JWT、Redis、AI 草稿 Feign
- AI 服务：自动补全、摘要、章节切分、读 TXT、知识切片 Mapper、KnowledgeController
- common：DTO 与 Feign 契约测试

---

## 5. 技术亮点（面试可讲、简历可写）

按「后端」和「AI」拆开，避免写成功能罗列。

### 后端

1. **微服务边界清晰**：业务与模型调用解耦；`novel-common` 只放 DTO 和 Feign 接口，AI 服务不强制依赖 Feign 实现。
2. **JWT + Redis 会话控制**：无状态 Token + 黑名单登出 + 单端有效 Token，比「只签发 JWT」更接近生产。
3. **游客与登录同一套上下文**：`@NoAuth` + 负数指纹 ID，公开读、写操作仍走登录校验。
4. **ThreadLocal 生命周期**：在 `afterCompletion` 清理，避免线程池复用串号。
5. **Redis 多模式**：String 缓存/计数、Set 做日 UV、ZSet 做滑动窗口限流、定时任务异步落库。
6. **缓存穿透保护**：空对象短 TTL。
7. **高读写分离意识**：热数据浏览量不打 MySQL；统计字段用 SQL 原子加减，避免先读后写。
8. **标签批量绑定**：一次查出已有标签、批量补新标签、批量写关系，减少 N+1。
9. **按标签查书用 ID 分页 + 内存拼装**：注释里写明了大表 JOIN / 分库后跨库 JOIN 的取舍。
10. **软删除 + 上传者权限**：改删书、改删标签、改删互动都做资源归属校验。
11. **统一异常与 Result**：业务码集中管理。

### AI

1. **Prompt 与代码分离**：Markdown 分段加载，改提示词不用改 Java。
2. **结构化输出**：`json_object` + Jackson 反序列化 + 字段校验 + 重试。
3. **防幻觉策略**：明确 `notFound` 协议，查无此书直接熔断，而不是瞎补。
4. **长文档工程**：切章 → 单章摘要 → checkpoint → 超长分层压缩 → 全书 JSON，能跑 100+ 章而不是一次塞全文。
5. **领域 Schema**：摘要不是泛泛梗概，而是检索友好的人设/CP/剧情切片，后续向量检索质量更高。
6. **本地 Embedding + 向量库**：不把正文打给云端 Embedding；Java 托管 Python worker，可开关降级。
7. **知识切片设计**：一书多点（全书摘要、角色、情节阶段），检索可按 type 过滤。
8. **路径安全**：TXT 读取限制在源目录内。

---

## 6. 尚未完成 / 简历不要写满的部分

| 规划（README / TODO） | 现状 |
|----------------------|------|
| 完整 Spring Security 鉴权链 | 仅用了 BCrypt；鉴权是自定义拦截器 |
| 评论楼中楼、点赞防重 | 只有一句话互动，无点赞 Redis |
| 个性化推荐、热门日/周/总榜 | 有推荐数字段和统计更新，无推荐接口、无 ZSet 排行榜 |
| 书架（想读/在读/已读进度） | 互动里只有已读/弃文，无进度百分比 |
| 管理员角色 | 无独立管理员模块 |
| 逻辑删除后再上传同书的唯一键冲突 | README 提过方案，代码侧主要是查重拦截 |
| `InteractionChangedEvent` 清缓存 | 只发布事件，未见监听器 |
| RAG 问答（检索 + 再生成） | 只有 index / search，没有 chat |
| AI 写小说、AI 直接写入业务库 | TODO，未做 |
| 前端独立工程 | 仅 main-service 下一套静态页 |

---

## 7. 简历可用表述（可直接改）

### 项目名称

**书荒避雷针（Book-Shield）** — 书籍评价标签平台 + 小说知识库 AI 微服务

### 一句话

基于 Spring Boot 3 的多模块后端：主服务负责用户/书籍/标签/短评与 Redis 缓存限流；独立 AI 服务对接大模型做元数据补全与长文本结构化摘要，并用本地 BGE + Qdrant 做语义检索。

### 后端条目（3～5 条即可）

- 设计用户-书籍-标签-互动领域模型，实现 JWT 鉴权、Token 黑名单、单端登录与游客指纹访问；ThreadLocal 在拦截器 `afterCompletion` 中清理。
- 书籍详情走 Redis 缓存并防穿透；浏览量用 Set 做日 UV、计数器热更新，定时任务批量回写 MySQL。
- 用 Redis ZSet 实现滑动窗口限流；互动统计用 SQL 原子加减，避免并发下评分人数漂移。
- 标签绑定采用批量查询/插入，按标签查书采用「ID 分页 + 批量拼装」，降低大表 JOIN。
- 主服务通过 OpenFeign 调用 AI 微服务获取上传草稿，DTO 下沉到 common 模块保持契约一致。

### AI 条目（3～5 条即可）

- 封装 DeepSeek Chat Completions：外置 Prompt 模板、JSON Mode、字段校验与 `notFound` 拒答，降低幻觉对上传流程的污染。
- 实现长篇小说摘要管线：章节切分、超长截断、逐章摘要、检查点续跑、分层压缩后生成结构化 JSON（人设/CP/情节）。
- 将摘要映射为 book_summary / character / plot 三类知识切片，调用本地 BGE-small-zh（512 维）写入 Qdrant，支持按类型过滤的余弦检索。
- Java 侧拉起常驻 Python Embedding Worker（JSON Lines IPC），支持失败重启与配置关闭降级。

### 技术关键词（技能栏）

`Java 17` `Spring Boot 3` `Spring Cloud OpenFeign` `MyBatis-Plus` `MySQL` `Redis` `JWT` `REST` `Prompt Engineering` `LLM JSON Mode` `Embedding` `BGE` `Qdrant` `RAG 前置管线`

---

## 8. 关键接口速查

**主服务 `http://localhost:8080`**

| 方法 | 路径 | 说明 |
|------|------|------|
| POST | `/users` | 注册 |
| POST | `/users/login` | 登录 |
| POST | `/users/logout` | 登出（黑名单） |
| GET | `/users/{id}/book_tag` | 我打过的标 |
| POST/PUT/DELETE/GET | `/books`、`/books/{id}` | 书籍增改删、分页、详情 |
| GET | `/books/ai-draft` | AI 元数据草稿 |
| GET/POST/PUT/DELETE | `/books/{id}/tags` 等 | 书-标签 |
| POST/PUT/DELETE/GET | `/books/interactions` | 短评互动 |
| GET | `/books/{bookId}/interactions` | 某书互动列表 |
| GET/POST/PUT/DELETE | `/tags` | 标签 |
| GET | `/tags/{id}/books` | 按标签查书 |

**AI 服务 `http://localhost:8081`**

| 方法 | 路径 | 说明 |
|------|------|------|
| GET | `/api/v1/book-ai/autofill` | 图书元数据补全 |
| POST/GET | `/api/v1/book-ai/digest` | 生成/读取小说摘要 |
| POST | `/api/v1/book-ai/knowledge/index` | 摘要向量入库 |
| GET | `/api/v1/book-ai/knowledge/search` | 语义检索 |
| GET | `/api/v1/book-ai/knowledge/points` | 已入库点 |

---

## 9. 投这类岗位时怎么讲这个项目

- **偏后端岗位**：主线讲鉴权、缓存、限流、统计并发、微服务拆分；AI 作为「业务接入了模型能力」的加分项，点到 Feign、JSON 契约、降级即可。
- **偏 AI 应用 / LLM 工程岗位**：主线讲摘要管线、结构化输出、防幻觉、本地 Embedding、Qdrant 切片检索；后端作为「能把模型接到真实业务」的证明。
- **两边都要**：用「主服务保正确与性能，AI 服务做理解与检索」一句话切题，再各举 2 个具体实现（例如 UV 计数 + 章节 checkpoint，或 Feign 草稿 + BGE/Qdrant）。

诚实边界：这是个人/学习项目，有完整链路和测试，但没有网关/注册中心，推荐与 RAG 问答仍是下一阶段。面试被问到缺口时，直接说「事件清缓存、排行榜、检索后再生成还没接」，比把 TODO 写成已上线更稳。




# 书荒避雷针（Book-Shield）

面向网文读者的书籍评价与标签平台。主服务管理用户、书籍、标签与短评；独立 AI 服务补全书籍元数据，并把小说正文整理成可检索的知识库。

## Project Title & Summary

**书荒避雷针（Book-Shield）** — 用用户标签、一句话短评和结构化摘要，让找书更接近人设、CP 与雷点，而不是只搜书名。

## Key Features

- **微服务拆分**：Maven 多模块。`novel-common` 放共享 DTO 与接口契约，`novel-main-service` 承担业务，`novel-ai-service` 承担模型调用与知识库，业务与模型解耦。
- **OpenFeign 客户端集成**：主服务通过 `IAiBookClient` 调用 AI 服务的元数据补全接口；契约下沉到 `novel-common`，AI 服务不强制依赖 Feign 实现。
- **Redis 缓存优化**：书籍详情缓存并拦截空结果穿透；浏览量按日 UV 去重后在 Redis 计数，定时回写 MySQL；JWT 黑名单与滑动窗口限流同样走 Redis。
- **LLM 智能元数据补全**：上传前按书名（及作者）调用大模型生成简介与标签草稿。Prompt 外置为 Markdown，输出强制 JSON，查无此书时拒绝编造，超时则返回兜底草稿。
- **RAG 知识架构**：长篇 TXT 按章节切分并生成结构化摘要，映射为全书、角色、情节三类知识切片；本地 BGE Embedding 写入 Qdrant，支持按类型过滤的语义检索。

```
浏览器
   │
   ▼
novel-main-service :8080 ── OpenFeign ──► novel-ai-service :8081
   │                                          │
   ├─ MySQL                                   ├─ LLM（元数据 / 摘要）
   └─ Redis                                   ├─ 本地 BGE Embedding
                                              └─ Qdrant
```

| 模块 | 端口 | 职责 |
| --- | --- | --- |
| `novel-common` | — | 共享 DTO、OpenFeign 契约 |
| `novel-main-service` | 8080 | 用户、书籍、标签、短评、JWT、Redis |
| `novel-ai-service` | 8081 | 元数据补全、长文摘要、向量检索 |

## Tech Stack

| 类别 | 技术 |
| --- | --- |
| 语言与构建 | Java 17、Maven 多模块 |
| 应用框架 | Spring Boot 3.3、Spring MVC、Validation |
| 服务调用 | Spring Cloud 2023.0、OpenFeign |
| 持久化 | MyBatis-Plus 3.5、MySQL |
| 缓存与限流 | Redis（Lettuce 连接池） |
| 安全 | JWT（jjwt）、BCrypt |
| 接口文档 | SpringDoc OpenAPI |
| 对象映射 | MapStruct、Lombok、Jackson |
| AI | LLM Chat Completions（JSON Mode）、本地 BGE-small-zh、Qdrant |

## Getting Started

### 环境要求

- JDK 17、Maven 3.8+
- MySQL 8、Redis
- 启用向量检索时：Qdrant、Python（本地 BGE 模型）

### 配置

1. 创建数据库 `bookshell`，并准备对应表结构。
2. 在 `novel-main-service/src/main/resources/application.properties` 中填写 MySQL、Redis，以及 AI 服务地址（默认 `http://localhost:8081`）。
3. 在 `novel-ai-service/src/main/resources/application.properties` 中填写 `llm.api-key` 与 `llm.api-url`。
4. 向量检索需启动 Qdrant，并配置 `embedding.model-path`。仅调试主流程时，可将 `embedding.enabled` 设为 `false`。

### 启动

在仓库根目录分别启动两个服务（先 AI，后主服务）：

```bash
mvn -pl novel-ai-service -am spring-boot:run
mvn -pl novel-main-service -am spring-boot:run
```

### 验证

- 主服务：<http://localhost:8080>
- 接口文档：<http://localhost:8080/swagger-ui.html>
- AI 服务：<http://localhost:8081>
- 元数据补全：`GET /api/v1/book-ai/autofill?bookName=&authorName=`
