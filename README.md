# CodeGuard · 轻量 AI 代码安全审查平台

基于 **JavaParser 语法树静态扫描 + DeepSeek 大模型** 的 Java 代码安全审查工具。提交一段 Java 代码，系统异步扫描 8 类常见安全风险，并调用大模型为每个问题生成风险解释与修复示例，结果落库 MySQL 并可在网页上查看。

![演示页面](docs/images/demo.png)

## 功能特性

- **8 条静态安全规则**，基于 JavaParser 解析抽象语法树（AST），不编译、不运行用户代码
- **异步扫描**：提交后立即返回任务 ID，后台线程池执行，前端轮询任务状态
- **AI 修复建议**：接入 DeepSeek（OpenAI 兼容接口），为每条命中问题生成风险说明和修复示例；未配置 Key 时自动降级，仅输出规则原始建议
- **结果持久化**：扫描任务与问题明细存入 MySQL，支持查看最近任务和历史报告
- **统一错误响应**：全局异常处理，参数错误 / 任务不存在 / 非法 JSON 等统一返回规范 JSON
- **内置演示页面**：单页 HTML，代码输入、结果轮询、问题卡片、历史记录一应俱全

## 技术栈

| 分类 | 选型 |
| --- | --- |
| 语言 / JDK | Java 17 |
| 框架 | Spring Boot 3.2.5（Spring MVC） |
| 持久层 | MyBatis-Plus 3.5.7 + MySQL 8 |
| 代码解析 | JavaParser 3.28.2 |
| 大模型 | DeepSeek（`deepseek-chat`，OpenAI 兼容 `/chat/completions`） |
| 前端 | 原生 HTML + CSS + JavaScript（Spring Boot 内置静态资源） |

## 扫描规则

| ruleId | 规则名 | 风险等级 |
| --- | --- | --- |
| `SQL_CONCAT` | SQL 语句字符串拼接 | HIGH |
| `HARDCODED_SECRET` | 硬编码密码或密钥 | HIGH |
| `PATH_TRAVERSAL` | 路径穿越风险 | HIGH |
| `SENSITIVE_PRINT` | 控制台打印敏感信息 | MEDIUM |
| `STRING_COMPARE` | 字符串用 `==` 比较（空指针 / 引用比较风险） | MEDIUM |
| `RESOURCE_LEAK` | 资源未关闭（流、连接、Statement 等） | MEDIUM |
| `LOG_INJECTION` | 日志直接拼接变量 | MEDIUM |
| `HARDCODED_HOST` | 写死本地地址或端口 | LOW |

所有规则实现 `com.codeguard.rule.Rule` 接口并标注 `@Component`，Spring 自动收集到 `List<Rule>` 中，新增规则无需改动扫描器代码。

## 系统架构与扫描流程

```
POST /api/scan
   │  写入 scan_task（PENDING），提交到后台线程池，立即返回 taskId
   ▼
ScanTaskRunner（@Async("scanExecutor")）
   │  PENDING → RUNNING
   │  CodeScanner 遍历全部 Rule，基于 JavaParser AST 找出问题
   │  逐条调用 LlmClient 生成 AI 修复建议，写入 scan_issue
   ▼
   SUCCESS / FAILED（异常时写 errorMsg）
   │
前端每 1.2s 轮询 GET /api/tasks/{id}，状态为终态后渲染问题卡片
```

目录分层：

- `controller` 接口层：`ScanController`
- `service` 业务层：`ScanService`（任务提交、详情查询）、`ScanTaskRunner`（异步执行）
- `scanner` 扫描引擎：`CodeScanner`、`ScanResult`
- `rule` 规则定义与 `rule.impl` 下 8 个规则实现
- `llm` 大模型客户端：`LlmClient`
- `entity` / `mapper` 实体与 MyBatis-Plus Mapper
- `config` 线程池配置 `AsyncConfig`
- `exception` 全局异常处理：`GlobalExceptionHandler`、`NotFoundException`

## 接口说明

| 方法 | 路径 | 说明 |
| --- | --- | --- |
| `POST` | `/api/scan` | 提交扫描。请求体 `{"fileName": "UserService.java", "code": "..."}`，`fileName` 可选；返回 `{"taskId": 12, "status": "PENDING"}` |
| `GET` | `/api/tasks` | 最近 20 条扫描任务 |
| `GET` | `/api/tasks/{id}` | 任务详情：`{"task": {...}, "issues": [...]}`，问题按行号升序 |
| `GET` | `/` | 演示页面（`static/index.html`） |

错误响应示例（任务不存在时）：

```json
{
  "code": 404,
  "message": "任务 999 不存在",
  "timestamp": "2026-12-22T22:50:43.127"
}
```

![统一错误响应](docs/images/error.png)

`src/main/api-test.http` 中附有 18 条 IDEA HTTP Client 测试用例，覆盖 8 条规则的正反样例与任务查询。

## 快速开始

### 1. 环境要求

- JDK 17
- Maven 3.9+
- MySQL 8.0（本地 3306 端口）
- （可选）DeepSeek API Key，不配置也能运行，只是没有 AI 修复建议

### 2. 初始化数据库

执行 `sql/schema.sql`，会创建数据库 `code_guard` 及 `user`、`scan_task`、`scan_issue` 三张表。

### 3. 配置环境变量

项目通过环境变量读取敏感配置，不写死在代码里：

| 环境变量 | 必填 | 说明 |
| --- | --- | --- |
| `DB_PASSWORD` | 是 | MySQL root 密码 |
| `LLM_API_KEY` | 否 | DeepSeek API Key |
| `LLM_BASE_URL` | 否 | 默认 `https://api.deepseek.com/v1` |
| `LLM_MODEL` | 否 | 默认 `deepseek-chat` |

在 IDEA 的 Run Configuration 中配置 Environment variables，或在终端中设置后启动。

### 4. 启动

```bash
mvn spring-boot:run
```

启动后浏览器打开 <http://localhost:8080/>，点击「填入示例代码」→「开始扫描」，等待几秒即可看到 4 条问题及 AI 修复建议。

## 项目结构

```
code-review-platform
├── pom.xml
├── sql/schema.sql                     # 建库建表脚本
├── docs/images/                       # 项目截图
└── src/main
    ├── api-test.http                  # IDEA HTTP Client 接口测试用例
    ├── java/com/codeguard
    │   ├── CodeReviewApplication.java
    │   ├── config/AsyncConfig.java
    │   ├── controller/ScanController.java
    │   ├── entity/                    # ScanTask、ScanIssue
    │   ├── exception/                 # GlobalExceptionHandler、NotFoundException
    │   ├── llm/LlmClient.java
    │   ├── mapper/                    # ScanTaskMapper、ScanIssueMapper
    │   ├── rule/                      # Rule 接口、Issue 记录类
    │   │   └── impl/                  # 8 条规则实现
    │   ├── scanner/                   # CodeScanner、ScanResult
    │   └── service/                   # ScanService、ScanTaskRunner
    └── resources
        ├── application.yml
        └── static/index.html          # 演示页面
```

## 后续可扩展方向

- 用户注册登录（BCrypt 加密），扫描任务关联 `user_id`
- 支持上传 `.java` 源文件扫描
- 补充单元测试（JUnit 5）与接口文档（SpringDoc OpenAPI）
- 规则配置化：按规则开关或风险等级过滤