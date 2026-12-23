# DiPlus MySQL 初始化与增量脚本说明

本目录维护 DiPlus 后端通用底座的 MySQL 8.x 全量初始化脚本与存量升级增量脚本，默认数据库名为 `di_plus`（字符集 `utf8mb4`，排序规则 `utf8mb4_0900_as_cs`）。

## 版本管理

使用[独立迁移工具](migration/README.md)查看版本、登记基线、核验历史和升级。首次接管前先检查现状。下方手工步骤用于核对历史安装和排障，已纳入版本管理的库只通过迁移工具升级。全量初始化、XXL-JOB 和测试样本均不在增量扫描范围内。

## 脚本清单

| 文件路径 | 用途 |
| :--- | :--- |
| `di_plus.sql` | DiPlus 底座主库全量结构与初始化数据（共 54 张表：12 张系统管理表 + 25 张公共支撑表 + 17 张产品表），包含 `DROP TABLE` 删表语句，仅用于全新空库 |
| `261221_字段级权限.sql` | 存量库增量建表脚本：新增 `role_field_permission`、`user_direct_permission` 两张授权表（初始为空，不含删表语句） |
| `261221_字段级权限_菜单.sql` | 存量库增量菜单脚本：向 `menu` 登记 `system:user:permission:update`（「个人授权」）与 `system:role:field:update`（「字段权限」），不插入 `role_menu` |
| `261222_款号管理.sql` | 存量库新增 17 张产品表，含建档部门。与产品领域分册的同名文件相同，只执行一次 |
| `261222_款号管理_字典.sql` | 7 个产品字典目录，无预设业务选项 |
| `261222_款号管理_菜单.sql` | 款号管理目录、6 个页面及操作，不预授权 |
| `migration/versions/V20261223.01__partner_tables.sql` | 往来单位首期增量建表：11 张启用表（不含 `partner_supplier_certificate` 及后置表，无删表语句） |
| `migration/versions/V20261223.02__partner_dictionaries.sql` | 往来单位 17 个空字典目录（含加工厂专管目录 `partner_factory_type`，不含证书字典与 `dict_data`） |
| `migration/versions/V20261223.03__partner_menus.sql` | 往来单位目录、4 个页面及 80 个操作（含目录共用银行目录操作，不含分类导入及暂缓操作，不预授权） |
| `xxl-job/3.4.2/tables_xxl_job.sql` | XXL-JOB 3.4.2 调度中心官方建表脚本（按需部署定时任务调度中心时导入） |

## 底座表清单（37 张）

### 系统管理（12 张）

- `department`：部门表（树形结构，内置默认根部门 `id=1`「总公司」）
- `user`：后台用户表（归属 `department_id`，内置默认超级管理员 `admin`）
- `position`：职务表
- `role`：角色表（内置系统管理员角色 `ADMIN`）
- `menu`：菜单与权限表（含系统管理、部门管理、字段级权限操作与支撑模块基础菜单）
- `role_menu`：角色菜单关联表
- `role_data_scope`：角色数据权限范围表（支持全部、本部门、本部门及以下、指定部门、仅本人）
- `role_field_permission`：角色字段授权表（按角色与字段动作维护查看、修改权限，初始为空）
- `user_role`：用户角色关联表
- `user_direct_permission`：用户直接授权表（按用户单独维护菜单/操作、数据范围与字段动作授权，初始为空）
- `user_group`：用户组表
- `user_group_member`：用户组成员表

### 公共支撑（25 张）

- 配置与字典：`config`、`dict`、`dict_data`
- 审计与日志：`operate_log`、`login_log`、`error_log`、`data_change_log`、`password_log`、`login_fail`
- 文件与消息：`file`、`business_message`、`mail_template`、`feedback`
- 文档与更新日志：`help_doc`、`help_doc_catalog`、`help_doc_relation`、`help_doc_view_record`、`change_log`
- 通用基础设施：`code_generator_config`、`serial_number`、`serial_number_record`、`reload_item`、`reload_result`、`heart_beat_record`、`table_column`

