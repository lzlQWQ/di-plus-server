# DiPlus 服务端（di-plus-server）

`di-plus-server` 是 **DiPlus** 通用后台底座服务端工程，基于 **Java 21 + Spring Boot 3 + MyBatis-Plus + Sa-Token + Redis + MySQL 8** 构建，提供开箱即用的组织部门、后台用户、角色菜单、数据权限（基于部门模型）及公共支撑能力，可直接作为新业务系统的基础服务端骨架。

## 模块结构

| 模块 | Maven 坐标 | 职责 |
| :--- | :--- | :--- |
| `di-plus-server` | `com.diluxue.diplus:di-plus-server:0.0.1` | 父聚合 POM，统一管理依赖版本与 Java 21 编译配置 |
| `di-plus-base` | `com.diluxue.diplus:di-plus-base:0.0.1` | 公共基础设施（统一响应/异常/JSON 序列化/加解密/安全/缓存/分页/代码生成器）与公共支撑服务实现（`com.diluxue.diplus.base`） |
| `di-plus-boot` | `com.diluxue.diplus:di-plus-boot:0.0.1` | 应用启动入口（`DiPlusApplication`）、系统管理模块（部门、用户、岗位、角色、菜单、数据权限、用户组、登录认证）、支撑管理端控制器与业务扩展目录（`com.diluxue.diplus.boot`） |

## 核心底座能力

- **认证与权限**：单一管理端认证体系（`/admin/**` + `StpAdminUtil`），支持验证码、三级等保安全策略、会话撤销与接口权限校验（`@SaCheckPermission`）。
- **组织部门与数据权限**：内置树形部门管理（`/admin/department/**`），用户归属部门并支持按本部门及下级部门筛选；角色数据权限支持 `ALL`（全部）、`DEPARTMENT`（本部门）、`DEPARTMENT_AND_SUB`（本部门及以下）、`CUSTOM_DEPARTMENTS`（指定部门）、`ME`（仅本人）。
- **公共支撑（`/admin/support/**`）**：参数配置、数据字典、文件上传与存储、操作日志/登录日志/错误日志/数据变更日志统一审计、站内消息、邮件模板、帮助文档、更新日志、意见反馈、单据编号、心跳监控、热加载、代码生成器、表格列配置、防重复提交与 Excel 导入导出。
- **分布式任务调度骨架**：保留 `xxl-job-core` 依赖及 `XxlJobConfiguration` / `XxlJobProperties`（默认执行器名 `di-plus-boot`，默认关闭 `xxl.job.executor.enabled=false`，按需开启）。

## 文档与数据库

[整体架构和领域文档](docs/README.md) · [旧衣智差异续办与未完成清单](docs/02-业务领域/旧衣智差异续办与未完成清单.md) · [业务扩展与操作核对](docs/02-业务领域/README.md#业务扩展与操作核对) · [业务自动化与表格](docs/02-业务领域/README.md#业务自动化与表格) · [订单任务与品质采购联动](docs/02-业务领域/README.md#订单任务与品质采购联动) · [制单执行、排期与核算](docs/02-业务领域/README.md#制单执行与排期核算) · [制单、领料与预付等六组业务](docs/02-业务领域/README.md#制单领料与预付联动) · [业务联动功能清单](docs/02-业务领域/README.md#业务联动功能清单) · [表结构](docs/01-全局架构/数据库表结构.md) · [MySQL 安装与升级](sql/mysql/README.md) · [演示数据](sql/mysql/demo/demo.md) · [开放平台](docs/03-开放平台/开放平台接入指南.md)

新库先导入全量基线，存量库须核对已应用的版本和兼容分支。应用启动前按 MySQL 说明完成所需升级。

[档案页面设计与授权](docs/02-业务领域/系统管理领域/档案页面设计.md) · [动态字段与通知接口](docs/03-开放平台/档案动态字段与按钮通知.md) · [相关增量与验收](sql/mysql/README.md#档案页面设计与按钮通知)

## 环境要求与构建测试

- **JDK**：Java 21
- **Maven**：3.9+
- **中间件**：MySQL 8.x、Redis 6.x+

常用命令：

```powershell
# 编译并运行全部纯单元测试（自动跳过 @Tag("integration") 集成测试）
mvn test

# 打包构建
mvn package -DskipTests

# 结构与支撑契约校验
node scripts/check-framework-contracts.mjs all
```

## 工程规范

服务端编码规范、RESTful 契约、SQL 与数据权限接入指南、审计日志与防重规范见 [`AGENTS.md`](AGENTS.md) 及 `.project-rules/` 目录。

## 本地运行与重新打包

本地以 JAR 启动时，先构建完整的 Spring Boot 包，再从独立副本启动。避免对正在运行的 `target` 包执行覆盖，JVM 延迟加载类时可能出现 `NoClassDefFoundError`。在后端仓库根目录的 PowerShell 中运行以下命令，保留本机现有环境变量及启动选项。

```powershell
$jar = & ./scripts/Get-RuntimeJar.ps1
java -Duser.timezone=Asia/Shanghai -jar "$jar"
```

[运行包检查脚本](scripts/Get-RuntimeJar.ps1) 验证启动类和款号字典类，按内容摘要保存独立副本。新版本校验通过后再更换进程，启动后检查款号档案的计量单位、季节、系列等选项与详情回显。旧版本仅在确认无进程使用后清理。

## 共享开发数据库

默认 dev 连接 36.212.142.58:3307 的 di_plus，要求 TLS 加密。Redis 沿用同一份 dev 配置的 36.212.142.58:6379、DB 3。启动时检查本地环境和运行参数中是否仍有旧的 spring.datasource 或 spring.data.redis 覆盖项。切换不同数据库时使用隔离的 Redis 缓存并重新登录。测试脚本、批量造数、压测和还原演练请显式指定隔离库，不要写入共享开发库。上传文件内容仍依赖文件存储，数据库中的索引不包含文件本体。
