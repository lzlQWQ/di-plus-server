# DiPlus MySQL 初始化与增量脚本说明

本目录维护 DiPlus 后端通用底座的 MySQL 8.x 全量初始化脚本与存量升级增量脚本，默认数据库名为 `di_plus`（字符集 `utf8mb4`，排序规则 `utf8mb4_0900_as_cs`）。

## 版本管理

当前分支已移除开发环境启动迁移工具。备份后按下方清单逐份执行尚未应用的增量。已有库先核对历史记录及实际表结构，避免重放。全量初始化、XXL-JOB 和测试样本独立执行。

## 脚本清单

| 文件路径 | 用途 |
| :--- | :--- |
| `di_plus.sql` | DiPlus 底座主库全量结构与初始化数据（共 66 张表：12 张系统管理表 + 25 张公共支撑表 + 19 张产品表 + 10 张物料表），包含 `DROP TABLE` 删表语句，仅用于全新空库 |
| `261221_字段级权限.sql` | 存量库增量建表脚本：新增 `role_field_permission`、`user_direct_permission` 两张授权表（初始为空，不含删表语句） |
| `261221_字段级权限_菜单.sql` | 存量库增量菜单脚本：向 `menu` 登记 `system:user:permission:update`（「个人授权」）与 `system:role:field:update`（「字段权限」），不插入 `role_menu` |
| `261222_款号管理.sql` | 存量库新增 17 张产品表，含建档部门。与产品领域分册的同名文件相同，只执行一次 |
| `261222_款号管理_字典.sql` | 7 个产品字典目录，无预设业务选项 |
| `261222_款号管理_菜单.sql` | 款号管理目录、6 个页面及操作，不预授权 |
| [款号字典升级](migration/README.md#款号字典升级检查) | 20261222.04～06，字典键索引、主题分类和新增操作 |
| `migration/versions/V20261223.08__partner_tables.sql` | 往来单位首期增量建表：11 张启用表（不含 `partner_supplier_certificate` 及后置表，无删表语句） |
| `migration/versions/V20261223.09__partner_dictionaries.sql` | 往来单位 17 个空字典目录（含加工厂专管目录 `partner_factory_type`，不含证书字典与 `dict_data`） |
| `migration/versions/V20261223.10__partner_menus.sql` | 往来单位目录、4 个页面及 80 个操作（含目录共用银行目录操作，不含分类导入及暂缓操作，不预授权） |
| `migration/versions/V20261223.11__remove_partner_supplier_inline_edit_menu.sql` | 停用并逻辑删除供应商列表行内编辑操作项 `partner:supplier:rows`（供应商列表改为全表只读，统一由详情表单保存） |
| `migration/versions/V20261223.19__customer_tables.sql` | 客户档案增量建表与加工厂单一事实源约束：新建 `customer_archive`、`customer_brand` 2 张表，并在 `partner_factory` 追加 `active_customer_id`、`uk_active_customer` 与 `chk_factory_gen_customer`（无删表语句） |
| `migration/versions/V20261223.20__customer_dictionaries.sql` | 客户档案 13 个空字典目录（复用 4 个既有 `partner_*` 目录，不预插 `dict_data`） |
| `migration/versions/V20261223.21__customer_menus.sql` | 在 `PARTNER_FACTORY` 所属目录（兼容 `PARTNER_ROOT` 与改名后的 `ARCHIVE_ROOT`）下新增「客户档案」页面与 18 项操作，在 `PARTNER_FACTORY` 下补充 `partner:factory:genCustomer`（共 19 项操作，含前置唯一性与冲突核验，不写入 `role_menu`） |
| `migration/versions/V20261223.22__process_tables.sql` | 工序档案增量建表：新建 `process_group`、`process_category`、`process_operation`、`process_operation_part`、`process_part`、`process_outsource` 共 6 张表（每表非主键索引 `<= 5`，无删表语句） |
| `migration/versions/V20261223.23__process_menus.sql` | 工序档案目录与操作权限：复用或新建一级目录 `ARCHIVE_ROOT` → 二级目录 `ARCHIVE_PROCESS_ROOT` → 4 个页面（工序组档案、工序档案、外发工序、部位档案）及 44 项操作权（含前置唯一性与冲突核验，不写入 `role_menu`） |
| `migration/versions/V20261224.26__archive_tech_route_control_tables.sql` | 产品基础档案、款工艺路线与物料超数控制建表增量：新建 `product_suit_part`、`product_craft_category`、`product_craft`、`product_size_part_category`、`product_size_part`、`product_size_part_value`、`product_item_route_header`、`product_item_route`、`material_overage_control` 共 9 张表（每表非主键索引 `<= 5`，无删表语句） |
| `migration/versions/V20261224.27__archive_tech_route_control_menus.sql` | 产品基础档案、款工艺路线与物料超数控制目录与权限：优先复用 `ARCHIVE_ROOT` / `PRODUCT_ROOT` / `BASIC_ROOT`（缺失时兜底新建），新增 5 个页面与 51 项操作权（含 `product:route:delete`，前后端权限码一致，不写入 `role_menu`） |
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
3. 导入后核查：66 张表完整存在，`role_field_permission`、`user_direct_permission` 为空，两项新增操作已登记且未写入 `role_menu`，随后由管理员登录后台手工配置字段与个人授权。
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

[产品表清单与分版本 SQL](../../docs/02-业务领域/产品领域/产品领域表结构设计.md#款号管理-sql-与版本)包含 7 张基础表及 10 张款号关联表。请分别配置页面、操作、数据范围及字段授权。款号选用基础资料和人员需要相应查询权。款号字典按字段权限选择，八类共用新增操作。旧库请按[字典升级检查](migration/README.md#款号字典升级检查)执行 20261222.04～06。


## 物料管理

在 `20261222.06` 上顺序执行 `20261223.01` 至 `20261223.07`，新库按 `20261223.07` 接管。暂停字典和菜单写入，先备份并确认 `product_unit` 字典有效。详见[物料领域表结构设计](../../docs/02-业务领域/物料领域/物料领域表结构设计.md)。不自动调整现有角色。

`20261223.04` 将既有的 `material_rule` 改名为 `archived_material_rule`，仅供升级库留档。新库不创建此表。升级前确认归档表名未占用，暂停建档和菜单维护。原面辅料记录标记为自动编码，其他既有档案保留手填来源，编码原值不改。原序列号仅隐藏。新操作不预授，按需分配通用单号查询、档案导入及相应字段权限。

`20261223.06` 扩展面辅料和款号引用。先备份并暂停档案和字典写入。检查 `material_color`、`material_year` 字典键与新表名未被占用，保留现有 `product_season`、`product_unit`。升级会按原有次序拆出规格，把旧颜色文本保留为色号和显示名。核对规格行数、颜色字典和新增操作权限。导出、批量移动分类、辅助单位、年份季节及款号面辅料不预授。见[使用与验收说明](../../docs/02-业务领域/物料领域/面辅料与款号操作指南.md)。

`20261223.07` 将面料和辅料分开授权，增加款号技术资料、用料对应及批量操作。新库共 66 张表。旧“面辅料档案”页面和授权继续用于面料，面料、纱线以外的物料归入辅料，普通账号须单独配置辅料权限。升级前核对自定义物料类型，升级后复核原主面料被判定为辅料的记录。

## 往来单位首期增量升级

**已执行旧版往来单位脚本的库请先停下。** 如果迁移历史中的 `20261223.01～03` 对应往来单位而非物料，或已手工安装往来单位表、字典或菜单，请先备份，核对历史记录与实际结构，单独制定迁移方案。不要直接执行 `up`、重放脚本或改写历史。

往来单位首期不修改全量快照 `di_plus.sql`（基线 `20261223.07`），全新空库导入 `di_plus.sql` 并登记基线 `20261223.07` 后，同样通过[迁移工具](migration/README.md)顺序执行下列四个版本，避免重放。完整字段定义、索引与旧数据迁移核对见[往来单位领域表结构设计](../../docs/02-业务领域/往来单位领域/往来单位领域表结构设计.md#开发顺序与验收)。

| 版本 | SQL 文件 | 说明 |
| :--- | :--- | :--- |
| `20261223.08` | [`V20261223.08__partner_tables.sql`](migration/versions/V20261223.08__partner_tables.sql) | 固定 11 张启用表：`partner_category`、`partner_archive`、`partner_archive_category`、`partner_factory`、`partner_factory_type`、`partner_factory_line`、`partner_supplier`、`partner_supplier_pay_type`、`partner_bank`、`partner_account`、`partner_attachment`（不建 `partner_supplier_certificate` 及其余 14 张后置表；附件表首期仅接供应商） |
| `20261223.09` | [`V20261223.09__partner_dictionaries.sql`](migration/versions/V20261223.09__partner_dictionaries.sql) | 17 个空字典目录（`partner_factory_type` 为加工厂专管目录，由通用字典隔离；不含证书字典，不预插 `dict_data`） |
| `20261223.10` | [`V20261223.10__partner_menus.sql`](migration/versions/V20261223.10__partner_menus.sql) | 目录 `PARTNER_ROOT`、4 个页面（`PARTNER_FACTORY_CATEGORY`、`PARTNER_SUPPLIER_CATEGORY`、`PARTNER_FACTORY`、`PARTNER_SUPPLIER`）及 80 个操作（银行目录 3 项挂在目录共用；取消分类导入，不含暂缓操作，不写入 `role_menu`） |
| `20261223.11` | [`V20261223.11__remove_partner_supplier_inline_edit_menu.sql`](migration/versions/V20261223.11__remove_partner_supplier_inline_edit_menu.sql) | 停用并逻辑删除 `partner:supplier:rows` 行内编辑操作项（供应商列表改为纯只读，统一通过详情表单编辑保存） |
| `20261223.12` | [基础档案明细](migration/versions/V20261223.12__archive_catalog_details.sql) | 新增 20 个可空列，旧档不回填，不自动授权 |
| `20261223.13` | [款色与款码](migration/versions/V20261223.13__style_variant_details.sql) | 新增 9 个可空列，旧档不回填，不自动授权 |
| `20261223.14` | [面辅料规格与多单位](migration/versions/V20261223.14__material_variant_details.sql) | 新增 16 个可空列，旧档不回填，不自动授权 |
| `20261223.15` | [往来单位分类](migration/versions/V20261223.15__partner_category_details.sql) | 新增 3 个可空列，旧档不回填，不自动授权 |
| `20261223.16` | [供应商引用与菜单合流](migration/versions/V20261223.16__reconcile_supplier_reference.sql) | 补齐可空供应商键及索引，停用行内编辑，保留历史手填值。见[引用与待办](../../docs/02-业务领域/往来单位领域/档案引用与后续依赖.md) |
| `20261223.17` | [币种、国家地区、公司档案及菜单](migration/versions/V20261223.17__basic_archives.sql) | 新增 3 张表、基础档案目录、3 个页面、13 个操作，不预授权。见[表设计](../../docs/02-业务领域/基础档案领域/基础档案领域表结构设计.md) |
| `20261223.18` | [基础档案联动与月度汇率](migration/versions/V20261223.18__basic_reference_and_currency_month.sql) | 增加默认币种、所属本位币、地区保护根、3 个导出、公司导入及币种复制，扩大往来单位汇率精度，不预授权 |

新增列和权限范围见[业务档案对照与验收](../../docs/02-业务领域/衣智业务档案对照与验收.md)。开发环境升级后重跑演示脚本可获得独立的夹克、尺码、款色及面料规格样本，重复执行不覆盖手工变更。

### 核对与恢复步骤

1. **升级前核对**：完成可恢复备份，暂停后台对 `dict` 和 `menu` 表的并发写入；确认目标库尚未建立 `partner_*` 表、未登记同名 `partner_*` 字典编码和 `PARTNER_*` / `partner:*` 菜单权限码。若目标库已手工安装过部分 26 表审阅稿，先停下比对实际表和索引差异，禁止直接执行迁移。
2. **分步升级与核验**：按[迁移工具](migration/README.md#后续升级)逐条执行 `status` →（未接管库在确认结构与基线一致后显式 `baseline`）→ `validate` → `up` → `status` → 再次 `up`。升级后核对：
   - 按当前全量快照初始化的库，业务与底座表合计 77 张（66 张基线表 + 11 张往来单位表，不含 `partner_supplier_certificate`），`flyway_schema_history` 另计；
   - 11 张表的生成列、索引和唯一键与 `V20261223.08__partner_tables.sql` 一致；
   - `dict` 新增 17 条 `partner_*` 目录且 `dict_data` 未新增记录；
   - `menu` 新增 1 目录、4 页面、80 操作，原有 `role_menu` 授权记录完全不变；
   - 再次执行 `up` 时 `本次执行版本数 0`。
3. **中断与恢复**：若建表、字典或菜单增量执行中断，立即停写并保存失败日志及 `flyway_schema_history` 状态，优先从升级前备份恢复并复核原因后再重新升级；或经审阅比对 `information_schema.tables`、`dict`、`menu` 实际落地差异制定定向修复版本。**严禁整份重放、手工改写成功记录或清空 `flyway_schema_history`**。
4. **权限与存量资料**：升级脚本不预授角色、个人权限或数据范围，须由管理员按业务角色逐项授权；存量历史档案按[旧数据迁移](../../docs/02-业务领域/往来单位领域/往来单位领域表结构设计.md#旧数据迁移)核实来源、映射、账户锁和文件后另行迁入。

## 客户档案增量升级

如已手工执行过客户档案分支的脚本，请按表、字典和菜单逐项核实，只补缺失的增量，不要按新编号重复执行。

客户档案沿用全量快照 `di_plus.sql` 基线 `20261223.07` 与既有 `.11` 经 `.16` 合流并升级到基础档案 `.18` 的路径，不修改全量初始化脚本与任何已发布版本。原独立迁移工具运行工程已于历史基线中移除，旧 `migration/verify.ps1` 缺少运行依赖不可直接执行，客户档案改用**原生 `mysql` 客户端**在隔离 MySQL 8 测试库或备份后的目标库按序执行并运行 SQL 断言核验，详见[客户领域表结构设计](../../docs/02-业务领域/客户领域/客户领域表结构设计.md)：

| 版本 | SQL 文件 | 说明 |
| :--- | :--- | :--- |
| `20261223.19` | [`V20261223.19__customer_tables.sql`](migration/versions/V20261223.19__customer_tables.sql) | 新建 `customer_archive`（4 个非主键索引、无冗余绑定列）、`customer_brand` 2 张表；在 `partner_factory` 的 `customer_id` 后追加生成列 `active_customer_id = IF(deleted = 0, customer_id, NULL)`、唯一索引 `uk_active_customer` 及 `CHECK` 约束 `chk_factory_gen_customer` |
| `20261223.20` | [`V20261223.20__customer_dictionaries.sql`](migration/versions/V20261223.20__customer_dictionaries.sql) | 新增 13 个 `customer_*` 空字典目录（复用 4 个既有 `partner_*` 目录，不预插 `dict_data`） |
| `20261223.21` | [`V20261223.21__customer_menus.sql`](migration/versions/V20261223.21__customer_menus.sql) | 校验 `PARTNER_FACTORY` 及其所属目录唯一有效、19 条操作权限无重复后，新增 `CUSTOMER_ARCHIVE` 页面与 18 项操作及加工厂 `partner:factory:genCustomer`，不预授 `role_menu` |
| `20261223.22`、`20261223.23` | [工序档案建表和菜单](#工序档案增量升级) | 新增 6 张表、4 个页面和 44 项操作 |
| `20261224.01` | [配送档案建表](migration/versions/V20261224.01__delivery_archives.sql) | 新增运输方式、送货地址、送货公司分类、送货公司和供应商地址 |
| `20261224.02` | [配送档案菜单](migration/versions/V20261224.02__delivery_menus.sql) | 登记 5 个菜单和 35 个操作，不预授角色 |
| `20261224.03` | [采购与生产基础档案](migration/versions/V20261224.03__order_archives.sql) | 合同条款、银行账号、执行标准，含 3 个菜单、21 个操作 |
| `20261224.04` | [采购与生产单据](migration/versions/V20261224.04__trade_orders.sql) | 单头、明细、订单管理目录、3 个页面、45 个操作，见[接入及验收](../../docs/02-业务领域/采购与生产单据.md) |
| `20261224.05` | [三单明细](migration/versions/V20261224.05__order_details.sql) | 生产 PO、款色交付、采购换算和结算字段，旧单新列允许空值 |
| `20261224.06` | [采购分期及费用](migration/versions/V20261224.06__purchase_settlement.sql) | 付款计划、其它费用、注意事项、实收税点和开裁日期 |
| `20261224.07` | [生产订单调整](migration/versions/V20261224.07__po_adjustment.sql) | 申请状态、原因、驳回说明、逐行申请值 |
| `20261224.08` | [生产订单调整操作](migration/versions/V20261224.08__po_adjustment_actions.sql) | 申请、通过、驳回各自授权，按权限键判重，不给既有角色自动授权 |
| `20261224.09` | [生产交付与采购来源](migration/versions/V20261224.09__production_schedule.sql) | 生产岗位、交付计划、采购来源单号与款号快照 |
| `20261224.10` | [生产订单调整历史](migration/versions/V20261224.10__po_history.sql) | 按单据、版本与明细留存每次调整，不能反推已被覆盖的历史 |
| `20261224.11` | [单据选项和采购用量](migration/versions/V20261224.11__order_selection.sql) | 新增单头与采购明细字段，保留历史空值 |
| `20261224.12` | [生产订单独立子表](migration/versions/V20261224.12__production_snapshots.sql) | 订单 BOM、分码尺寸、配比方案和周期节点，按单头范围访问 |
| `20261224.13` | [单据常用字典](migration/versions/V20261224.13__order_choices.sql) | 按编码补缺，保留已有选项与排序 |
| `20261224.14` | [单据图片](migration/versions/V20261224.14__order_pictures.sql) | 图片文件引用、顺序和备注分开控制 |
| `20261224.15` | [采购生产来源](migration/versions/V20261224.15__order_source_binding.sql) | 保留生产版本、明细键和用料行键，旧记录不反推 |
| `20261224.16` | [工序组历史日志](#工序组历史日志) | 将工序组日志迁至 406，保留单据日志编号 401 |
| 兼容脚本（仅未建仓库表时执行） | [仓库和库位建表](migration/compatibility/V20261224.03__warehouse_tables.sql) | 新增五张表和仓库根，补客户默认仓库索引、角色与个人指定仓库列 |
| 兼容脚本（仓库表就绪后执行） | [仓库档案菜单](migration/compatibility/V20261224.17__warehouse_menu.sql) | 在基础档案或档案目录下新增仓库档案、20 项操作与关联手册 |
| `20261224.17` | [订单需求分摊](migration/versions/V20261224.17__material_demand.sql) | 申购类型、可空建议供应商、申购明细键、需求分摊和索引。先做下方历史直采检查 |
| `20261224.18` | [计划与申购菜单](migration/versions/V20261224.18__material_demand_menus.sql) | 3 个页面、30 个操作，不授予现有角色。见[权限及样例](../../docs/02-业务领域/申购与转单权限验收.md) |
| `20261224.19` | [分批执行记录和流水](migration/versions/V20261224.19__supply_execution.sql) | 创建 supply_record、supply_event。订单及相关档案已引用新表，升级后再发代码 |
| `20261224.20` | [执行单据及权限](migration/versions/V20261224.20__supply_menus.sql) | 4 个目录、23 个页面、167 个操作，含 BOM 带入。保留已有角色和个人授权 |
| `20261224.21` | [库存台账](migration/versions/V20261224.21__warehouse_stock.sql) | 单列 1 个页面和 1 项操作。业务单据记录范围与库存仓库授权分开 |
| `20261224.22` | [客户成品仓](migration/versions/V20261224.22__customer_finished_warehouse.sql) | 自动仓关联键和唯一索引，独立登记客户建仓权限 |
| `20261224.23` | [菜单导航布局](migration/versions/V20261224.23__menu_layout.sql) | 12 个一级目录归并至 7 个。依赖工序等 98 个原菜单编码，不重置原有授权 |
| `20261224.24` | [开放平台数据表](migration/versions/V20261224.24__open_api.sql) | 应用、接口、代办、防重、限流和日志共 6 张表 |
| `20261224.25` | [开放平台菜单](migration/versions/V20261224.25__open_api_menu.sql) | 系统管理新增 1 个页面及 10 个操作，不自动授予业务角色 |
| `20261224.26`、`20261224.27` | [产品基础、款工艺路线与物料超数控制](#产品基础款工艺路线与物料超数控制增量升级) | 新增 9 张表、5 个页面与 51 项操作，优先复用 `PRODUCT_ROOT`/`BASIC_ROOT`/`ARCHIVE_ROOT`，不预授角色 |

- **顺序执行与真库断言核验步骤**：
  1. **升级前核对**：完成可恢复备份，暂停后台对 `dict` 与 `menu` 表的并发写入，确认目标库尚未建立 `customer_archive`/`customer_brand`、尚无同名 `customer_*` 字典编码与客户权限码，并记录升级前 `role_menu` 摘要。
  2. **原生 `mysql` 客户端顺序执行**：
     - 全新隔离 MySQL 8 测试库：创建 `di_plus` 库（`utf8mb4` / `utf8mb4_0900_as_cs`）后依次导入 `di_plus.sql`，再按版本升序依次执行 `migration/versions/V20261223.08` 至 `V20261223.21`（均以 `--default-character-set=utf8mb4` 连接，客户端需支持 `DELIMITER` 与存储过程）；
     - 已完成基础档案 `V20261223.18` 的存量库：在同一目标库按序执行 `V20261223.19` → `V20261223.20` → `V20261223.21`。
  3. **升级后 SQL 断言核验**：
     - 业务与底座表合计 82 张（66 张基线表 + 11 张往来单位表 + 3 张基础档案表 + `customer_archive`/`customer_brand` 2 张客户表），`customer_archive` 含 2 个生成列与 4 个非主键索引且无冗余加工厂绑定列；
     - `partner_factory` 存在 `active_customer_id` 生成列、唯一索引 `uk_active_customer`（`non_unique = 0`）与 `CHECK` 约束 `chk_factory_gen_customer`（`ENFORCED`）；
     - `dict` 新增 13 条有效 `customer_*` 目录且对应 `dict_data` 为 `0` 条；
     - `menu` 在 `PARTNER_FACTORY` 所属目录下新增 `CUSTOMER_ARCHIVE` 页面（`/business/customer/list`、`/business/customer/list.vue`）及 18 项成对 `api_perms = web_perms` 操作，在 `PARTNER_FACTORY` 下新增 `partner:factory:genCustomer`（共 19 条，`parent_id = context_menu_id`）；
     - 既有 `role_menu` 授权记录与升级前完全一致。
  4. **中断恢复**：若任一脚本执行失败立即停写，保留错误输出并优先从升级前备份恢复后再排查重试，**严禁整份重放**。

## 工序档案增量升级

工序档案紧接客户档案 `V20261223.21` 顺序追加两个增量版本，不修改全量快照 `di_plus.sql` 与任何已发布版本，不新增字典目录（外发工序直接复用既有 `partner_factory_type` 专管字典），同样改用**原生 `mysql` 客户端**在隔离 MySQL 8 测试库或备份后的目标库按序执行并运行 SQL 断言核验，详见[工序领域表结构设计](../../docs/02-业务领域/工序领域/工序领域表结构设计.md)：

| 版本 | SQL 文件 | 说明 |
| :--- | :--- | :--- |
| `20261223.22` | [`V20261223.22__process_tables.sql`](migration/versions/V20261223.22__process_tables.sql) | 新建 `process_group`、`process_category`、`process_operation`、`process_operation_part`、`process_part`、`process_outsource` 共 6 张表（含生成列活跃唯一索引，每表非主键索引均 `<= 5`，不含删表语句） |
| `20261223.23` | [`V20261223.23__process_menus.sql`](migration/versions/V20261223.23__process_menus.sql) | 前置校验 `ARCHIVE_ROOT` 目录有效（不存在时自动新建、已存在唯一有效目录时直接复用）且 `ARCHIVE_PROCESS_ROOT`、4 个页面编码及 44 项 `process:*` 操作权全局无重复后，挂载 `ARCHIVE_PROCESS_ROOT`、4 页面与 44 项操作（`parent_id = context_menu_id`，`api_perms = web_perms`），不预授 `role_menu` |

- **顺序执行与真库断言核验步骤**：
  1. **升级前核对**：完成可恢复备份，暂停后台对 `menu` 表的并发写入，确认目标库尚未建立 `process_*` 6 张表、`ARCHIVE_ROOT` 为 0 条或 1 条有效目录、尚无 `ARCHIVE_PROCESS_ROOT`/`PROCESS_*` 菜单与 `process:*` 权限码，并记录升级前 `role_menu` 摘要。
  2. **原生 `mysql` 客户端顺序执行**：
     - 全新隔离 MySQL 8 测试库：创建 `di_plus` 库（`utf8mb4` / `utf8mb4_0900_as_cs`）后依次导入 `di_plus.sql`，再按版本升序依次执行 `migration/versions/V20261223.08` 至 `V20261223.23`（均以 `--default-character-set=utf8mb4` 连接，客户端需支持 `DELIMITER` 与存储过程）；
     - 已完成客户档案 `V20261223.21` 的存量库：在同一目标库按序执行 `V20261223.22` → `V20261223.23`。
  3. **升级后 SQL 断言核验**：
     - 业务与底座表合计 88 张（82 张既有表 + 6 张 `process_*` 表），6 张新表均采用 `utf8mb4_0900_as_cs`、无 `AUTO_INCREMENT`、非主键索引均 `<= 5`；
     - 10 个活跃生成列唯一索引（`process_group` 2 个、`process_category` 2 个、`process_operation` 2 个、`process_operation_part` 1 个、`process_part` 2 个、`process_outsource` 1 个）均存在且 `non_unique = 0`；
     - `menu` 存在 2 个有效目录（`ARCHIVE_ROOT` → `ARCHIVE_PROCESS_ROOT`）、4 个有效页面（`PROCESS_GROUP`、`PROCESS_OPERATION`、`PROCESS_OUTSOURCE`、`PROCESS_PART`）及 44 项成对 `api_perms = web_perms` 操作（`parent_id = context_menu_id`）；
     - 既有 `role_menu` 授权记录与升级前完全一致。
  4. **中断恢复**：若任一脚本执行失败立即停写，保留错误输出并优先从升级前备份恢复后再排查重试，**严禁整份重放**。

### 工序组历史日志

升级前暂停写入并备份数据库。已安装工序档案的库请核对 6 张表和菜单，跳过已执行的 `20261223.22`、`20261223.23`。已升级到配送或单据版本但尚未安装工序档案的库，先按上节补齐建表和菜单脚本。

按版本补齐其余增量至 `20261224.15`，再执行 [工序组日志迁移](migration/versions/V20261224.16__process_group_audit_type.sql)。工序组改用 `406`，采购与生产单据继续使用 `401`。执行前后用以下查询核对，迁移后待处理数应为 0，脚本影响行数应等于迁移前的待处理数。若结果不符，保持停写，核对备份和操作记录后再恢复。

```sql
SELECT COUNT(*) AS pending FROM data_change_log AS l
JOIN process_group AS g ON g.id = l.target_data_id
WHERE l.business_type = 401
  AND l.operation IN ('新建工序组档案', '编辑工序组档案', '上移工序组排序', '下移工序组排序', '删除工序组档案');
```

## 开发演示数据

[demo.sql](demo.sql) 独立于全量脚本和增量 SQL。仅在开发或测试库使用。备份目标库并按版本顺序手动执行尚未应用的[增量 SQL](migration/versions/) 至 `20261224.22` 后，选中目标库，用支持 DELIMITER 和存储过程的 MySQL 客户端执行整份脚本。命令行客户端已选库时可执行 `SOURCE C:/code/2026H2/di_plus/di-plus-server/sql/mysql/demo.sql`。需要创建、执行、删除临时演示过程的权限。脚本不含删库、删表或清空业务表命令。

克重换算示例以公斤为采购单位，米为工艺单位。旧脚本曾把两端写反。新版末尾只纠正指定 ID、名称、创建人、版本为 0、未经修改且尚无物料使用的旧样本，存在正向换算时跳过。已手工修改或有引用的记录请先核对，不自动改写。此修正随演示脚本执行，应用启动不会导入或修正演示数据。

验收时，先在“米与厘米”试算 2 米等于 200 厘米，再反向试算 2 厘米等于 0.02 米。切到“克重换算”，方向恢复为公斤到米，数量重置为 1。填入克重 200 g/㎡、幅宽 100 cm，2 公斤应换得 10 米，反向 2 米应换得 0.4 公斤。

- 首次执行以专用 ID 插入。遇主键或唯一键冲突会回滚，检查冲突及残留过程后再运行。成功后以参数 `demo.archive.v7` 识别已导入状态，重复执行不覆盖用户修改。演示数据和业务数据同库时不要单独删除该标记。
- 重新登录以刷新字典。搜索 `DEMO`。查看两个品牌、三种颜色、三个尺码、两种面料、两种辅料、四个款号及十二个 SKU。查看工装夹克的三档用量、套装对照、技术资料和旧价同步。公共单位换算遇到同单位组合会沿用已有记录。
- 示例文件使用文件管理表、本地存储与随服务发布的六张图及一份洗护资料。云存储环境需要另行上传对应文件。SQL 不连接云存储。
- 用户全部停用，角色没有操作授权。部门、岗位、分组、示例字典、配置、消息、帮助、反馈、更新记录及带 DEMO 标记的模拟日志可核查。真实用户的收件箱不会收到演示消息。脚本不造真实会话、心跳、授权、缓存、任务执行结果或安全策略，不改变现有账号。

### 往来单位演示数据

订单扩展示例段使用独立标志 `demo.order.details.1224`，在原三单基础上补充 DEMO-MO-PO、DEMO-FC-PAY、DEMO-AC-PAY。独立标记 `demo.order.snapshots.1224` 补充 DEMO-MO-BOM，含两个 PO、两行用料、三行分码尺寸、三行配比和四个周期节点。新库完整执行后共 7 单、18 行、4 期付款和 2 项费用。

供应商段依赖 `20261223.16`，运行整份 [demo.sql](demo.sql) 前请先升级到 `20261224.22`。第二段使用独立标志 `demo.partner.v11`，补充两家加工厂、供应商、两类分类、生产线、付款方式、虚拟银行和停用的演示账户，另新增多厂款号 `DEMO-KH-PF` 与已关联供应商的面料 `DEMO-ML-PS`。保留手填示例，原档案和授权不变。两段分别提交，旧库缺少 supplier_id 列时跳过第二段。迁移或应用启动均不会导入样本。


### 基础档案演示数据

先备份，核对 `basic_currency`、`basic_country`、`basic_company` 与 `BASIC_ROOT` 等菜单均不存在，再由 MySQL 客户端在 .16 上执行一次 [V20261223.17](migration/versions/V20261223.17__basic_archives.sql)。本分支已移除自动迁移程序。旧库中的 Flyway 历史只反映移除工具前的记录，手工增量以表结构和菜单核对为准，禁止重复执行。确认菜单功能后按需授权并重新登录。

开发库可另执行 [demo.sql](demo.sql)。独立标记 `demo.basic.v17` 控制幂等。5 个币种期间覆盖长期、历史、当期、未来及小数，6 个国家地区包含三级树和产地证，3 家公司包含手填编码、两种凭证方式、双币种、空关联及停用样本。已有本位币时保留原设置。汇率、公司与银行资料均为虚构数据。印章须用测试图片通过文件管理上传。

### 20261223.18 汇率结转、国家地区根与往来单位引用

在 .17 基础上执行 [V20261223.18](migration/versions/V20261223.18__basic_reference_and_currency_month.sql) 一次。执行前备份数据、存储过程、触发器和事件。先确认地区表编号 1 未被旧数据占用、三项 BASIC 菜单各有一个、没有同版本或同名索引。若冲突先核对来源，禁止自动覆盖。MySQL 的 ALTER 会隐式提交，中途失败应暂停应用、用完整备份恢复并核对后重试。不要重复执行 DDL。无额外角色授权。

核查 3 个页面、18 个 basic 操作、地区根 1、默认币种唯一索引、往来单位汇率 decimal(24,10)。开发或隔离环境再执行 demo.sql。标记 demo.basic.v18 限制补种一次，在示例本位币可用时提供上月港币，示例加工厂和供应商的空白关联补充接单公司与币种，示例加工厂补付款公司。全新安装预期 6 条币种期间、7 个地区节点（含根）、3 家公司。默认币种不自动指定。

月初任务由应用配置 `basic.currency.monthly-enabled=true` 单独启用，默认关闭。多实例建议仅启用一个调度实例。上海时间每月一日 00:05 执行。停机错过可在列表手工选择补齐，手工会覆盖目标月完整日期范围，已有期间直接跳过。短期间应使用新增汇率期间单独维护。没有自动回写旧业务单。

## 20261224.01～02 配送与供应商地址

在 20261223.21 后备份目标库并验证可恢复性。检查同版本、表名及菜单冲突，确认 BASIC_ROOT 和 PARTNER_ROOT 各有一个有效节点。按顺序执行一次 [配送档案建表](migration/versions/V20261224.01__delivery_archives.sql) 和 [菜单及权限](migration/versions/V20261224.02__delivery_menus.sql)。两份增量都不写角色授权。菜单脚本发现任一同编号页面会跳过整组，部分安装需先核对再修复，不得覆盖已有授权。

核对五个页面各有七个操作，刷新登录态。新库基线未合并本次增量。开发环境可在已有往来单位演示数据后运行 [demo.sql](demo.sql)。不在生产环境执行示例。DDL 会隐式提交，失败后应先核对已完成的表和菜单，按备份恢复或仅补缺项。见[验收与数据关系](../../docs/02-业务领域/基础档案领域/配送与供应商地址.md)。

## 20261224.03、20261224.17 仓库档案

**已经建表、菜单安装失败的库：核实第 1 步后，直接执行第 3 步的菜单脚本。** 不要重跑建表脚本，也不用为安装菜单补建基础档案目录。使用支持 `DELIMITER` 的 MySQL 8 客户端，暂停档案、权限、菜单和帮助文档写入，先确认目标库和可恢复备份。

### 1. 确认目录、结构及升级起点

在服务端工作树根目录启动客户端，选择已配置的目标连接，不启用 `--force`。以下 `diplus-test` 仅指隔离测试连接：

```powershell
mysql --login-path=diplus-test --default-character-set=utf8mb4 di_plus
```

```sql
SELECT DATABASE(), @@hostname, @@port;
SELECT (SELECT COUNT(*) FROM customer_archive) AS customers,
       (SELECT COUNT(*) FROM role_menu) AS role_grants,
       (SELECT COUNT(*) FROM role_data_scope) AS role_scopes,
       (SELECT COUNT(*) FROM user_direct_permission) AS direct_grants;
SELECT id, menu_no, menu_name, menu_type, disabled_flag, deleted
  FROM menu WHERE menu_no IN ('BASIC_ROOT','ARCHIVE_ROOT');
SELECT table_name FROM information_schema.tables WHERE table_schema=DATABASE()
  AND table_name IN ('basic_warehouse','basic_location','basic_location_customer','basic_location_accessory','material_item_location');
SELECT table_name FROM information_schema.columns WHERE table_schema=DATABASE()
  AND table_name IN ('role_data_scope','user_direct_permission') AND column_name='warehouse_ids';
SELECT table_name, COUNT(DISTINCT index_name) AS secondary_indexes FROM information_schema.statistics
 WHERE table_schema=DATABASE() AND table_name IN ('basic_warehouse','customer_archive')
   AND index_name <> 'PRIMARY' GROUP BY table_name;
SELECT seq_in_index, column_name FROM information_schema.statistics
 WHERE table_schema=DATABASE() AND table_name='customer_archive' AND index_name='idx_warehouse'
 ORDER BY seq_in_index;
-- 菜单安装前以下查询应为空。
SELECT id FROM menu WHERE menu_no='BASIC_WAREHOUSE' OR path='/business/basic/warehouse/list'
  OR component='/business/basic/warehouse/list.vue'
  OR api_perms LIKE 'basic:warehouse:%' OR web_perms LIKE 'basic:warehouse:%'
  OR api_perms LIKE 'basic:location:%' OR web_perms LIKE 'basic:location:%';
```

- **目录选择**：优先使用 `BASIC_ROOT`，仅当完全不存在这个编号时，使用客户、工序所在的 `ARCHIVE_ROOT`。所选编号只能有一条记录，且 `menu_type=1`、`disabled_flag=0`、`deleted=0`。重复、禁用、已删除或类型错误均需先核实。
- **已建表，只重试菜单**：五张表、两个授权列齐全，仓库有五个非主键索引，客户的 `idx_warehouse` 查询恰好返回两行，依次为 `1 warehouse_id`、`2 deleted`。检查 `SELECT code, name, sort_order FROM basic_warehouse WHERE active_root=1;` 仅返回 `Warehouse`、仓库、0。确认没有菜单冲突后跳至第 3 步。
- **索引数量核对**：按本工作树标准基线升级的两份隔离库，仓库和客户应各有五个非主键索引。当前旧库客户表另有 `uk_active_factory`，共六个。该差异单独核对，不影响重试菜单，不要因此重跑建表或删除旧索引。
- **尚未建表**：五张表和两个授权列均不存在，客户有四个非主键索引，才进入第 2 步。如果只完成了部分结构变更，先停止并核对备份与实际对象。

### 2. 仅未安装仓库表的库执行建表

[仓库和库位建表](migration/compatibility/V20261224.03__warehouse_tables.sql) 适用于本分支已具备客户档案、角色和个人数据范围的库。全新隔离库从本分支的 `di_plus.sql`（基线 `20261223.07`）按顺序执行 `20261223.08` 至 `20261223.21` 、工序档案增量及 20261224.01 至 .16，在 .17 之前安装仓库表。确认客户 `warehouse_id` 为可空无符号大整数，未被占用。生产单位复用 `partner_produce_unit` 字典。

**同号脚本核对**：仓库的 .03、.17 已在分支执行，与订单档案、物料需求的版本号重合。仓库两个脚本在 compatibility 目录保留原名和内容，按完整文件名、表结构及菜单分别核对。已有表或菜单的库不得重放对应脚本。

```sql
SHOW COLUMNS FROM customer_archive WHERE Field='warehouse_id';
SELECT COUNT(*) FROM customer_archive WHERE warehouse_id IS NOT NULL;
SELECT id FROM dict WHERE dict_code='partner_produce_unit' AND deleted=0 AND disabled_flag=0;
```

确认上述起点后执行一次，重复第 1 步检查结构，同时核对原有角色和个人均未自动获得仓库授权：

```sql
SOURCE sql/mysql/migration/compatibility/V20261224.03__warehouse_tables.sql
SELECT COUNT(*) FROM role_data_scope WHERE warehouse_ids IS NOT NULL;
SELECT COUNT(*) FROM user_direct_permission WHERE warehouse_ids IS NOT NULL;
```

### 3. 安装菜单、权限和手册

执行[菜单脚本](migration/compatibility/V20261224.17__warehouse_menu.sql)。需要创建、调用和删除存储过程的权限。脚本先清理仓库菜单安装遗留的两个过程名，再在同一事务内检查上级目录和冲突，写入页面、操作和手册。

```sql
SOURCE sql/mysql/migration/compatibility/V20261224.17__warehouse_menu.sql
SELECT r.menu_no AS directory, p.id, p.path, p.component
  FROM menu p JOIN menu r ON p.parent_id=r.id
 WHERE p.menu_no='BASIC_WAREHOUSE' AND p.deleted=0;
SELECT a.menu_name, a.api_perms, a.web_perms
  FROM menu p JOIN menu a ON a.parent_id=p.id AND a.context_menu_id=p.id
 WHERE p.menu_no='BASIC_WAREHOUSE' AND p.deleted=0 AND a.menu_type=3 AND a.deleted=0 ORDER BY a.sort;
SELECT c.name, d.title FROM menu m JOIN help_doc_relation r ON r.relation_id=m.id
  JOIN help_doc d ON d.id=r.help_doc_id JOIN help_doc_catalog c ON c.id=d.help_doc_catalog_id
 WHERE m.menu_no='BASIC_WAREHOUSE' AND m.deleted=0 AND r.deleted=0 AND d.deleted=0 AND c.deleted=0;
SELECT routine_name FROM information_schema.routines WHERE routine_schema=DATABASE()
  AND routine_name IN ('di_plus_warehouse_menu_20261224_04','di_plus_warehouse_menu_20261224_17');
```

核对所选目录下只有一个仓库档案页面，仓库、库位各十项操作，前后端权限一致，手册标题为「仓库与库位操作手册」，两个过程均已清理。复查第 1 步的客户和授权数量，对照备份核对原有关系。管理员按需授予菜单操作、仓库范围和字段权限。列表设置沿用 `support:tableColumn` 权限，手册还需帮助文档查询权限。实际改变仓库授权后，受影响账号须重新登录。

在完整安装本分支依赖的新建和备份恢复两份隔离测试库中，分别连续两次执行 `SOURCE sql/mysql/demo.sql`，检查已有演示记录及关系未被覆盖。

**中断处理**：任何步骤报错立即停止，保留报错与已生效对象清单。建表和改表会隐式提交，部分生效时优先从备份恢复。菜单事务回滚且核实页面、操作、手册均未写入时，排除原因后只重试第 3 步。若仅清理过程失败，事务可能已提交，应先核对数据，不能重放。

## 20261224.17 订单需求分摊升级前检查

合并工序档案后，工序组历史日志占用 `20261224.16`。曾在开发库执行过临时编号 .16 的需求分摊和 .17 的申购菜单时，按脚本名称及实际结构核对。确认 `trade_order.request_type`、`trade_order_line.requisition_line_id`、`demand_shares`、索引及 3 个菜单和 30 个操作均已落库后，跳过现编号 .17 和 .18，避免重复建列和写入菜单。另核对并按序补齐缺少的工序脚本 `20261223.22`、`20261223.23`、`20261224.16`。只执行过部分脚本的库先核对备份及实际差异。

先确认 .15 已应用，停写并备份。逐条核对以下查询结果，有跨单位差异、缺失来源行或已超额的旧单应先明确真实数量和归属，禁止按 1 比 1 换算。生产草稿已有直采时，须先确认生产资料并审核，或释放直采后再编辑。旧单只有文字或缺少用料键时不猜测分摊。

```sql
SELECT h.order_no, l.id, l.quantity, l.unit_name, b.unit_name AS bom_unit, s.status
FROM trade_order_line l JOIN trade_order h ON h.id=l.order_id
LEFT JOIN trade_order_bom b ON b.id=l.source_bom_id AND b.deleted=0
LEFT JOIN trade_order s ON s.id=l.source_order_id AND s.deleted=0
WHERE l.deleted=0 AND h.deleted=0 AND l.source_bom_id IS NOT NULL
  AND (b.id IS NULL OR s.id IS NULL OR s.status='DRAFT' OR NOT (l.unit_name <=> b.unit_name)
       OR l.source_line_ids IS NULL OR JSON_LENGTH(l.source_line_ids)=0);
```

按顺序执行 .16、.17、.18，操作期间不并发编辑菜单。核对来源行键、占用总量、角色授权行数和新菜单。版本脚本只执行一次，失败停止，按备份恢复。演示库再执行 demo.sql 的 demo_order_demand_1224 段。基线与增量不自动创建这些样例。
## 仓储与生产执行升级

以 `20261224.18` 为前置。停写并备份表结构、业务数据、菜单、授权和存储过程，验证能恢复。确认不存在同名表、`SUPPLY_` 菜单号或 `supply:` 权限冲突。按 .19、.20、.21、.22 顺序各执行一次。期间不得并行插入菜单。MySQL DDL 隐式提交，失败先核查实际对象并按备份回滚，勿强行重放或手填迁移历史。
确认基础仓库表和菜单已按仓库档案章节安装，按下文区分菜单和仓库两份 .23 脚本。部署后重新登录。在全新执行的库核对下方结果为 2、25、147，再比对角色和个人授权数量。按[仓储与生产执行](../../docs/02-业务领域/仓储与生产执行.md)在隔离副本跑样例。增量不写演示库存或财务流水。

```sql
SELECT COUNT(*) FROM information_schema.tables WHERE table_schema=DATABASE() AND table_name IN ('supply_record','supply_event');
SELECT COUNT(*) FROM menu WHERE LEFT(menu_no,7)='SUPPLY_' AND deleted=0;
SELECT COUNT(*) FROM menu WHERE api_perms LIKE 'supply:%' AND deleted=0;
```

### 20261224.23 仓库与库位统一

按脚本名称识别版本，不能仅看编号。新库先按下节完成主线菜单布局和开放平台升级，再执行仓库统一脚本。若已存在 supply_record.idx_supply_bin_reference 且旧仓储页面均已逻辑删除，说明已完成仓库统一，不得重跑。此时若尚未调整菜单，请使用[统一仓库后的布局脚本](migration/compatibility/V20261224.23__menu_layout_after_warehouse.sql)代替主线菜单 .23；该脚本排除已移除的三个入口，保留档案管理中的仓库页面。缺少订单等菜单依赖时先补齐再执行。

执行 [V20261224.23](migration/compatibility/V20261224.23__unify_warehouse.sql) 前停止写入，备份并确认可以恢复。需要建过程、调用过程、删除过程及建索引权限。先核对客户默认仓库、收发单和库存批次引用，导出下列清单，由业务负责人审阅。旧仓库与库位的主键、编码及名称须与基础档案无冲突；先审核或作废草稿。遇到同名或主键冲突先核实实际归属，不能按名称合并或重复运行。

```sql
SELECT id,kind,number,name,status,customer_id,company_id,warehouse_id,employee_id,address,remark
FROM supply_record WHERE deleted=0 AND kind IN ('Warehouse','Bin','Grant') ORDER BY kind,id;
```

- 已审核、已停用的仓库按原编号放到根节点末尾，有客户键的为成品仓，其余为通用仓。库位保留原仓库和主键，数字段按 50 位左补零生成自然排序键。状态按原启停保留。地址和库位备注仅保存在旧记录。
- 原仓库、货位、仓库授权记录和三个旧菜单及操作逻辑删除，保留历史流水。原授权不直接转成更宽的档案权限。恢复使用前，管理员须按导出的有效 Grant 清单，在角色或个人仓库数据范围中逐项核准查询和操作范围，并核对菜单和字段授权。重新登录后核对授权前后可见仓库、库位归属、客户默认仓库及每个库存批次数量。
- 过程内异常会回滚业务数据，需核对过程是否遗留。过程成功后建索引属于独立 DDL；若仅建索引失败，核实已迁移记录后只补索引。其余异常停止部署，依备份恢复，勿强行重放。

## 菜单及开放平台升级

先备份并校验可恢复性，停写后按 .23、.24、.25 执行。禁止并发修改菜单。首次 .23 应返回 applied。若提示 check dependencies and menu codes，请先核对旧菜单及工序等依赖，不再继续。已安装后 .23 返回 already present，不覆盖之后拖动的顺序。.24 与 .25 只执行一次。遇到部分建表成功须停止并按备份恢复，核验后再继续。不要覆盖既有角色和个人授权。部署后重新登录。

核对 7 个一级目录、6 张 open_ 表、OPEN_PLATFORM 入口及 10 项 open:app: 操作。角色菜单与个人授权关系应保持不变。开发环境先执行 [demo.sql](demo.sql)，再执行 [demo-open.sql](demo-open.sql) 和 [demo-check.sql](demo-check.sql)。[覆盖清单](demo.md)列出样本范围和环境依赖。实际接入见[开放平台接入指南](../../docs/02-业务领域/开放平台接入指南.md)。

## 产品基础、款工艺路线与物料超数控制增量升级

本批两份增量紧接 `V20261224.25` 之后顺序编号为 `20261224.26`、`20261224.27`，不修改全量基线 `di_plus.sql`（`20261223.07`）与任何已发布脚本，不预授 `role_menu`。详见[产品领域表结构设计](../../docs/02-业务领域/产品领域/产品领域表结构设计.md)与[物料领域表结构设计](../../docs/02-业务领域/物料领域/物料领域表结构设计.md)：

| 版本 | SQL 文件 | 说明 |
| :--- | :--- | :--- |
| `20261224.26` | [`V20261224.26__archive_tech_route_control_tables.sql`](migration/versions/V20261224.26__archive_tech_route_control_tables.sql) | 新建 9 张表：`product_suit_part`、`product_craft_category`、`product_craft`、`product_size_part_category`、`product_size_part`、`product_size_part_value`、`product_item_route_header`、`product_item_route`（`exchange_rate` 为 `decimal(24,10) unsigned`）、`material_overage_control`；全部 `InnoDB` / `utf8mb4_0900_as_cs`，无 `AUTO_INCREMENT`、无物理外键、无 `DROP TABLE`，每表非主键索引 `<= 5` |
| `20261224.27` | [`V20261224.27__archive_tech_route_control_menus.sql`](migration/versions/V20261224.27__archive_tech_route_control_menus.sql) | 前置存储过程校验 `ARCHIVE_ROOT`、`PRODUCT_ROOT`、`BASIC_ROOT` 均无异常残留且全部 5 个新页面与 51 项操作权限全局无冲突；优先复用 `V20261224.23` 归并后的 `PRODUCT_ROOT`（挂载套装部位/尺寸部位/工艺说明）与 `BASIC_ROOT`（挂载款工艺路线），缺失时兜底新建 `ARCHIVE_PRODUCT_ROOT` / `ARCHIVE_BASIC_ROOT`，物料超数控制平级挂于 `ARCHIVE_ROOT`；单会话 `SET @menu_id` 递增插入，不写 `role_menu` |

- **顺序执行与真库断言核验步骤**：
  1. **升级前核对**：完成可恢复备份，暂停后台对 `menu` 表的并发写入，确认目标库尚未建立上述 9 张新表、`ARCHIVE_ROOT`/`PRODUCT_ROOT`/`BASIC_ROOT` 各自为 0 条或 1 条有效启用目录、尚无上述 5 个新页面编码及 51 项权限码，并记录升级前 `role_menu` 记录数与摘要。
  2. **原生 `mysql` 客户端顺序执行**（连接须启用 `--default-character-set=utf8mb4` 且支持 `DELIMITER` 与存储过程）：
     - 全新隔离 MySQL 8 测试库：导入 `di_plus.sql` 后按版本升序执行 `V20261223.08` 至 `V20261224.25`（及按需兼容库脚本），再顺序执行 `V20261224.26` → `V20261224.27`；
     - 已升级至 `V20261224.25` 的存量库：在同一目标库顺序执行 `V20261224.26` → `V20261224.27`。
  3. **升级后 SQL 断言核验**：
     - 9 张新表均存在，字符集均为 `utf8mb4`、排序规则均为 `utf8mb4_0900_as_cs`，均无 `AUTO_INCREMENT` 与物理外键，且每张表非主键索引数 `<= 5`；
     - `product_item_route.exchange_rate` 为 `decimal(24,10) unsigned`；`product_size_part` 的 `positive_error`/`negative_error`/`pre_skip_rule`/`next_skip_rule` 与 `product_size_part_value.skip_value` 不带 `unsigned`；
     - `menu` 在产品档案目录（`PRODUCT_ROOT`）下新增 `PRODUCT_SUIT_PART`、`PRODUCT_SIZE_PART`、`PRODUCT_CRAFT`，在基础档案目录（`BASIC_ROOT`）下新增 `PRODUCT_ITEM_ROUTE`，在 `ARCHIVE_ROOT` 下新增平级页面 `MATERIAL_OVERAGE_CONTROL`，共 51 项 `menu_type = 3` 操作（`api_perms = web_perms`，`parent_id = context_menu_id`）；
     - 既有 `role_menu` 授权记录与升级前完全一致，临时存储过程 `di_plus_check_archive_tech_route_control_menus_20261224_27` 已自动清理。
  4. **中断恢复**：若建表或菜单执行失败立即停写，保留错误日志并优先从升级前备份恢复后再排查重试，**严禁整份重放**。

## 档案页面设计与按钮通知

在 `20261224.27` 基础上执行。当前分支不自动跑迁移。停写后备份并在隔离库验证恢复，先核对版本、实际表、权限码和既有授权。只执行尚未安装的脚本，同一连接执行完整文件，禁止并发写菜单。

| 顺序 | 文件 | 安装条件与验收 |
| :--- | :--- | :--- |
| 1 | [20261225.01](migration/versions/V20261225.01__page_design.sql) | 三张表均不存在。安装后 `support_page_design` 有三条空布局，`support_page_value` 与 `support_page_event` 为空 |
| 2 | [20261225.02](migration/versions/V20261225.02__page_webhook_permissions.sql) | PRODUCT_ITEM、MATERIAL_ITEM、MATERIAL_ACCESSORY 各有一个未删除菜单。下方查询中的权限码均应未占用。执行一次后每个权限码仅一行，既有角色和个人授权不变 |

```sql
SELECT menu_no, COUNT(*) FROM menu WHERE deleted=0
  AND menu_no IN ('PRODUCT_ITEM','MATERIAL_ITEM','MATERIAL_ACCESSORY') GROUP BY menu_no;
SELECT web_perms, COUNT(*) FROM menu WHERE web_perms IN
  ('product:item:webhook','material:item:webhook','material:accessory:webhook') GROUP BY web_perms;
SELECT resource_code, revision FROM support_page_design;
```

若表或菜单只装了一部分，停止启动和后续脚本。MySQL DDL 会隐式提交，核对备份并在无后续写入时恢复整库，再按前置条件验证。不要重放已成功的版本。样本与迁移分离，见[示例字典](demo-page-design.sql)和[操作验收](../../docs/02-业务领域/档案页面设计.md)。
