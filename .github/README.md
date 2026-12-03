# QuizForge 持续集成

[`CI`](workflows/ci.yml) 在目标为 `main` 的 PR、推送到 `main` 及手动运行时执行。GitHub 托管的 `ubuntu-24.04` 并行运行 `Backend`、`Frontend`、`Docker` 三项检查，包括只改文档的 PR。工作流进入默认分支后，可从 Actions 的 **CI → Run workflow** 选择分支复验。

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

## main 保护提案

待 #18 合并并完成最新 `main` 的集成复验后，维护者可单独批准以下精确匹配 `main` 的分支保护配置。

- 启用 **Require a pull request before merging**。单人阶段不启用必需独立批准人数。适用的人工验收由维护者实际执行或核对授权验收人的结果，并在 PR 中确认。
- 启用 **Require status checks to pass before merging** 和 **Require branches to be up to date before merging**。选定实测成功的 `Backend`、`Frontend`、`Docker`，将来源限定为 GitHub Actions。
- 启用 **Do not allow bypassing the above settings**，覆盖维护者。保留禁止强制推送和删除分支的设置。常规恢复通过修复或回退 PR 完成。
- 如果配置错误导致正常恢复路径受阻，由维护者记录影响并单独批准最小且临时的规则调整。恢复后复查实际配置和合并阻断效果，并保留记录。

启用后，用独立的临时 PR 验证失败检查会阻止合并，再在该 PR 修复并确认通过后的检查状态。临时 PR 保持不合并。保留配置、候选 SHA、运行链接和 GitHub 合并状态作为验收证据。

参考 [GitHub 分支保护设置](https://docs.github.com/en/repositories/configuring-branches-and-merges-in-your-repository/managing-protected-branches/about-protected-branches)。
