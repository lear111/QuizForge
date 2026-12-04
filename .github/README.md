# QuizForge 持续集成

[`CI`](workflows/ci.yml) 在目标为 `main` 的 PR、推送到 `main` 及手动运行时执行。GitHub 托管的 `ubuntu-24.04` 并行运行 `Backend`、`Frontend`、`Docker` 三项检查，包括只改文档的 PR。从 Actions 的 **CI → Run workflow** 选择分支可手动复验。

| 检查 | 验证内容 |
| --- | --- |
| `Backend` | Temurin Java 21，执行 `clean verify -Pmysql-integration`，包括架构约束和 Testcontainers MySQL 集成测试 |
| `Frontend` | 使用 `.node-version` 和 `packageManager` 指定的版本，冻结安装、类型检查、lint、格式检查、组件测试和生产构建 |
| `Docker` | 无缓存构建两个应用镜像并启动隔离 MySQL，核对 HTTP、静态文件、SPA 回退、运行身份和端口，再用 Chromium 验证认证流程 |

后端根路径的预期 404 用于确认服务在监听。按[功能验收规范](../docs/testing/README.md)分别记录浏览器实际使用、适用的人工功能验收、代码评审和维护者合并授权。基础设施 PR 记录其适用验证以及业务功能验收不适用的原因。

## 平台兼容性验证记录

