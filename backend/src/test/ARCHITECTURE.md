# 后端架构测试

在 `backend/` 运行 `.\mvnw.cmd clean verify`（PowerShell）或 `./mvnw clean verify`（Unix）。架构测试由 Maven Surefire 随应用上下文测试执行。Spring Modulith Core 由 `2.1.3` BOM 管理，ArchUnit `1.4.2` 与 Core 所使用的版本一致。两者均在 `test` 作用域。

## 生产扫描

`BackendArchitectureTests` 从 `QuizForgeApplication` 的编译输出导入类，以应用根包检测模块。它先核对编译输出中的每个项目类均位于应用根包或其子包，再核对所有直属业务模块包均被发现，并报告检测数量。该包归属规则只检查导入的项目类。交付时生产代码只有启动类，模块数为 0。独立的编译型样例验证规则的正反结果，样例位于 `src/test/java/io/github/lear111/architecturefixtures/`，在应用根包和生产制品之外。

## 新增模块

1. 首个生产模块需要声明注解时，以现有 BOM 管理的 `spring-modulith-api` 作为编译依赖。Core 与 ArchUnit 继续留在测试作用域。
2. 在应用根包下增加业务包。用模块根的 `package-info.java` 声明 `@ApplicationModule(allowedDependencies = {})`，或填写 `"<目标模块标识> :: api"` 形式的精确允许项。模块保持 `CLOSED`。
3. 需要跨模块公开契约时，在该模块的 `api/package-info.java` 声明 `@NamedInterface("api")`，并把公开契约放在 `api` 下。模块根仅放 `package-info.java`，各业务类型按职责放入 ADR 指定的层。应用根的显式装配例外与业务模块根的包声明规则分别检查。

## ADR-006-01 验证矩阵

| 约束 | 测试与判定 |
| --- | --- |
| §3.3 项目类包归属 | `rejectsCompiledProjectTypeOutsideApplicationRoot` 将根包外的编译型项目样例交给生产规则入口，断言错误包含包归属规则和样例类名。 |
| §3.3 模块可发现、封闭、显式依赖 | `BackendArchitectureTests` 核对真实模块集合。`rejectsInvalidModuleDeclaration` 验证缺失声明、开放模块、默认依赖、模块级宽泛许可、缺少命名 API 和内部类型被命名导出时的错误原因。 |
| §3.3 跨模块契约与无环 | `allowsExplicitDependencyOnNamedApi` 通过真正的 `ApplicationModules.verify()`。`rejectsInvalidCrossModuleDependency` 验证内部类型、未允许的命名 API 和环分别触发 Modulith 对应的违规。 |
| §3.3 模块根只保留包声明 | `rejectsPublicModuleRootType` 与 `rejectsPackagePrivateBusinessTypeAtModuleRoot` 分别验证公开类型及引用领域仓储的非公开业务类型均被同一根包规则拒绝，错误包含违规类名。 |
| §3.1–3.2 层级方向 | `allowsDeclaredLayerEdgesAndApplicationRootAssembly` 验证合法层级与应用根装配。`rejectsForbiddenLayerDependency` 断言 API 泄露泛型中的领域类型，application 依赖 web 或 infrastructure，domain 越层或跨模块，infrastructure 反向依赖 web，web 绕过 application，业务层反向依赖应用根装配时的源和目标。`rejectsUnclassifiedLayer` 检查未归层类型。 |
| §3.1 领域独立 | `rejectsFrameworkTypesInDomain` 分别用 Spring、Servlet、JDBC 类型验证框架依赖规则。规则也拦截列出的持久化、ORM、Web 与校验框架包前缀。 |

应用根装配可连接实现和接口。生产测试目前只允许启动类 `QuizForgeApplication` 位于应用根包。后续确需新增根包装配类型时，逐一声明并评审其职责。`rejectsUnapprovedTypeAtApplicationRoot` 验证未显式列出的类型会被拒绝。业务层反向依赖装配仍受规则约束。数据归属、事务语义、反射访问、运行时行为和业务不变量仍需代码评审及相应测试。引入新的基础设施框架时，补充对应包前缀和反例。
