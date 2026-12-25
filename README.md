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

## 数据库初始化

初始化脚本位于 `sql/mysql/`：

1. 创建数据库 `di_plus`（字符集 `utf8mb4`，排序规则 `utf8mb4_0900_as_cs`）。
2. 全新空库导入 [`sql/mysql/di_plus.sql`](sql/mysql/di_plus.sql)（快照 20261223.07 共 66 张表，含 19 张产品表、默认根部门「总公司」与超级管理员 `admin`）。启动服务前，请备份目标库，核对已执行的版本，按版本顺序手动执行尚未应用的[增量 SQL](sql/mysql/migration/versions/)。仓库档案另按 [MySQL 升级说明](sql/mysql/README.md) 核对 compatibility 下的建表和菜单脚本。当前增量至 `20261225.02`，见[申购与转单权限验收](docs/02-业务领域/申购与转单权限验收.md)、[采购与生产单据](docs/02-业务领域/采购与生产单据.md)、[衣智业务档案对照与验收](docs/02-业务领域/衣智业务档案对照与验收.md)和[往来单位引用与待办](docs/02-业务领域/往来单位领域/档案引用与后续依赖.md)。
   客户、工艺、单据带入与删除保护的现状见[全功能联动审计](docs/02-业务领域/全功能联动审计.md)。
   仓库和货位、质检出入库、订单用量、BOM、生产及应付流程见[仓储与生产执行](docs/02-业务领域/仓储与生产执行.md)。
3. 表结构归档见 [`docs/01-全局架构/数据库表结构总览.md`](docs/01-全局架构/数据库表结构总览.md) 与 [`docs/02-业务领域/系统管理领域/系统管理领域表结构设计.md`](docs/02-业务领域/系统管理领域/系统管理领域表结构设计.md)。
4. 如需启用定时任务调度中心，另行建库导入 [`sql/mysql/xxl-job/3.4.2/tables_xxl_job.sql`](sql/mysql/xxl-job/3.4.2/tables_xxl_job.sql)。

## 仓库档案

在隔离环境按 [MySQL 升级说明](sql/mysql/README.md) 核对仓库建表兼容脚本与 20261224.17 菜单增量，仅执行未安装的部分。菜单不自动授予普通角色。重新登录，在角色或个人权限中配置仓库查询、操作范围及字段动作，再从「基础档案 → 仓库档案」或「档案管理 → 仓库档案」建仓并维护直属库位。

[结构与索引](docs/02-业务领域/基础档案领域/基础档案领域表结构设计.md) · [客户默认仓与建仓](docs/02-业务领域/客户领域/客户领域表结构设计.md) · [物料货位](docs/02-业务领域/物料领域/面辅料与款号操作指南.md) · [使用与验收](docs/02-业务领域/衣智业务档案对照与验收.md)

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

## 菜单、权限与开放平台

[开放平台接入指南](docs/02-业务领域/开放平台接入指南.md) · [演示数据覆盖与核对](sql/mysql/demo.md) · [菜单及开放平台升级](sql/mysql/README.md#菜单及开放平台升级)

[开放平台逐接口示例](docs/02-业务领域/开放接口/README.md) 按业务分类和模块查找，包含每个授权操作的输入、返回样例与权限要求。

### 本地运行与重新打包

本地以 JAR 启动时，先构建完整的 Spring Boot 包，再从独立副本启动。避免对正在运行的 `target` 包执行覆盖，JVM 延迟加载类时可能出现 `NoClassDefFoundError`。在后端仓库根目录的 PowerShell 中运行以下命令，保留本机现有环境变量及启动选项。

```powershell
$jar = & ./scripts/Get-RuntimeJar.ps1
java -Duser.timezone=Asia/Shanghai -jar "$jar"
```

[运行包检查脚本](scripts/Get-RuntimeJar.ps1) 验证启动类和款号字典类，按内容摘要保存独立副本。新版本校验通过后再更换进程，启动后检查款号档案的计量单位、季节、系列等选项与详情回显。旧版本仅在确认无进程使用后清理。

## 档案页面设计

[配置、授权、接口示例与扩展规范](docs/02-业务领域/档案页面设计.md) · [数据库增量与验收](sql/mysql/README.md#档案页面设计与按钮通知)
