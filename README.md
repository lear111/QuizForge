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

Sprint 0 工程初始化已完成。后端已具备可独立构建、测试和启动的 Spring Boot 基线，前端已具备可独立开发、测试、构建和预览的 Vue SPA 基线。业务功能将在后续任务中建设。[后端源码](backend/) · [前端源码](frontend/)

Docker 本地开发配置、架构测试和 GitHub Actions 已纳入工程基线。Sprint 0 整体验收已覆盖 Windows x64 原生开发与运行、Linux x64 原生 CI 构建与测试，以及 `linux/amd64` 容器构建与运行。[整体验收 Issue #23](https://github.com/lear111/QuizForge/issues/23)

后续一次性云端复验中，macOS Intel 和 macOS ARM64 通过原生构建、测试、JAR 启停和 Chrome Headless 页面渲染，Linux ARM64 通过原生容器构建和 Compose 冒烟验证。结果仅覆盖所记录的源码和托管环境。物理 Mac、交互式桌面及 Linux ARM64 浏览器未验证。[复验 Issue #25](https://github.com/lear111/QuizForge/issues/25) · [最终 Actions 运行](https://github.com/lear111/QuizForge/actions/runs/47245986698) · [平台验证范围](.github/README.md#平台兼容性验证记录)

## 参与开发

研发协作流程见 [CONTRIBUTING.md](CONTRIBUTING.md)，真实使用与人工验收见[功能验收规范](docs/testing/README.md)，自动化检查和 `main` 保护见 [CI 说明](.github/README.md)。

账号与身份认证的需求、接口与验收步骤见 [F-027](docs/requirements/F-027.md)、[OpenAPI 契约](docs/api/auth.openapi.json)和[验收用例](docs/testing/acceptance/F-027.md)。

### Docker 本地验证

使用运行 Linux 容器的 Docker Engine 28.0 或更新版本，以及支持 `docker compose` 命令的 Docker Compose v2 或兼容的更新版本。Docker Engine 28.0 起修复了同一局域网可访问绑定到本机地址的已知问题。先用 `docker version` 和 `docker compose version` 确认 daemon 与 Compose 可用。首次构建需要访问 Docker Hub、Ubuntu 软件源、Maven Central 和 npm 包仓库。

在仓库根目录将 `.env.example` 复制为本地 `.env`，填入两个独立生成的数据库密码。MySQL 端口仅在 Compose 网络内可达。首次验收使用 `--no-cache` 检查两个应用镜像，并另外运行下文的真实 MySQL 集成测试。

```sh
docker compose config --quiet
docker compose build --no-cache
docker compose up -d
docker compose ps
docker compose logs backend frontend
curl -i http://127.0.0.1:8080/
curl -i http://127.0.0.1:8081/
```

Windows PowerShell 中可使用 `curl.exe`。后端根路径预期返回 HTTP 404。浏览器打开 `http://127.0.0.1:8081/` 后，访客应进入登录页。NGINX 将 `/api/v1/` 转发给后端。Compose 使用回环 HTTP 和本地开发 Cookie 配置。

两个应用端口默认只绑定 `127.0.0.1`。若提示端口已占用，在 `.env` 中设置可用的应用端口，再执行 `docker compose config --quiet` 和 `docker compose up -d`。

使用 `docker compose down` 停止并清理当前 Compose 项目的容器和网络，账号数据保存在 MySQL 数据卷中。专用验收项目可在取证结束后使用 `docker compose down --volumes` 销毁测试库。

Dockerfile 中的 digest 指向多架构镜像索引，由 Docker 选择对应的 Linux 镜像。四个镜像索引均包含 `linux/amd64` 和 `linux/arm64`。本地整体验收使用 `linux/amd64`，`linux/arm64` 的构建和运行已在原生托管 Runner 上另行验证。前端运行镜像采用 NGINX 官方维护的 unprivileged 稳定版，在高位端口以非 root 身份提供 `dist/` 静态文件和 SPA 回退。[ARM64 容器复验日志](https://github.com/lear111/QuizForge/actions/runs/47245986698/job/144749278973)

### 后端

在当前终端将 `JAVA_HOME` 指向 Eclipse Temurin 21 LTS JDK 目录，并将该 JDK 的 `bin` 目录放在 `PATH` 前面。首次构建需要访问 Maven Central，Wrapper 会下载并校验锁定的 Maven 3.9.16。

在仓库根目录进入 `backend/`，检查版本并构建。`clean verify` 执行架构检查并生成可执行 JAR。连接 Docker 后，增加 `-Pmysql-integration` 运行由 Testcontainers 管理的 MySQL 集成测试。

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

默认 HTTP 端口为 8080，后端根路径返回 HTTP 404。启动前通过环境变量设置 `QUIZFORGE_DB_URL`、`QUIZFORGE_DB_USER` 和 `QUIZFORGE_DB_PASSWORD`，连接专用的 MySQL 8.4 库。Flyway 在启动时应用未执行的迁移。本机仅使用回环 HTTP 时，可设置 `QUIZFORGE_SESSION_COOKIE_SECURE=false`，其余环境默认使用 Secure Cookie。按 `Ctrl+C` 停止应用。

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

Vite 的开发和预览模式默认将 `/api/v1/` 转发到 `http://127.0.0.1:8080`，可通过 `QUIZFORGE_API_TARGET` 改用候选后端。端到端测试使用独立测试数据库，先运行 `pnpm exec playwright install chromium --only-shell`，然后设置 `QUIZFORGE_E2E_URL` 为候选前端地址并执行 `pnpm run e2e`。
