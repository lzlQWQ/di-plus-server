---
name: di-plus-migrations
description: 在 di-plus-server 新增或接管 MySQL 版本、同步全量快照、升级字典或菜单、验证 Flyway 历史和交接开发库时使用。仅调整页面展示或查询业务数据时无需使用。
---

# DiPlus 主库版本交接

从后端仓库根目录操作，先读 `.project-rules/persistence-and-sql.md`、`sql/mysql/README.md` 与 `sql/mysql/migration/README.md`。字段或权限范围变化同时检查两端的 `.project-rules/field-permission.md`。沿用用户明确的数据库、数据范围和操作授权。仅获准提供 SQL 时不要写入用户库。

## 设计变更

- 核实分支最新版本和目标库当前版本。历史迁移文件保持原内容。将结构、字典、菜单按依赖分为独立的 `sql/mysql/migration/versions/VyyyyMMdd.NN__short_name.sql`，同步领域文档，链接真实脚本。避免引入样本、备份或任何默认角色授权。
- 新增菜单时核对前后端权限码及父页面。分类内添加共享选项要校验操作、业务字段和行范围。参考 `docs/02-业务领域/产品领域/产品领域表结构设计.md` 的“款号字典及授权”。
- 有全量快照变动时，同时更新 `di_plus.sql`、迁移目录内的 `Migrate.VERSIONS`、`LegacySchema.detect` 和 `verify.ps1`。旧底座样本要排除新索引等已经包含在快照中的对象。历史文件名单与新版本扫描范围不能重叠。

## 验证与交接

1. 在独立库用 `./sql/mysql/migration/verify.ps1` 检查全新初始化、存量接管、部分安装、历史校验失败及重复升级。额外检查本次变更影响的真实旧值、唯一性和授权。日志只报告数量或差异，不输出凭据。
2. 依迁移说明通过进程环境提供连接，执行 `mvn -f sql/mysql/migration/pom.xml compile exec:java` 查看只读状态。先核实实际库和备份。未接管时只对已完成的版本执行一次 `baseline`。已接管的库直接 `validate`，按用户授权决定是否执行 `up`。不要用全量脚本覆盖存量库。
3. 任何一步失败立即停止依赖它的写入。对照实际结构、脚本和历史记录核实中断位置，特别注意 MySQL DDL 隐式提交。不要为通过校验改写历史或移除失败记录。
4. 交接时说明版本起止、脚本位置、备份位置、实际执行的库、重复执行结果及授权差异，明确仍需管理员手动配置的权限。

## 启动迁移交接

本机仅 dev 环境已接入启动检查。按[开发服务启动](../../../sql/mysql/migration/README.md#开发服务启动)核对实际目标、锁、备份、校验文件和再次启动结果。命令行与启动共享脚本。分支合入前再次检查版本、SQL 内容和对象是否重复，不修改已发布历史。
