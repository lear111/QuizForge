# QuizForge

QuizForge 是一个面向学习者、备考用户和题库创作者的在线学习与刷题平台，旨在将题库管理、在线练习、学习反馈与 AI 辅导整合为完整的学习体验。

## 产品目标

- 为用户提供便捷的题库获取、组织和练习体验。
- 支持多样化题型、作答、评分、考试及学习记录。
- 结合 AI 提供与学习内容和作答状态相关的个性化辅导。
- 建立安全、稳定、可维护、可持续演进的多用户在线平台。

## 规划中的核心能力

| 能力 | 概述 |
| --- | --- |
| 用户与权限 | 账号管理、身份认证、访问控制与数据隔离 |
| 题库管理 | 题库创建、组织、浏览、导入、发布与共享 |
| 在线练习 | 题目展示、作答、草稿保存、提交与考试 |
| 评分与反馈 | 作答评估、结果反馈与历史记录 |
| AI 学习辅导 | 结合题目内容与学习状态提供问答和讲解 |
| 题型扩展 | 支持多样化题型及其专属交互 |

上述内容为初始产品方向，不代表已实现的功能；具体需求、交付范围和验收标准以后续正式需求文档为准。

## 项目状态

当前处于项目初始化阶段（Sprint 0）。[backend/](backend/) 已具备可独立构建、测试和启动的 Spring Boot 基线。[frontend/](frontend/) 已具备可独立开发、测试、构建和预览的 Vue SPA 基线。业务功能将在后续任务中建设。

本项目将从零建立研发基线，逐步完成产品需求、技术设计、工程基础设施及业务功能建设，支持多人协作、持续集成与迭代交付。

## 参与开发

研发协作流程见 [CONTRIBUTING.md](CONTRIBUTING.md)。

### 后端

在当前终端将 `JAVA_HOME` 指向 Eclipse Temurin 21 LTS JDK 目录，并将该 JDK 的 `bin` 目录放在 `PATH` 前面。首次构建需要访问 Maven Central，Wrapper 会下载并校验锁定的 Maven 3.9.16。

在仓库根目录进入 `backend/`，检查版本并构建。`clean verify` 会运行测试并生成可执行 JAR。

Windows PowerShell

```powershell
cd backend
.\mvnw.cmd -v
.\mvnw.cmd clean verify
```

Linux 或 macOS

首次运行 `./mvnw`（包括 `./mvnw -v`）前，确认 `PATH` 中有 `unzip`，以及 `sha256sum` 或 `shasum` 中的任意一个。Wrapper 下载锁定的 Maven ZIP 后，先校验其 SHA-256，再用 `unzip` 解包。

```sh
cd backend
./mvnw -v
./mvnw clean verify
```

开发时在 `backend/` 执行 `spring-boot:run`，Windows 使用 `.\mvnw.cmd spring-boot:run`，Linux 或 macOS 使用 `./mvnw spring-boot:run`。

构建后，在 `backend/` 启动可执行 JAR。

```sh
java -jar target/quizforge-backend-0.1.0.jar
```

默认 HTTP 端口为 8080。当前尚无业务路由，访问 `http://localhost:8080/` 会返回 HTTP 404。按 `Ctrl+C` 停止应用。

### 前端

使用 `frontend/.node-version` 指定的 Node.js 24 LTS（24.23.0）与 `frontend/package.json` 锁定的 pnpm 11.29.0，并确保当前终端可以调用它们。首次安装需要访问 npm 包仓库。

从仓库根目录进入 `frontend/`，检查版本并使用锁文件安装依赖。

```sh
cd frontend
node --version
pnpm --version
pnpm install --frozen-lockfile
```

在 `frontend/` 执行 `pnpm run dev`，打开终端显示的本地地址。按 `Ctrl+C` 停止开发服务器。

在 `frontend/` 检查类型、代码和格式，运行测试并生成 `dist/`。

```sh
pnpm run typecheck
pnpm run lint
pnpm run format:check
pnpm run test
pnpm run build
```

构建后在 `frontend/` 执行 `pnpm run preview`，打开终端显示的本地地址预览 `dist/`。按 `Ctrl+C` 停止预览服务器。