Sprint 0 工程初始化已完成整体验收，覆盖 Windows x64 原生开发与运行、Linux x64 原生 CI 构建与测试，以及 `linux/amd64` 容器构建与运行。[T06.7 整体验收 Issue #23](https://github.com/lear111/QuizForge/issues/23)

后续在三个 GitHub 标准托管 Runner 上按原生架构执行了一次性复验。最终候选为 `c978d46cbe51fc977cbbb5726000f6f246d90f37`，验证的工程源码为 `82395a3567ee0fe73bb6a38102a8d60092bffb92`。候选与源码基线的差异仅为任务分支上的临时工作流。常规 CI 的范围仍以本文开头列出的检查为准。[复验 Issue #25](https://github.com/lear111/QuizForge/issues/25) · [最终 Actions 运行](https://github.com/lear111/QuizForge/actions/runs/47245986698)

| 环境 | 实测范围与结果 | 证据 |
| --- | --- | --- |
| macOS Intel · `macos-15-intel` · macOS 15.7.9 · `x86_64` | 原生 Temurin 21.0.12.1+1 和 Node.js `darwin/x64`。Maven Wrapper SHA-256 校验和 `clean verify` 通过。前端冻结安装、类型检查、lint、格式检查、测试和构建通过。JAR 启动、预期 HTTP 404、优雅停止和监听关闭通过。Chrome Headless 实际渲染 Vite dev 和 preview 页面。 | [Intel job 日志](https://github.com/lear111/QuizForge/actions/runs/47245986698/job/144749279044) |
| macOS ARM64 · `macos-15` · macOS 15.8.2 · `arm64` | 原生 Temurin 21.0.13.1+2 和 Node.js `darwin/arm64`。同样通过 Wrapper 校验、后端和前端全套检查及构建、JAR 启停及 HTTP 检查，并通过 Chrome Headless 渲染 Vite dev 和 preview 页面。 | [ARM64 macOS job 日志](https://github.com/lear111/QuizForge/actions/runs/47245986698/job/144749278689) |
| Linux ARM64 · `ubuntu-24.04-arm` · Ubuntu 24.04.5 LTS · `aarch64` | 在原生 Docker Engine 上无缓存构建，两个镜像均为 `linux/arm64`，且容器内均核对为 `aarch64`。镜像构建中执行了后端及前端检查。Compose 验证了 HTTP、SPA 回退、静态资源状态及 MIME、非 root UID、回环端口绑定和资源清理。 | [ARM64 Docker job 日志](https://github.com/lear111/QuizForge/actions/runs/47245986698/job/144749278973) |

最终运行的三个 job 各通过 35 项后端测试和 1 项前端测试。首次运行因临时工作流的浅检出无法读取 `HEAD^`，三个 job 均在构建前失败。改为完整检出并核对源码祖先及变更范围后，复验通过。[首次运行日志](https://github.com/lear111/QuizForge/actions/runs/47245807176) · [评审记录](https://github.com/lear111/QuizForge/issues/25#issuecomment-7398464625)

macOS 结果限于指定托管 VM 中的原生运行和 Chrome Headless 冒烟，未覆盖物理 Mac、交互式桌面或其他 macOS 版本。Linux ARM64 结果限于所述 Runner 上的容器构建、运行和 HTTP 冒烟，未覆盖 Linux ARM64 浏览器或其他 Linux 发行版。业务功能人工验收不适用于本次工程兼容性复验。

## Windows 和 macOS 原生复验

复验时可在待验证提交的独立检出上执行下列步骤。按[项目 README](../README.md)准备原生 Temurin 21，将 `JAVA_HOME` 和 `PATH` 指向该 JDK，并使用候选提交的 `frontend/.node-version` 和 `frontend/package.json` 指定的 Node.js 和 pnpm。macOS 需要 `unzip` 和 `sha256sum` 或 `shasum`。以下命令从仓库根目录执行。

### Windows PowerShell 7

```powershell
$ErrorActionPreference = 'Stop'
$PSNativeCommandUseErrorActionPreference = $true
git rev-parse HEAD
Set-Location backend
java -version
.\mvnw.cmd --version
.\mvnw.cmd --batch-mode clean verify
Set-Location ../frontend
node --version
pnpm.cmd --version
pnpm.cmd install --frozen-lockfile
pnpm.cmd run typecheck
pnpm.cmd run lint
pnpm.cmd run format:check
pnpm.cmd run test
pnpm.cmd run build
```

### macOS

```sh
set -e
git rev-parse HEAD
cd backend
java -version
./mvnw --version
./mvnw --batch-mode clean verify
cd ../frontend
node --version
pnpm --version
pnpm install --frozen-lockfile
pnpm run typecheck
pnpm run lint
pnpm run format:check
pnpm run test
pnpm run build
```

复验时分别记录提交、操作系统和架构、工具链版本、执行结果和未验证项。Windows、macOS 原生验收需在对应系统单独执行。

<a id="main-保护提案"></a>

## main 保护现状

`main` 已启用精确匹配的分支保护。配置和阻断效果见 [Issue #20 的保护验收报告](https://github.com/lear111/QuizForge/issues/20#issuecomment-7386045026)。

- **Require a pull request before merging** 已启用，单人阶段必需独立批准人数为 `0`。适用的人工验收由维护者实际执行或核对授权验收人的结果，并在 PR 中确认。
- **Require status checks to pass before merging** 和 **Require branches to be up to date before merging** 均已启用。必需检查为 `Backend`、`Frontend`、`Docker`，来源限定为 GitHub Actions（App ID `15368`）。
- 管理员受同一保护规则约束，强制推送与删除分支均已禁用。常规恢复通过修复或回退 PR 完成。
- 如果配置错误导致正常恢复路径受阻，由维护者记录影响并单独批准最小且临时的规则调整。恢复后复查实际配置和合并阻断效果，并保留记录。

[临时 PR #22](https://github.com/lear111/QuizForge/pull/22) 已记录失败候选的 `BLOCKED` 状态和修复候选的 `CLEAN` 状态，随后关闭。日常验收在当前 PR 核对必需检查、候选 SHA 和最新 `main`，并单独记录代码评审、适用的人工功能验收及维护者合并授权。

参考 [GitHub 分支保护设置](https://docs.github.com/en/repositories/configuring-branches-and-merges-in-your-repository/managing-protected-branches/about-protected-branches)。
