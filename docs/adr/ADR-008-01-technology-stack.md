# ADR-008-01：确定前后端基础技术栈

- 状态：Accepted（2026-12-03，维护者批准；工程尚待实施）
- 日期：2026-12-03
- 关联任务：[Issue #8](https://github.com/lear111/QuizForge/issues/8)
- 关联决策：[ADR-006-01：采用模块化单体与轻量级 DDD](ADR-006-01-modular-monolith.md)

本 ADR 定义技术选型与版本基线，不代表依赖已安装或工程已通过验证。

## 1. 背景与选型原则

QuizForge 由个人维护，采用功能驱动的增量开发方式。技术选型应兼顾稳定性、开发效率、可测试性和长期维护成本，支持人工与 AI Agent 交替开发。

优先选择仍受维护的稳定版本、成熟生态和可重复构建方式。不为了预期需求提前安装依赖；不采用 SNAPSHOT、alpha、beta、RC 等预发布版本作为正式基线。

## 2. 后端技术栈

| 类别 | 选型 / 初始版本基线 | 引入时机 |
| --- | --- | --- |
| JDK | Eclipse Temurin 21 LTS | 工程初始化 |
| 应用框架 | Spring Boot 4.1.3 | 工程初始化 |
| HTTP 服务 | Spring MVC、Bean Validation | 工程初始化 |
| 构建 | Maven 3.9.x、Maven Wrapper | 工程初始化 |
| 基础测试 | JUnit Jupiter、Mockito（Spring Boot 依赖管理） | 工程初始化 |
| 模块化验证 | Spring Modulith 2.1.3 | 架构测试建设 |
| 层级依赖验证 | ArchUnit（与 Modulith 兼容的稳定版本） | 架构测试建设 |
| 数据库 | MySQL 8.4 LTS | 首个持久化需求 |
| 持久化 | MyBatis-Plus 3.5.18，使用 Spring Boot 4 专用 Starter | 首个持久化需求 |
| 结构迁移 | Flyway（与 MySQL 及 Boot 兼容的版本） | 与数据库同步引入 |
| 数据库集成测试 | Testcontainers（MySQL 容器） | 与数据库同步引入 |
| 认证授权 | Spring Security（Spring Boot 依赖管理） | 首个身份、权限相关需求，业务端点对外开放前确定访问控制 |
| 运行状态 | Spring Boot Actuator，限制暴露范围 | 健康检查或部署需要时 |

### 2.1 理由和备选方案

- Java 21 与 Java 25 均为 LTS；选择 Java 21 作为成熟、熟悉的运行基线。后续通过受控升级迁移，不以新语法为唯一升级理由。
- Spring Boot 4.2.0 已于 2026 年 11 月发布，4.1.3 已完成数轮补丁维护。初始采用 4.1.3，并与同系列 Spring Modulith 2.1.3 配合。持续关注维护期限及安全更新。
- Maven 相较引入另一套构建体系更符合现阶段维护成本。Spring MVC 优先于全局响应式架构；流式 AI 接口的实现方式按具体需求确定。
- MySQL 8.4 LTS 提供事务与关系约束。MyBatis-Plus 有成熟的 SQL 与 CRUD 支持，相较引入 JPA 实体及其持久化生命周期，更便于显式控制 SQL。领域模型保持框架独立；MyBatis-Plus 实体、Mapper 和仓储实现留在 infrastructure。
- MyBatis-Plus 官方提供 mybatis-plus-spring-boot4-starter；不重复引入其他 MyBatis Starter。具体与 Boot 4.1.3、MySQL 驱动、Flyway 的依赖组合须通过工程测试确认。

## 3. 前端技术栈

采用 Vue 单页应用（SPA），初期不引入 SSR 或独立 Node.js 生产服务。用户操作密集的学习与题库场景适合客户端交互；公开页面如有 SEO 或首屏需求再单独评估。

| 类别 | 选型 / 初始版本基线 | 引入时机 |
| --- | --- | --- |
| 开发运行时 | Node.js 24 LTS | 工程初始化 |
| 包管理 | pnpm 11.x | 工程初始化 |
| 框架 | Vue 3.5.46、Composition API | 工程初始化 |
| 语言 | TypeScript 6.x，开启 strict | 工程初始化 |
| 构建 | Vite 8.4.x | 工程初始化 |
| 类型检查 | vue-tsc | 工程初始化 |
| 代码质量 | ESLint、Prettier | 工程初始化 |
| 单元测试 | Vitest 5.x | 工程初始化 |
| 组件测试 | Vue Test Utils 2.x | 首个需要测试的组件 |
| 路由 | Vue Router 5.x | 初始页面与路由需要时 |
| 状态管理 | Pinia 3.x | 出现跨组件共享状态需求时 |
| UI 组件 | Element Plus 2.14.x | 首个需要通用 UI 组件的页面 |
| HTTP 请求 | Axios 1.x | 首个 HTTP API 调用 |
| 端到端测试 | Playwright | 首个可执行的跨端业务流程 |

Vue 3 与 TypeScript 是既定的开发方向；相较更换 React 等技术体系，继续采用 Vue 可降低学习和迁移成本。Node.js 24 与 26 均为 LTS，选用较成熟的 24。Vite 8、Vitest 5 和 pnpm 11 的已公开运行时要求与 Node.js 24 相容；Vue 插件、vue-tsc、TypeScript 及其他依赖的完整组合仍须实际安装、类型检查、构建和测试验证。

### 3.1 前端组织原则

```text
frontend/src/
├── app/           # 应用入口、路由与全局配置
├── features/      # 按业务能力逐步组织页面、组件、API、类型及状态
└── shared/        # 无特定业务归属的公共组件和基础设施
```

app 负责装配 feature 与 shared。feature 可依赖 shared；feature 之间仅在确有需要时通过明确的公开接口协作，不直接访问内部实现；shared 不反向依赖 app 或 feature。简单功能不强制拆出所有子目录，不在前端照搬后端 DDD 分层。

## 4. 仓库组织与接口边界

采用单仓库组织（Monorepo），后端和前端独立构建，不引入额外的 Monorepo 编排框架。

```text
QuizForge/
├── backend/
├── frontend/
├── docs/
├── .github/
├── README.md
├── CONTRIBUTING.md
└── AGENTS.md
```

上述是目标目录，不代表已创建。前后端业务变更可在同一 PR 协调需求、实现、接口与测试；使用版本化 HTTP API 契约，不共享后端内部领域实体。常规接口采用 HTTP/JSON；OpenAPI 在实际接口建设时引入，流式传输、认证方式及生产代理部署方案另行按需确定。

## 5. 版本管理与工程验证

- 本 ADR 记录重要技术选型和初始版本基线。Maven Wrapper、pom.xml、前端 package.json、pnpm-lock.yaml 及运行时版本配置是实际构建版本的权威来源，不在 ADR 重复维护全部依赖补丁版本。
- 初始化时解析并固定满足基线的稳定版本；Spring 生态依赖优先由 BOM 管理，避免无必要的单独覆盖。提交前端锁文件，CI 使用冻结锁文件安装；统一开发与 CI 的运行时版本。
- 后端先建立可构建的应用和基础测试，再验证 Modulith、ArchUnit 的架构规则。数据库依赖引入时验证迁移、事务与真实 MySQL 集成测试，不以 H2 代替 MySQL 兼容性证明。
- 前端初始化须实际执行依赖安装、类型检查、lint、测试及生产构建，核验 Vue、Vite 插件、TypeScript 和测试工具的兼容性。
- 安全与补丁升级在 Issue/PR 中记录并验证；常规兼容升级无需新 ADR，替换核心技术或突破已确认的架构约束时重新作出决策。若版本组合无法验证，记录冲突并请求维护者确认调整方案，不静默替换技术栈。

## 6. 暂不引入

Redis、消息队列、搜索引擎、向量数据库、Spring AI 或其他模型 SDK、富文本编辑器、数学公式渲染、白板、容器编排等均不作为工程初始化的前置依赖。确有功能或运行需求时再选型、引入及验证。

本次不创建工程、不安装依赖、不配置 CI，不决定认证会话机制、具体业务模块或生产部署拓扑。决策批准与工程实施分别验收。

## 参考资料

- [Spring Boot 4.1 系统要求](https://docs.spring.io/spring-boot/4.1/system-requirements.html)
- [Spring Boot 4.1.3 发布公告](https://spring.io/blog/2026/11/20/spring-boot-4-1-3-available-now/)
- [Spring Modulith 2.2 / 2.1.3 / 2.0.10 发布公告](https://spring.io/blog/2026/11/19/spring-modulith-2-2-ga-2-1-3-and-2-0-10-released/)
- [MyBatis-Plus 安装与 Starter](https://baomidou.com/en/getting-started/install/)
- [MySQL 8.4 发布模型](https://dev.mysql.com/doc/refman/8.4/en/mysql-releases.html)
- [Eclipse Temurin 支持计划](https://adoptium.net/support/)
- [Node.js 版本维护状态](https://nodejs.org/en/about/previous-releases)
- [Vue 变更记录](https://github.com/vuejs/core/blob/main/CHANGELOG.md)
- [TypeScript 6.0 发布公告](https://devblogs.microsoft.com/typescript/announcing-typescript-6-0/)
- [Vite 发布与支持版本](https://vite.dev/releases)
- [Vite 8 运行时要求](https://vite.dev/blog/announcing-vite8.html)
- [pnpm 安装与 Node.js 兼容性](https://pnpm.io/installation)
- [Vitest 5 迁移与运行时要求](https://vitest.dev/guide/migration/)
- [Vue Router 5 迁移说明](https://router.vuejs.org/guide/migration/v4-to-v5)
