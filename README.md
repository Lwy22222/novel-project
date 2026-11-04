# Novel Discovery Platform (小说多维检索与智能发现系统)

基于微服务架构打造的小说多维检索平台，旨在打破传统单一关键词搜索的局限，解决“书荒”与复杂剧情/人设检索痛点。系统结合传统标签过滤、向量语义相似度召回以及大语言模型（LLM）的结构化提取能力，提供高精度、多层级的小说资源发现体验。
初衷：每一部好的作品都不应该被错过；作品的好坏是由读者来决定，哪怕世界上只有一个人认为这是一部好作品，他就是好作品。尽力让每一个读者都可以挑选到自己想读的书，让每一个作者的作品都可以被看到。

---

## 核心链路设计 (System Architecture)

### 1. 检索主链路（同步向量与语义召回）

用户通过前端发出自然语言或多维标签检索请求，系统通过主服务与 AI 微服务协同完成高并发校验与向量召回：

```
[前端 Vue 3] 
    │ (HTTP / 8080)
    ▼
[Main Service (Java Spring Boot : 8080)]
    │ 1. 身份与 Token 校验 (Redis JWT)
    │ 2. 参数合法性过滤
    │ 3. OpenFeign 跨服务调用 (8081)
    ▼
[AI Service (Python FastAPI : 8081)]
    │ 1. 文本 Embedding (BGE / LLM 处理)
    │ 2. 向量相似度检索 (Qdrant Vector DB)
    ▼
[Qdrant 向量数据库]
    │ 匹配 Top-K 向量节点与 Payload 元数据
    ▼
[返回多维小说数据] ──► [Main Service 组装] ──► [前端渲染展示]

```

### 2. 异步知识图谱 / 标签关联生成链路

* *(方案规划中 / In Progress)*：预留基于消息队列（RabbitMQ）解耦的异步链路，用于对新增书籍/评论进行实体抽取、动态标签相关性计算及关联图谱构建。

---

## 功能特性 (Features)

* [x] **传统多维标签搜索**：支持单标签过滤与多标签组合条件关联查询。
* [x] **AI 语义与剧情/人设搜索**：支持输入自然语言（如剧情梗概、特定人设标签）进行向量相似度匹配与粗召回。
* [ ] **知识图谱交互搜索**：动态展示标签节点及其相关性拓扑，支持点击节点二次检索关联书籍。 *(待实现)*
* [ ] **用户画像与个性化推荐**：根据用户阅读偏好与行为记录提供推荐。 *(待实现)*
* [x] **基础服务支持**：用户身份鉴权、接口限流防刷、UV 统计与基础元数据管理。

---

## 技术选型 (Tech Stack)

* **主业务后端 (Main Service)**：Java 17, Spring Boot 3, OpenFeign, MyBatis-Plus, MySQL, Redis, RabbitMQ
* **AI 与向量服务 (AI Service)**：Python FastAPI, Qdrant Vector DB, BGE Embedding, DeepSeek API (JSON Mode)
* **前端 (Frontend)**：Vue 3, Vite, Tailwind CSS

---

## 开发日志与路线图 (Changelog & Roadmap)

### 待办事项 (TODO)

* [ ] 确定并实现异步知识图谱生成方案（LLM 关系抽取 + 图相关性存储）
* [ ] 补全技术选型深入对比与决策文档 (`DESIGN.md`)
* [ ] 前端图谱可视化组件集成与调优