表结构详细归档见 [`docs/01-全局架构/数据库表结构总览.md`](../../docs/01-全局架构/数据库表结构总览.md) 与 [`docs/02-业务领域/系统管理领域/系统管理领域表结构设计.md`](../../docs/02-业务领域/系统管理领域/系统管理领域表结构设计.md)。

## 执行前核对要求

执行任何脚本前，请由人工先完成以下核对后再自行导入，切勿直接对未备份的线上库执行变更：

1. **备份确认**：已对目标数据库完成可恢复备份，确认当前连接指向目标实例与 `di_plus` 库。
2. **父节点确认（尚未安装字段权限菜单的存量库）**：查询 `menu` 表核对有效父页面节点 `menu_no = 'USER'`（基线 `id = 4`）与 `menu_no = 'ROLE'`（基线 `id = 7`）；若目标库历史 ID 偏离基线，停止升级，另行审阅适配方案，不修改已发布脚本。
3. **权限码确认（尚未安装字段权限菜单的存量库）**：核对 `menu` 表中尚未登记 `system:user:permission:update`、`system:role:field:update` 权限码，避免重复登记。

## 全新空库初始化步骤

> 警告：`di_plus.sql` 包含 `DROP TABLE IF EXISTS` 删表语句，**仅允许在全新空库导入**，禁止对存量库执行。

1. 创建数据库：
   ```sql
   CREATE DATABASE IF NOT EXISTS `di_plus` DEFAULT CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_as_cs;
   ```
