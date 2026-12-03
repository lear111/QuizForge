# QuizForge 持续集成

[`CI`](workflows/ci.yml) 在目标为 `main` 的 PR、推送到 `main` 及手动运行时执行。GitHub 托管的 `ubuntu-24.04` 并行运行 `Backend`、`Frontend`、`Docker` 三项检查，包括只改文档的 PR。从 Actions 的 **CI → Run workflow** 选择分支可手动复验。

| 检查 | 验证内容 |
| --- | --- |
| `Backend` | Temurin Java 21，使用仓库 Maven Wrapper 执行 `clean verify`，包括架构约束测试 |
| `Frontend` | 使用 `.node-version` 和 `packageManager` 指定的版本，冻结安装、类型检查、lint、格式检查、组件测试和生产构建 |
| `Docker` | 检查 Compose 配置并无缓存构建两个镜像。在独立 Compose 项目中核对 HTTP、静态文件、SPA 回退、运行身份及端口绑定，随后清理项目 |

后端根路径的预期 404 用于确认服务在监听。按[功能验收规范](../docs/testing/README.md)分别记录浏览器实际使用、适用的人工功能验收、代码评审和维护者合并授权。基础设施 PR 记录其适用验证以及业务功能验收不适用的原因。

## Windows 和 macOS 原生复验

T06.7 可在待验收提交的独立检出上执行下列步骤。按[项目 README](../README.md)准备原生 Temurin 21，将 `JAVA_HOME` 和 `PATH` 指向该 JDK，并使用候选提交的 `frontend/.node-version` 和 `frontend/package.json` 指定的 Node.js 和 pnpm。macOS 需要 `unzip` 和 `sha256sum` 或 `shasum`。以下命令从仓库根目录执行。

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

T06.7 验收时分别记录提交、操作系统和架构、工具链版本、执行结果和缺失项。常规 CI 的 Linux 任务覆盖 Linux 原生构建与容器 smoke test。Windows、macOS 原生验收需在对应系统单独执行。

<a id="main-保护提案"></a>

## main 保护现状

`main` 已启用精确匹配的分支保护。配置和阻断效果见 [Issue #20 的保护验收报告](https://github.com/lear111/QuizForge/issues/20#issuecomment-7386045026)。

- **Require a pull request before merging** 已启用，单人阶段必需独立批准人数为 `0`。适用的人工验收由维护者实际执行或核对授权验收人的结果，并在 PR 中确认。
- **Require status checks to pass before merging** 和 **Require branches to be up to date before merging** 均已启用。必需检查为 `Backend`、`Frontend`、`Docker`，来源限定为 GitHub Actions（App ID `15368`）。
- 管理员受同一保护规则约束，强制推送与删除分支均已禁用。常规恢复通过修复或回退 PR 完成。
- 如果配置错误导致正常恢复路径受阻，由维护者记录影响并单独批准最小且临时的规则调整。恢复后复查实际配置和合并阻断效果，并保留记录。

[临时 PR #22](https://github.com/lear111/QuizForge/pull/22) 已记录失败候选的 `BLOCKED` 状态和修复候选的 `CLEAN` 状态，随后关闭。日常验收在当前 PR 核对必需检查、候选 SHA 和最新 `main`，并单独记录代码评审、适用的人工功能验收及维护者合并授权。

参考 [GitHub 分支保护设置](https://docs.github.com/en/repositories/configuring-branches-and-merges-in-your-repository/managing-protected-branches/about-protected-branches)。