2. 导入 `di_plus.sql`。
3. 导入后核查：54 张表完整存在，`role_field_permission`、`user_direct_permission` 为空，两项新增操作已登记且未写入 `role_menu`，随后由管理员登录后台手工配置字段与个人授权。
4. 按[首次接管](migration/README.md#首次接管)核对并登记基线，执行后续版本。
5. 如需启用分布式任务调度，另行建库导入 `xxl-job/3.4.2/tables_xxl_job.sql`。

## 存量库升级步骤（字段级权限）

1. 完成数据库备份与上述父节点、权限码核实。
2. 先执行建表脚本 `261221_字段级权限.sql`，创建 `role_field_permission` 与 `user_direct_permission`。
3. 暂停后台及其他入口对 `menu` 表的写入，在同一数据库连接中顺序执行 `261221_字段级权限_菜单.sql`（脚本内按 `COALESCE(MAX(id), 0)` 初始化并逐项递增主键，不插入 `role_menu`）。
4. **中断恢复注意**：若执行过程中发生中断，必须先查询 `information_schema.tables` 与 `menu` 表核对已生效语句，仅手动补齐未生效部分，**严禁整份重放**脚本。
5. **导入后核对**：确认原有角色、成员、菜单与数据范围关系未被改动，两张新表为空，且 `system:user:permission:update`、`system:role:field:update` 已正确挂载在 `USER`、`ROLE` 页面下且未预授给任何角色，再按需手工授予管理员及业务角色权限。
6. 版本切换时的旧节点停服、旧缓存隔离以及回退前的受控入口停用检查，请遵循本次交付的验收与切换清单（见需求计划 T9 章节）。


## 款号管理存量升级

备份后确认尚无 `product_*` 表、`product_*` 字典和 `PRODUCT_*` 菜单。先执行建表，再在同一会话按顺序执行字典及菜单增量。新库已包含以上内容，请勿重跑。已有审阅稿旧表的库须先核对建档部门及历史归属，禁止直接覆盖。

[产品表清单与分版本 SQL](../../docs/02-业务领域/产品领域/产品领域表结构设计.md#款号管理-sql-与版本)包含 7 张基础表及 10 张款号关联表。请分别配置页面、操作、数据范围及字段授权。款号选用基础资料需对应查询权限，人员和字典选择依赖既有用户、字典读取权限。

## 往来单位首期增量升级

往来单位首期不修改全量快照 `di_plus.sql`（基线 `20261222.03`），全新空库导入 `di_plus.sql` 并登记基线 `20261222.03` 后，同样通过[迁移工具](migration/README.md)顺序执行下列三个版本，避免重放。完整字段定义、索引与旧数据迁移核对见[往来单位领域表结构设计](../../docs/02-业务领域/往来单位领域/往来单位领域表结构设计.md#开发顺序与验收)。

| 版本 | SQL 文件 | 说明 |
| :--- | :--- | :--- |
| `20261223.01` | [`V20261223.01__partner_tables.sql`](migration/versions/V20261223.01__partner_tables.sql) | 固定 11 张启用表：`partner_category`、`partner_archive`、`partner_archive_category`、`partner_factory`、`partner_factory_type`、`partner_factory_line`、`partner_supplier`、`partner_supplier_pay_type`、`partner_bank`、`partner_account`、`partner_attachment`（不建 `partner_supplier_certificate` 及其余 14 张后置表；附件表首期仅接供应商） |
| `20261223.02` | [`V20261223.02__partner_dictionaries.sql`](migration/versions/V20261223.02__partner_dictionaries.sql) | 17 个空字典目录（`partner_factory_type` 为加工厂专管目录，由通用字典隔离；不含证书字典，不预插 `dict_data`） |
| `20261223.03` | [`V20261223.03__partner_menus.sql`](migration/versions/V20261223.03__partner_menus.sql) | 目录 `PARTNER_ROOT`、4 个页面（`PARTNER_FACTORY_CATEGORY`、`PARTNER_SUPPLIER_CATEGORY`、`PARTNER_FACTORY`、`PARTNER_SUPPLIER`）及 80 个操作（银行目录 3 项挂在目录共用；取消分类导入，不含暂缓操作，不写入 `role_menu`） |

### 核对与恢复步骤

1. **升级前核对**：完成可恢复备份，暂停后台对 `dict` 和 `menu` 表的并发写入；确认目标库尚未建立 `partner_*` 表、未登记同名 `partner_*` 字典编码和 `PARTNER_*` / `partner:*` 菜单权限码。若目标库已手工安装过部分 26 表审阅稿，先停下比对实际表和索引差异，禁止直接执行迁移。
2. **分步升级与核验**：按[迁移工具](migration/README.md#后续升级)逐条执行 `status` →（未接管库在确认结构与基线一致后显式 `baseline`）→ `validate` → `up` → `status` → 再次 `up`。升级后核对：
   - 业务与底座表合计 65 张（54 张基线表 + 11 张往来单位表，不含 `partner_supplier_certificate`），`flyway_schema_history` 另计；
   - 11 张表的生成列、索引和唯一键与 `V20261223.01__partner_tables.sql` 一致；
   - `dict` 新增 17 条 `partner_*` 目录且 `dict_data` 未新增记录；
   - `menu` 新增 1 目录、4 页面、80 操作，原有 `role_menu` 授权记录完全不变；
   - 再次执行 `up` 时 `本次执行版本数 0`。
3. **中断与恢复**：若建表、字典或菜单增量执行中断，立即停写并保存失败日志及 `flyway_schema_history` 状态，优先从升级前备份恢复并复核原因后再重新升级；或经审阅比对 `information_schema.tables`、`dict`、`menu` 实际落地差异制定定向修复版本。**严禁整份重放、手工改写成功记录或清空 `flyway_schema_history`**。
4. **权限与存量资料**：升级脚本不预授角色、个人权限或数据范围，须由管理员按业务角色逐项授权；存量历史档案按[旧数据迁移](../../docs/02-业务领域/往来单位领域/往来单位领域表结构设计.md#旧数据迁移)核实来源、映射、账户锁和文件后另行迁入。
