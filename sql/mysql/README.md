# DiPlus MySQL 安装与升级

主库 `di_plus` 使用 MySQL 8。下文命令供人工执行，请使用支持 `DELIMITER` 的原生客户端，逐份执行脚本，遇错即停。生产变更只由人工执行。数据库连接、验证和变更遵守[数据库操作权限](../../.project-rules/persistence-and-sql.md#数据库操作权限)。

应用启动不代替数据库升级。旧版 `migration/verify.ps1` 依赖已移除的独立迁移工程；当前分支须按下列步骤在隔离库核对。结构口径见[全量数据库表结构](../../docs/01-全局架构/数据库表结构.md)。

## 选择起点

| 目标 | 如何开始 |
| --- | --- |
| 新库 | 仅在空库导入 [di_plus.sql](di_plus.sql)，核对基线 `20261223.07`，主线从 `20261223.08` 开始 |
| 存量库 | 核对表、索引、字典、菜单、业务键和历史记录。只补尚未应用的变更；早期工具遗留记录不能反映后续手工升级 |
| 分支库 | 核对完整文件名及实际对象。特别区分供应商、仓库和菜单的同号脚本，不把兼容目录整体当作下一批增量 |
| 开发演示 | 主库达到相应前提后按[演示和核对](demo/demo.md)操作。单独的[款号测试数据](test/款号管理测试数据.sql)不参加升级 |
| 只读检查 | [通用单号菜单](checks/通用单号_菜单核对.sql) |
| 调度中心 | 按 [XXL-JOB 说明](xxl-job/3.4.2/README.md)使用独立数据库 |

## 版本管理

主线位于 [migration/versions](migration/versions/)，按版本升序。历史版本仅作比对，已执行脚本不能改号重放。脚本、适用分支、核对结果和失败恢复点一起记录。表结构语句可能隐式提交，部分成功时先核实实际对象，按备份恢复或审阅单独的修复增量。

### 多人协作

建分支与合并前检查目标分支最高版本、表和业务键是否冲突。新文件使用 `VyyyyMMdd.NN__英文短名.sql`，日期内序号从 01 起递增，至少两位。先按日期、再按点号后的整数排序，.99 后接 .100。按完整文件名核对，不能按名称字典序执行或将版本截成固定长度。分支上已执行版本保持原名和内容；冲突、历史缺失或校验不符时停止合并并核对来源。

## 主库升级顺序

下表按依赖排序，包含两项有条件的仓库安装步骤。核对以下三个分支后再选择脚本：

- 存量库的 `20261223.11` 若已用[供应商引用分支](migration/compatibility/V20261223.11__material_supplier_reference.sql)，先核对实际字段及菜单，按 .16 合流，不按同号强制重放。
- 在主线 `20261224.16` 后检查[仓库和库位](#仓库和库位)，按实际状态补齐建表、菜单。主线 .03 和 .17 分别是订单资料、需求分摊，与仓库分支不是同一脚本。
- 新装按主线 .23、.24、.25 完成菜单和开放平台，再按[仓库统一](#仓库统一)核对兼容变更，再核对 .26、.27 和 `20261225.01` 至 `20261225.11`，最后依次执行[外协管理升级](#外协管理升级)、[库存管理升级](#库存管理升级)、[外协在外与自制入库升级](#外协在外与自制入库升级)、[财务往来、检验与成品业务升级](#财务往来检验与成品业务升级)，再按[排产档案升级](#排产档案升级)核对分支脚本。若已先做仓库统一，用该节说明的替代菜单脚本，不能两个菜单脚本都跑。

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
| `20261223.16` | [供应商引用与菜单合流](migration/versions/V20261223.16__reconcile_supplier_reference.sql) | 补齐可空供应商键及索引，停用行内编辑，保留历史手填值。见[档案引用规则](../../docs/02-业务领域/往来单位领域/往来单位领域说明.md) |
| `20261223.17` | [币种、国家地区、公司档案及菜单](migration/versions/V20261223.17__basic_archives.sql) | 新增 3 张表、基础档案目录、3 个页面、13 个操作，不预授权。见[表设计](../../docs/01-全局架构/数据库表结构/基础档案.md) |
| `20261223.18` | [基础档案联动与月度汇率](migration/versions/V20261223.18__basic_reference_and_currency_month.sql) | 增加默认币种、所属本位币、地区保护根、3 个导出、公司导入及币种复制，扩大往来单位汇率精度，不预授权 |
| `20261223.19` | [`V20261223.19__customer_tables.sql`](migration/versions/V20261223.19__customer_tables.sql) | 新建 `customer_archive`（4 个非主键索引、无冗余绑定列）、`customer_brand` 2 张表；在 `partner_factory` 的 `customer_id` 后追加生成列 `active_customer_id = IF(deleted = 0, customer_id, NULL)`、唯一索引 `uk_active_customer` 及 `CHECK` 约束 `chk_factory_gen_customer` |
| `20261223.20` | [`V20261223.20__customer_dictionaries.sql`](migration/versions/V20261223.20__customer_dictionaries.sql) | 新增 13 个 `customer_*` 空字典目录（复用 4 个既有 `partner_*` 目录，不预插 `dict_data`） |
| `20261223.21` | [`V20261223.21__customer_menus.sql`](migration/versions/V20261223.21__customer_menus.sql) | 校验 `PARTNER_FACTORY` 及其所属目录唯一有效、19 条操作权限无重复后，新增 `CUSTOMER_ARCHIVE` 页面与 18 项操作及加工厂 `partner:factory:genCustomer`，不预授 `role_menu` |
| `20261223.22`、`20261223.23` | [工序档案建表和菜单](#工序档案增量升级) | 新增 6 张表、4 个页面和 44 项操作 |
| `20261224.01` | [配送档案建表](migration/versions/V20261224.01__delivery_archives.sql) | 新增运输方式、送货地址、送货公司分类、送货公司和供应商地址 |
| `20261224.02` | [配送档案菜单](migration/versions/V20261224.02__delivery_menus.sql) | 登记 5 个菜单和 35 个操作，不预授角色 |
| `20261224.03` | [采购与生产基础档案](migration/versions/V20261224.03__order_archives.sql) | 合同条款、银行账号、执行标准，含 3 个菜单、21 个操作 |
| `20261224.04` | [采购与生产单据](migration/versions/V20261224.04__trade_orders.sql) | 单头、明细、订单管理目录、3 个页面、45 个操作，见[单据说明](../../docs/02-业务领域/订单与采购领域/订单与采购领域说明.md) |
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
| `20261224.18` | [计划与申购菜单](migration/versions/V20261224.18__material_demand_menus.sql) | 3 个页面、30 个操作，不授予现有角色。见[权限及样例](../../docs/02-业务领域/订单与采购领域/订单物料计划.md) |
| `20261224.19` | [分批执行记录和流水](migration/versions/V20261224.19__supply_execution.sql) | 创建 supply_record、supply_event。订单及相关档案已引用新表，升级后再发代码 |
| `20261224.20` | [执行单据及权限](migration/versions/V20261224.20__supply_menus.sql) | 4 个目录、23 个页面、167 个操作，含 BOM 带入。保留已有角色和个人授权 |
| `20261224.21` | [库存台账](migration/versions/V20261224.21__warehouse_stock.sql) | 单列 1 个页面和 1 项操作。业务单据记录范围与库存仓库授权分开 |
| `20261224.22` | [客户成品仓](migration/versions/V20261224.22__customer_finished_warehouse.sql) | 自动仓关联键和唯一索引，独立登记客户建仓权限 |
| `20261224.23` | [菜单导航布局](migration/versions/V20261224.23__menu_layout.sql) | 12 个一级目录归并至 7 个。依赖工序等 98 个原菜单编码，不重置原有授权 |
| `20261224.24` | [开放平台数据表](migration/versions/V20261224.24__open_api.sql) | 应用、接口、代办、防重、限流和日志共 6 张表 |
| `20261224.25` | [开放平台菜单](migration/versions/V20261224.25__open_api_menu.sql) | 系统管理新增 1 个页面及 10 个操作，不自动授予业务角色 |
| `20261224.26`、`20261224.27` | [产品基础、款工艺路线与物料超数控制](#产品基础款工艺路线与物料超数控制增量升级) | 新增 9 张表、5 个页面与 51 项操作，优先复用 `PRODUCT_ROOT`/`BASIC_ROOT`/`ARCHIVE_ROOT`，不预授角色 |
| `20261225.01`、`20261225.02` | [档案页面设计与按钮通知](#档案页面设计与按钮通知) | 三张页面设计表，款号、面料和辅料的通知操作权限 |
| `20261225.03` | [业务页面布局](migration/versions/V20261225.03__business_page_layout.sql) | 扩展业务资源、页面布局和授权菜单 |
| `20261225.04` | [明细动态列](migration/versions/V20261225.04__detail_columns.sql) | support_page_value 新增 row_id，旧数据默认 0，唯一索引加入行键 |
| `20261225.05` | [页面设计操作点](migration/versions/V20261225.05__page_design_permissions.sql) | 67 个可编辑资源，9 个含明细列，共 478 个操作点。无需改变表结构，不自动授权 |
| `20261225.06` | [Webhook 配置和投递队列](migration/versions/V20261225.06__webhook.sql) | 新增 support_webhook、support_webhook_event。执行前备份并确认两表都不存在 |
| `20261225.07` | [Webhook 管理菜单](migration/versions/V20261225.07__webhook_menu.sql) | 确认 SYSTEM_ROOT 唯一、SYSTEM_WEBHOOK、/system/webhook/list 和 system:webhook:* 均未占用。登记 1 个菜单及 7 个操作点，不自动授权 |
| `20261225.08` | [报价和样衣单据](migration/versions/V20261225.08__sample_documents.sql) | 确认 sample_document、sample_line 和 sample_node 字典未创建。备份后创建两表及 6 个共用节点 |
| `20261225.09` | [报价和样衣菜单](migration/versions/V20261225.09__sample_menus.sql) | 确认 ORDER_ROOT、SUPPLY_SETTLEMENT_ROOT 唯一且路径权限未占用。新增 8 个菜单和 130 个操作点，不授予角色 |
| `20261225.10` | [业务模块 Webhook 调用权](migration/versions/V20261225.10__business_webhook_permissions.sql) | 给已有的 64 个业务模块分别登记 `design:{module}:webhook`。不写角色授权 |
| `20261225.11` | [报价和样衣页面布局](migration/versions/V20261225.11__sample_layout.sql) | 登记 8 个业务模块的初始布局。核对 support_page_design 中每个资源都有记录 |
| `20261228.01` | [外协单据](migration/versions/V20261228.01__cooperation.sql) | 新建 cooperation_document、cooperation_line。各单独立控制记录范围，明细继承单头 |
| `20261228.02` | [外协管理菜单及权限](migration/versions/V20261228.02__cooperation_menus.sql) | 新增 4 个目录、14 个页面及 286 个操作点。原外发、验收入口不变，不授予角色或个人 |
| `20261228.03` | [外协页面布局](migration/versions/V20261228.03__cooperation_layout.sql) | 为 14 个单据各初始化一份空布局，字段与调用权另行分配 |
| `20261228.04` | [库存单据及流水防重](migration/versions/V20261228.04__stock.sql) | 新建 stock_document、stock_line，调整 supply_event 唯一键以支持同一行同时记出库和入库 |
| `20261228.05` | [库存管理菜单及权限](migration/versions/V20261228.05__stock_menus.sql) | 在原库存管理目录新增 8 个单据、4 个报表页面及 166 个操作点，不分配角色或个人权限 |
| `20261228.06` | [库存页面布局](migration/versions/V20261228.06__stock_layout.sql) | 初始化 8 个可编辑页面的空布局，4 个报表只读 |
| `20261228.07` | [在外流水、报工入库与默认仓库](migration/versions/V20261228.07__stock_extension.sql) | 扩展库存、外协明细，新增在外流水和仓库规则表，不回写历史单据 |
| `20261228.08` | [库存扩展菜单及权限](migration/versions/V20261228.08__stock_extension_menus.sql) | 在现有目录追加 5 个页面和 81 个操作点，不预授任何角色或人员 |
| `20261228.09` | [库存扩展布局](migration/versions/V20261228.09__stock_extension_layout.sql) | 初始化退料、核销、自制入库和默认仓库规则的空布局，在外台账为只读投影 |
| `20261228.10` | [成品配货与退货](migration/versions/V20261228.10__stock_distribution.sql) | 库存单头加原加工厂，明细加来源行。报工与配货、销售来源互斥，旧单不补来源 |
| `20261228.11` | [财务往来](migration/versions/V20261228.11__finance.sql) | 新建 finance_document、finance_line、finance_entry，分别保存单头、科目明细和过账冲销流水 |
| `20261228.12` | [货品规格价格生效区间](migration/versions/V20261228.12__product_sku.sql) | 在 product_sku 增加可空的生效和截止日期，保留原条码、价格、审核状态及组合唯一键 |
| `20261228.13` | [面辅料检验](migration/versions/V20261228.13__supply_quality.sql) | supply_record 加检验员、检验方式、实抽数及检验项目，不转换历史来料质检 |
| `20261228.14` | [成品月结](migration/versions/V20261228.14__stock_month.sql) | 新建 stock_month，按实际仓库和月份记录月结状态，不重写库存流水 |
| `20261228.15` | [财务、检验、成品与产品菜单](migration/versions/V20261228.15__business_menus.sql) | 既有目录下新增 14 个页面和 226 个操作点，含原销售出库单的转单权，不预授角色或个人 |
| `20261228.16` | [财务、库存与检验布局](migration/versions/V20261228.16__business_layout.sql) | 初始化 6 种财务、3 种库存及 2 种检验单的 11 份空布局 |
| `20261228.17` | [往来核销](migration/versions/V20261228.17__finance_match.sql) | 异常费用挂账、预收抵扣及双向额度核验 |
| `20261228.18` | [子款与条码](migration/versions/V20261228.18__sku_variants.sql) | 保留原规格主键，扩展子款、外部条码与审码状态 |
| `20261228.19` | [客户价格](migration/versions/V20261228.19__product_customer_price.sql) | 客户与价格类型分别维护，按生效区间人工选用 |
| `20261228.20` | [检验来源](migration/versions/V20261228.20__inspection_link.sql) | 区分收货、前置及复检，增加缺陷图片关联 |
| `20261228.21` | [科目与合同](migration/versions/V20261228.21__account_links.sql) | 开户、供应商与地址补充来源键，兼容旧文字 |
| `20261228.22` | [款号技术明细](migration/versions/V20261228.22__product_tech.sql) | 分色分码用料、包装、洗唛、费用 |
| `20261228.23` | [面辅料关联](migration/versions/V20261228.23__material_links.sql) | 适用客户、款号和科目等档案引用 |
| `20261228.24` | [客户关联](migration/versions/V20261228.24__customer_links.sql) | 客户地址及主营系列 |
| `20261228.25` | [样衣计件来源](migration/versions/V20261228.25__sample_work.sql) | 关联进度或产能行，不猜测历史归属 |
| `20261228.26` | [跨模块操作](migration/versions/V20261228.26__cross_actions.sql) | 18 个既有页面下添加 41 项操作，不授予角色或个人 |
| `20261228.27` | [样衣分次归还](migration/versions/V20261228.27__sample_return.sql) | 按借出明细追溯每次归还 |
| `20261228.28` | [技术资料审核](migration/versions/V20261228.28__tech_review.sql) | 包装与费用独立审核，既有明细保留未审核 |
| `20261228.29` | [技术资料审核权限](migration/versions/V20261228.29__tech_review_actions.sql) | 包装审核、撤审，费用审核、撤审分别授权 |
| `20261228.30` | [异常费用凭据](migration/versions/V20261228.30__expense_sources.sql) | 同对象采购、外协来源和两项文件引用，仅异常费允许非空 |
| `20261228.31` | [销售订单](migration/versions/V20261228.31__sales_order.sql) | 新增销售单头及明细，按行承接配货 |
| `20261228.32` | [品牌子款库存](migration/versions/V20261228.32__stock_sku.sql) | 库存及外协行增加规格关联，库存行记录销售来源，重建来源索引 |
| `20261228.33` | [面辅料送货](migration/versions/V20261228.33__supplier_delivery.sql) | 供应商单号及送货毛净重等信息 |
| `20261228.34` | [质检明细与抽样](migration/versions/V20261228.34__inspection_details.sql) | 逐卷和缺陷明细、抽样批量区间与判定规则 |
| `20261228.35` | [对账及收付款](migration/versions/V20261228.35__finance_statements.sql) | 结算状态及分录来源，保留既有余额 |
| `20261228.36` | [报价款色码](migration/versions/V20261228.36__quote_variants.sql) | 仅报价使用颜色及尺码快照 |
| `20261228.37` | [推码量体与充绒](migration/versions/V20261228.37__item_measure.sql) | 扩展技术资料分组和审核约束，保留原尺寸 |
| `20261228.38` | [包装箱规](migration/versions/V20261228.38__item_box.sql) | 接续 .37 添加箱型和装箱资料 |
| `20261228.39` | [样衣借还与返修](migration/versions/V20261228.39__sample_pieces.sql) | 逐件码、返修关联与排期，旧借单仍按数量办理 |
| `20261228.40` | [菜单与操作权限](migration/versions/V20261228.40__workflow_actions.sql) | 7 个页面、153 个操作点。既有角色和个人不自动获权 |
| `20261228.41` | [业务页面布局](migration/versions/V20261228.41__business_layout.sql) | 初始化七个独立布局，不覆盖已发布方案 |
| `20261228.42` | [业务菜单分组](migration/versions/V20261228.42__business_navigation.sql) | 新增 12 个导航目录，调整 81 个页面和 5 个目录的位置，保留操作点及授权 |
| `20261228.43` | [生产制单](migration/versions/V20261228.43__mps_order.sql) | 新增制单、配码、工序三表，按生产行占用下达额度 |
| `20261228.44` | [面辅料领料通知](migration/versions/V20261228.44__material_notice.sql) | 新增通知、用料和配库三表，保存批次与下游领料单的关联 |
| `20261228.45` | [预付款与应付核销](migration/versions/V20261228.45__finance_prepayment.sql) | 替换财务明细来源检查约束，保留原数据及索引 |
| `20261228.46` | [采购明细进度](migration/versions/V20261228.46__purchase_progress.sql) | 新增进度历史表，按采购行和修订号唯一 |
| `20261228.47` | [物料月结](migration/versions/V20261228.47__material_stock_month.sql) | 原月结表增加库存类别，重建按仓、类别、月份的唯一索引 |
| `20261228.48` | [工作日历](migration/versions/V20261228.48__workday.sql) | 日期唯一，全公司共用。不预置节假日 |
| `20261228.49` | [生产、物料与财务等菜单](migration/versions/V20261228.49__production_material_actions.sql) | 新增 2 个目录、7 个页面、114 个操作，不给角色或个人授权 |
| `20261228.50` | [页面布局](migration/versions/V20261228.50__production_material_layout.sql) | 为制单、两类通知、预付款单、工作日历各初始化一份布局 |
| `20261228.51` | [排产及报工制单来源](migration/versions/V20261228.51__supply_mps_line.sql) | `supply_record` 增加可空的制单配码行 |
| `20261228.52` | [外协加工制单来源](migration/versions/V20261228.52__cooperation_mps.sql) | 外协加工单和产出行各增加 1 列、1 个检查约束 |
| `20261228.53` | [领补退料制单来源](migration/versions/V20261228.53__material_issue_mps.sql) | 增加制单列，仅沿领料通知明确的转单关系回补原领料及其退料 |
| `20261228.54` | [成品来源追溯](migration/versions/V20261228.54__stock_mps.sql) | `stock_line` 增加可空的制单配码行 |
| `20261228.57` | [排产锁定及产线日容量](migration/versions/V20261228.57__schedule_capacity.sql) | 排产增加锁定标记，日容量按生产线和日期唯一。原单默认未锁 |
| `20261228.59` | [制单成本记录](migration/versions/V20261228.59__mps_cost.sql) | 每次确认和撤销追加一条记录。试算不写账 |
| `20261228.60` | [订单进度、季度对账、制单成本与排产操作](migration/versions/V20261228.60__production_tracking_actions.sql) | 增加 2 个目录、3 个页面、17 个操作点，保留原授权与页面布局 |
| `20261228.61` | [订单任务](migration/versions/V20261228.61__order_task.sql) | 保存生产订单、节点、责任人及办理情况，原审批与站内信继续共用 |
| `20261228.62` | [成品检验与复检](migration/versions/V20261228.62__finished_inspection.sql) | 新建检验单与检验项目两表，不改变库存及入库条件 |
| `20261228.63` | [外协与物料加工调整](migration/versions/V20261228.63__cooperation_adjustment.sql) | 保存原单版本、变动行、工序拆价、合同及分期 |
| `20261228.64` | [物料加工用料转采购](migration/versions/V20261228.64__processing_purchase.sql) | 采购明细增加加工用料来源，扩展原申购行索引 |
| `20261228.65` | [阶梯损耗与供应商采购价](migration/versions/V20261228.65__material_pricing.sql) | 新建规则表，不回刷订单用量和采购价 |
| `20261228.66` | [库存预警转采购](migration/versions/V20261228.66__stock_warning_purchase.sql) | 关联安全库存行、仓库、采购草稿及明细，保留历史 |
| `20261228.67` | [检验方案与抽检档位](migration/versions/V20261228.67__quality_plan.sql) | 按类型、生效日、客户或抽检条件发布，保留原档位表 |
| `20261228.68` | [面辅料检验](migration/versions/V20261228.68__inspection_tests.sql) | 主单记录客户与方案，明细增加理化数组 |
| `20261228.69` | [订单任务、品质和采购操作](migration/versions/V20261228.69__order_quality_actions.sql) | 在已有目录下增加 4 个页面、81 个操作点，不自动授权 |
| `20261228.70` | [四个新页面的布局](migration/versions/V20261228.70__order_quality_layout.sql) | 初始化任务、成品检验、阶梯损耗与采购价、品质方案布局 |
| `20261228.71` | [成品送检件数与实检件数](migration/versions/V20261228.71__finished_inspection_batch.sql) | 增加送检件数，按原实检件数回填并补充数量约束 |
| `20261228.72` | [面辅料检验明细设计权限](migration/versions/V20261228.72__inspection_row_design.sql) | 在面料检验单、辅料检验单各增加 1 个明细设计操作，不改变表结构 |
| `20261228.86` | [公司自动化配置](migration/versions/V20261228.86__business_automation.sql) | 每个独立业务库初始化一行空配置，开关默认关闭 |
| `20261228.87` | [套装按子款下达](migration/versions/V20261228.87__mps_suit.sql) | 制单与配码行增加组成、规格和用量，扩展制单及成品检验字段长度 |
| `20261228.88` | [销售转生产](migration/versions/V20261228.88__sales_production.sql) | 新增关联表，按销售单、审核版本及销售行防重 |
| `20261228.89` | [采购尾数结案](migration/versions/V20261228.89__purchase_automation.sql) | 采购单标记结案选择，申购与生产用料记录执行结案的采购单 |
| `20261228.90` | [物料加工自动转单](migration/versions/V20261228.90__cooperation_auto_trigger.sql) | 加工领料与加工入库保留审核触发单据 |
| `20261228.91` | [款号策略](migration/versions/V20261228.91__product_item_policy.sql) | 初始化空前缀款名流水，增加档案查重和引用索引 |
| `20261228.92` | [制单结案与成本归集](migration/versions/V20261228.92__mps_close_cost.sql) | 扩充制单状态，区分结案归集与人工确认、撤销 |
| `20261228.94` | [订单物料计划审核](migration/versions/V20261228.94__order_material_plan_approval.sql) | 生产订单新增用料计划审核标记，历史不补审 |
| `20261228.95` | [采购分期与预付款](migration/versions/V20261228.95__purchase_payment_automation.sql) | 记录生成时点、预付款主键与版本，手工单据保持原归属 |
| `20261228.96` | [检验提交与退单](migration/versions/V20261228.96__inspection_automation.sql) | 记录提交状态、面料扣分判定和自动退单来源 |
| `20261228.97` | [领料通知智能调拨](migration/versions/V20261228.97__notice_auto_allot.sql) | 库存单增加来源通知，历史手工调拨保持空值 |
| `20261228.98` | [公司自动化菜单与关联操作](migration/versions/V20261228.98__automation_menus.sql) | 新增公司自动化配置页面与业务操作，不重建布局，不自动授权 |
| `20261228.99` | [生产转报价来源](migration/versions/V20261228.99__purchase_quote_source.sql) | 报价增加来源生产订单，历史记录不按备注补关联 |
| `20261228.100` | [生产订单套装组成及子款用料](migration/versions/V20261228.100__production_suit_data.sql) | 订单保留套装组成和配码，生产用料行可指定所属子款 |
| `20261228.101` | [自动执行权限](migration/versions/V20261228.101__automation_execution_actions.sql) | 为 10 个原页面增加 15 个独立操作点，不修改原菜单、布局与授权 |
| `20261229.10` | [阶梯损耗范围](migration/versions/V20261229.10__material_pricing_ranges.sql) | 分类、含上限的区间和固定损耗量只适用于损耗规则，原记录继续按物料匹配 |
| `20261229.11` | [库存预警合单采购](migration/versions/V20261229.11__warning_purchase_lines.sql) | 将主键从采购单改为采购明细行，单内按安全库存行去重 |
| `20261229.12` | [成品检验适用范围](migration/versions/V20261229.12__quality_plan_scope.sql) | 在客户之外增加品牌与款号分类，重建发布唯一键 |
| `20261229.14` | [样衣检验与水洗](migration/versions/V20261229.14__finished_sample_and_wash.sql) | 制单和样单配码二选一，分阶段记录缺陷及洗后实测 |
| `20261229.16` | [生产用料计划分行确认](migration/versions/V20261229.16__material_plan_rows.sql) | 保存计划审核和确认的行键，以及用料来源与备料标记 |
| `20261229.17` | [用料确认与技术附件](migration/versions/V20261229.17__product_material_confirmation.sql) | 增加用料确认人和时间，按款号与文件去重登记既有技术附件 |
| `20261229.18` | [样品附属明细](migration/versions/V20261229.18__sample_details.sql) | 记录财审、改版和结案，分组保存用料、工序、客户尺寸、包装、图档和实验 |
| `20261229.19` | [成品预留](migration/versions/V20261229.19__production_finished_hold.sql) | 按生产订单行和成品批次保留占用与释放记录 |
| `20261229.20` | [销售订单流转](migration/versions/V20261229.20__sales_order_reviews.sql) | 增加提交、整单财审、逐款审核和明细关闭标记，历史已审单不补写行标记 |
| `20261229.23` | [同仓预留转拨](migration/versions/V20261229.23__reservation_transfer.sql) | 以抵扣单主键识别同仓转拨，不推断既有订单归属 |
| `20261229.26` | [采购复审与原币调价](migration/versions/V20261229.26__purchase_review.sql) | 保留复审、工厂财审时间和调价前后原币价格 |
| `20261229.27` | [客户](migration/versions/V20261229.27__product_customer_po.sql) | PO 专价 客户价增加 PO 条件，保留原价与等级价的空 PO |
| `20261229.28` | [制单反建订单](migration/versions/V20261229.28__mps_reverse_order.sql) | 新增反建客户与来源识别，通过唯一键防重 |
| `20261229.29` | [物料加工产出](migration/versions/V20261229.29__cooperation_material_bom.sql) | 保存对应生产用料行，既有订单不按款号补来源 |
| `20261229.30` | [面辅料抽检](migration/versions/V20261229.30__quality_material_rates.sql) | 细分物料分类、批量和抽检方式，旧方案不回写历史检验结果 |
| `20261229.31` | [供应商报价与财审](migration/versions/V20261229.31__material_pricing_reviews.sql) | 增加供应商色号、颜色与分项报价，生效价唯一键包括财审生效状态 |
| `20261229.32` | [收发达量结案](migration/versions/V20261229.32__production_stock_close.sql) | 记录生产订单结案类型与比例，区分制单同步结案和独立结案 |
| `20261229.33` | [款号分项审核](migration/versions/V20261229.33__product_item_reviews.sql) | 增加体积、款图、附件、套装与用料审核信息，历史数据不追认 |
| `20261229.34` | [成品检验图档](migration/versions/V20261229.34__finished_images_and_bom.sql) | 增加产前图片、工艺部位及图片和用料检验来源 |
| `20261229.35` | [款号技术资料](migration/versions/V20261229.35__product_tech_links.sql) | 补齐洗唛、标准包装、报关、纸样与图样，按分组追溯文件归属 |
| `20261229.36` | [客户尺寸](migration/versions/V20261229.36__item_customer_measure.sql) | 在技术资料中扩展客户分组、裁剪号、配套号与尺寸原文 |
| `20261229.37` | [版单与工艺库](migration/versions/V20261229.37__product_pattern.sql) | 保存版单、样板文件和工艺引用关系 |
| `20261229.38` | [分段运价与进出口档案](migration/versions/V20261229.38__freight_trade.sql) | 增加送货地址默认标记、运价、审核历史及港口和进出口项目 |
| `20261229.39` | [合同主体与产能](migration/versions/V20261229.39__contract_agreement_capacity.sql) | 维护合同抬头、协议、工厂产能与用量引用，既有订单保留原来源 |
| `20261229.40` | [结算档案与账户变更](migration/versions/V20261229.40__payment_archives.sql) | 分别建立收付款用途、付款方式层级和收款账户审批记录 |
| `20261229.41` | [销售包装方案](migration/versions/V20261229.41__sales_packaging.sql) | 记录短溢、装箱规格、箱价和启用历史，不改历史销售单 |
| `20261229.42` | [人员与班组](migration/versions/V20261229.42__personnel.sql) | 记录业务员工、班组与日人力，独立于平台登录及授权 |
| `20261229.43` | [考勤与人事](migration/versions/V20261229.43__attendance.sql) | 分开保存班次等规则与排班、打卡、申请等业务记录 |
| `20261229.44` | [绩效与工龄奖](migration/versions/V20261229.44__performance.sql) | 分开保存规则和绩效记录，按有效任务或奖励月份限制重复 |
| `20261229.45` | [月工资与计件](migration/versions/V20261229.45__workpay_sheet.sql) | 按月登记工资、计件工时及调价与冲销流水 |
| `20261229.46` | [理化检验](migration/versions/V20261229.46__quality_physical.sql) | 来源单与理化任务分开，作废后释放来源占用 |
| `20261229.47` | [车间质检](migration/versions/V20261229.47__quality_workshop.sql) | 派工单或中标项目用料行各自限制有效任务重复，保留质检结果 |
| `20261229.48` | [检验项目与不良定义](migration/versions/V20261229.48__quality_criterion.sql) | 分层保存检验项目、级别值域和工艺不良 |
| `20261229.49` | [物料变更与条码](migration/versions/V20261229.49__material_changes_and_barcodes.sql) | 保留申请、旧值与合并去向，单独登记规格条码 |
| `20261229.50` | [送货与签收](migration/versions/V20261229.50__delivery_dispatch.sql) | 登记送货条码、赠量与图片，追溯签收生成的入库、调拨及加工领料 |
| `20261229.51` | [采购收货、入库及复检](migration/versions/V20261229.51__purchase_inbound_sources.sql) | 分离有效收货条码占用，记录入库方式、财审状态与复检转盘点来源 |
| `20261229.53` | [领料申请及出库](migration/versions/V20261229.53__notice_issue_plan.sql) | 追加申请、盘点、强制出库依据及领料配库追溯数据 |
| `20261229.54` | [裁剪计划与工票](migration/versions/V20261229.54__cutting_plan.sql) | 分开保存制单配码、排产、裁剪计划和分扎工票 |
| `20261229.55` | [派工交接](migration/versions/V20261229.55__dispatch_job.sql) | 追溯派工、上线、下线、交接和返工进度 |
| `20261229.56` | [辅料装框](migration/versions/V20261229.56__accessory_frame.sql) | 原库存单保留框码，另登记可释放的跨仓占用 |
| `20261229.57` | [调拨与条码](migration/versions/V20261229.57__stock_transfer_trace.sql) | 增加调入色规、释放跟单标记及条码状态，旧单保留原色规 |
| `20261229.60` | [成品入库追溯](migration/versions/V20261229.60__finished_receipt_links.sql) | 保存入库凭图、派工、匹数和关联销售出库单的版本 |
| `20261229.61` | [配货与销售出库](migration/versions/V20261229.61__stock_dispatch.sql) | 保存原配货与调拨关系，独立记录审价、财审和确认收货 |
| `20261229.62` | [成品改批与合并](migration/versions/V20261229.62__finished_lot_changes.sql) | 逐批追加变动记录，合并按库存调整单过账或冲销 |
| `20261229.63` | [裁片与半成品](migration/versions/V20261229.63__piece_stock.sql) | 单据与有向流水独立保存，按工票、仓库核对余额 |
| `20261229.64` | [成品装箱](migration/versions/V20261229.64__stock_packing.sql) | 分开保存计划、箱贴和单件码，按原库存明细追溯 |
| `20261229.65` | [预约与装运](migration/versions/V20261229.65__stock_transport.sql) | 分开保存装运任务及货品行，按来源类型追溯 |
| `20261229.66` | [客供来料加工](migration/versions/V20261229.66__stock_incoming.sql) | 独立保存做板、收发、结算及冲销流水，不计入自有库存 |
| `20261229.67` | [库存锁期](migration/versions/V20261229.67__stock_month_locks.sql) | 保留原月结状态，增加锁月标记和面辅料送货期间控制 |
| `20261229.69` | [财务账套与制证](migration/versions/V20261229.69__finance_voucher.sql) | 账套、模板、凭证共用主表，分录单独保存，上传仅模拟 |
| `20261229.70` | [应付与发票](migration/versions/V20261229.70__finance_payable.sql) | 分开保存提交、财审、主管、出纳、发票及行金额确认信息 |
| `20261229.71` | [销售预收](migration/versions/V20261229.71__finance_receivable.sql) | 记录来源销售单与合同，预收池保留关闭和恢复状态 |
| `20261229.72` | [成品及外协结算](migration/versions/V20261229.72__finance_settlement_line.sql) | 按来源与明细逐次保留结算结果，内部登记与冲销不发起付款 |
| `20261229.73` | [进出口发票及费用](migration/versions/V20261229.73__finance_trade_fee.sql) | 记录采购入库、销售出库、费用项目与异常费用单的来源 |
| `20261229.74` | [成本分摊](migration/versions/V20261229.74__cost_share.sql) | 分摊单关联工资来源，明细按制单或独立项目分配 |
| `20261229.75` | [成本盘点与金额月结](migration/versions/V20261229.75__finance_month_cost.sql) | 按仓库、成品或物料账及月份保存计价结果和锁定状态 |
| `20261229.76` | [报表行备注](migration/versions/V20261229.76__report_notes.sql) | 只登记报表资源与稳定业务键，备注值复用页面动态字段 |
| `20261229.77` | [产线日容量](migration/versions/V20261229.77__schedule_labor_capacity.sql) | 增加人数、人均小时和单件工时，既有容量不反推工时 |
| `20261229.78` | [定制单与生产通知](migration/versions/V20261229.78__custom_orders.sql) | 单头、明细和销售子款分表，保留销售行与转产关系 |
| `20261229.79` | [款号申请](migration/versions/V20261229.79__product_applications_and_item_workflow.sql) | 追溯申请与转款，保存设计款标志、款号审核和报价客户 |
| `20261229.81` | [生产订单审核与配比](migration/versions/V20261229.81__production_order_reviews.sql) | 以分区审核信息、箱数、零散量和工时保留处理依据 |
| `20261229.82` | [多币种报价](migration/versions/V20261229.82__sample_quote_schemes.sql) | 增加报价币种方案、工序及图片资料，旧报价不追补签名或财审状态 |
| `20261229.85` | [订单审批及任务](migration/versions/V20261229.85__order_task_approval.sql) | 追加审批事件与任务仓库，不代替原单审核状态 |
| `20261229.86` | [面料开发](migration/versions/V20261229.86__material_development.sql) | 保存开发单及其关联物料 |
| `20261229.87` | [设计任务与招投标](migration/versions/V20261229.87__order_projects.sql) | 分开保存项目和明细 |
| `20261229.90` | [业务操作权限](migration/versions/V20261229.90__business_followup_actions.sql) | 追加 0 个页面、60 个操作，不调整已有排序和授权 |
| `20261229.91` | [业务页面初始布局](migration/versions/V20261229.91__business_page_layouts.sql) | 为 65 个资源添加布局，不覆盖原配置 |
| `20261229.92` | [业务扩展菜单与权限](migration/versions/V20261229.92__business_extension_actions.sql) | 追加 61 个页面、1482 个操作，不调整已有排序和授权 |
| `20261229.93` | [销售订单成本](migration/versions/V20261229.93__sales_order_cost.sql) | 按销售单登记物料和普通费用，未录成本不生成利润 |
| `20261229.94` | [申购建议供应商](migration/versions/V20261229.94__requisition_supplier.sql) | 旧明细留空，继续使用单头供应商 |
| `20261229.95` | [单位换算排序](migration/versions/V20261229.95__material_conversion_order.sql) | 按原创建时间与主键倒序填充未删除且顺序为零的换算行 |
| `20261229.96` | [样衣逐件收发](migration/versions/V20261229.96__sample_stock_event.sql) | 追加逐件收发、借还及冲销流水，生产订单来源可用于报价和样品订单 |
| `20261229.97` | [托盘与箱贴](migration/versions/V20261229.97__basic_pallet.sql) | 保存托盘、仓库、库位及当前装盘关系，箱贴不能重复装盘 |
| `20261229.98` | [改价历史](migration/versions/V20261229.98__product_price_history.sql) | 区分货品价格与客户价格，记录调整前的有效期和金额 |
| `20261229.99` | [采购回复与催办](migration/versions/V20261229.99__purchase_reply.sql) | 新增超时天数、扣分、原因及登记与催复时间，登记与撤销追加事件 |
| `20261229.101` | [成品条码打印](migration/versions/V20261229.101__product_label.sql) | 按打印单和明细记录货品，不改既有条码及历史价格 |
| `20261229.104` | [财务台账季节](migration/versions/V20261229.104__finance_ledger_season.sql) | 保存款号与季节信息，不回填旧对账明细 |
| `20261229.105` | [产品共用参数](migration/versions/V20261229.105__product_price_ratio_size_translate.sql) | 按公司维护价格比例和尺码翻译 |
| `20261229.107` | [成品检验项目结果](migration/versions/V20261229.107__finished_criterion_results.sql) | 成品检验及明细记录检验项目来源与结果 |
| `20261229.108` | [应付提交复核](migration/versions/V20261229.108__finance_payable_review.sql) | 在应付单据上标记是否逐级复核，既有单据沿用原流程 |
| `20261229.110` | [物流派工计价](migration/versions/V20261229.110__product_dispatch_charge.sql) | 记录派工草稿的货品规格、计价系数和金额，每张派工单限一笔有效计价 |
| `20261229.111` | [整件外协入库结案](migration/versions/V20261229.111__cooperation_receipt_whole_outsource.sql) | 保存外协入库过账当时的整件标记，历史空值不按当前档案推定 |
| `20261229.112` | [采购进度逐行结案](migration/versions/V20261229.112__purchase_line_close.sql) | 追加行结案时间、人员和说明，保留原采购单与进度事件 |
| `20261229.113` | [样衣评审补图](migration/versions/V20261229.113__sample_review_pictures.sql) | 明细新增三张可选图片，主图及原坐标、批注不变 |
| `20261229.115` | [托盘操作权限修正](migration/versions/V20261229.115__business_permission_reconcile.sql) | 仅停用并隐藏 .92 的托盘 Webhook 操作，保留原主键和历史，不分配权限 |
| `20261229.116` | [供货分类](migration/versions/V20261229.116__srm_directory.sql) | 规范目录、物料节点与工艺映射 |
| `20261229.117` | [准入及档案变更](migration/versions/V20261229.117__srm_profile.sql) | 三态开票资格、申请和审批事件，保留原往来单位主档 |
| `20261229.118` | [供货关系](migration/versions/V20261229.118__srm_relation.sql) | 分类组合、状态与交接申请和审批记录 |
| `20261229.119` | [评分和公司配置](migration/versions/V20261229.119__srm_rules.sql) | 版本化评分规则及业务开关 |
| `20261229.120` | [评分及审批](migration/versions/V20261229.120__srm_score.sql) | 按组合留存当前分、分项、申请和历史 |
| `20261229.121` | [周期评估](migration/versions/V20261229.121__srm_review.sql) | 按合作起次、周期、中心生成评估与完成记录 |
| `20261229.122` | [选商事实](migration/versions/V20261229.122__srm_selection.sql) | 记录首次选择和采购生效时点，不倒推旧等级 |
| `20261229.123` | [内部询价](migration/versions/V20261229.123__srm_bid.sql) | 需求、行、分配、报价及定标事件，不接外部钉钉询价 |
| `20261229.124` | [供应商迁移](migration/versions/V20261229.124__srm_migration.sql) | 预检批次与逐行差异 |
| `20261229.125` | [物料转供](migration/versions/V20261229.125__material_supplier_history.sql) | 物料增加来源信息，新增转供历史 |
| `20261229.127` | [收款账户复核](migration/versions/V20261229.127__partner_account_review.sql) | 账户及变更单增加银行、票税和原始值，存量变更按原范围处理 |
| `20261229.128` | [供应商页面布局](migration/versions/V20261229.128__srm_page_layouts.sql) | 初始化十个资源，保留现有公司布局与个人偏好 |
| `20261229.129` | [供应商管理菜单](migration/versions/V20261229.129__srm_menus.sql) | 新增供应商管理和面辅料库菜单与动作，保留旧菜单，不授予任何角色或个人 |
| `20261229.130` | [供应商配置入口](migration/versions/V20261229.130__srm_settings_menu.sql) | 将组织与周期、业务开关移到系统支撑下的供应商配置，保留原操作主键，原页面更名为评分规则 |
| `20261229.131` | [面辅料档案入口](migration/versions/V20261229.131__material_archive_entries.sql) | 隐藏两个重复导航，保留原路由和授权，面料、辅料仍各自独立 |
| `20261229.132` | [选商报表封存](migration/versions/V20261229.132__srm_selection_edition.sql) | 保存本次选商事件集合或等级分布依据，按创建人和开放账号区分版本 |
| `20261229.133` | [评估补扫结果](migration/versions/V20261229.133__srm_review_scan.sql) | 每个供货组合保留最近一次补扫时间与结果，不回填未扫描的组合 |
| `20261229.134` | [供应商异常中心和封存操作](migration/versions/V20261229.134__srm_edition_incident_menu.sql) | 新增异常中心、查询与重试，以及查看本人封存版本和封存报表两个操作，不预授权 |
| `20261229.135` | [员工等级和技能分类](migration/versions/V20261229.135__personnel_dictionaries.sql) | 按字典编码补齐两个目录，保留已有名称与状态，不预置业务取值 |
| `20261229.136` | [分段考勤和日月冻结](migration/versions/V20261229.136__attendance_segments_freeze.sql) | 班次允许第二和第三时段，按员工及考勤日或月份记录冻结状态 |
| `20261229.139` | [额外奖励期次](migration/versions/V20261229.139__performance_bonus_term.sql) | 旧奖励回填为第一期，按员工、占用月份和期次去重，任务绩效不设期次 |
| `20261229.140` | [标准包装分拆](migration/versions/V20261229.140__product_standard_pack_parts.sql) | 仅标准包装子行可引用套装组成，旧包装保持空关联 |
| `20261229.141` | [款号申请关联报价](migration/versions/V20261229.141__application_quote_link.sql) | 增加报价唯一引用，转款前不允许关联报价，历史申请不补配 |
| `20261229.148` | [样品订单转产占用](migration/versions/V20261229.148__sample_production_link.sql) | 按目标生产单保留来源样品订单及版本，限定有效占用，旧单不按款号补配 |
| `20261229.149` | [采购引价来源](migration/versions/V20261229.149__material_pricing_purchase.sql) | 记录采购单和首条来源行，按供应商、采购单和未停用行去重，旧报价不回填 |
| `20261229.150` | [逐批签收与联动单据](migration/versions/V20261229.150__delivery_lot_signatures.sql) | 按入库单登记送货、数量及联动调拨或领料，按既有签收关系回填 |
| `20261229.153` | [品质项目多上级](migration/versions/V20261229.153__criterion_extra_parents.sql) | 仅检验内容和不良定义可另选上级，保留原层级，历史行新增列为空 |
| `20261229.155` | [默认理化项目](migration/versions/V20261229.155__physical_default_tests.sql) | 检验项目按物测类别设置上下限，旧项目保留空值 |
| `20261229.157` | [生产订单英文颜色](migration/versions/V20261229.157__production_color_name_en.sql) | 单独保存英文颜色，不覆盖客户颜色或款色 |
| `20261229.158` | [生产通知技术资料](migration/versions/V20261229.158__custom_order_technical_snapshot.sql) | 保存按款确定的尺寸、工艺及文件引用，不回填历史单据 |
| `20261229.159` | [销售结案调拨](migration/versions/V20261229.159__sales_close_transfers.sql) | 留存销售行结案时生成的调拨单，供逆向核对 |
| `20261229.160` | [立项特批与分标结算](migration/versions/V20261229.160__project_awards.sql) | 增加特批原因、逐标段中标结果与单价、合同和保证金退回记录，保留历史整单结果 |
| `20261229.161` | [企划系列与设计分配](migration/versions/V20261229.161__design_task_allocations.sql) | 项目明细可指定系列和设计师，历史项目不回填 |
| `20261229.164` | [样衣计件工作号](migration/versions/V20261229.164__sample_work_code.sql) | 同一样品订单、员工和工作号限制重复计薪，不推断旧行归属 |
| `20261229.167` | [工序分批交接与返修](migration/versions/V20261229.167__dispatch_batch_progress.sql) | 已签收的派工补记整单量，另记本轮累计修复量，车间质检允许分批返修 |
| `20261229.171` | [跨计划合箱](migration/versions/V20261229.171__packing_bundle.sql) | 按外箱码查找联合过账的装箱计划，不改原内箱和库存来源 |
| `20261229.172` | [销售订单预发件码](migration/versions/V20261229.172__sales_piece_codes.sql) | 在结案调拨字段后增加待分配件码集合，已装箱件码仍以原装箱记录为准 |
| `20261229.174` | [裁片与半成品收货箱码](migration/versions/V20261229.174__piece_receipt_box.sql) | 保存收货时的实箱标签，不回填历史单据 |
| `20261229.175` | [记账凭证来源与调价科目](migration/versions/V20261229.175__finance_voucher_sources.sql) | 按凭证关联多个原单，限制同账套有效来源重复占用，保留原有单来源关联 |
| `20261229.176` | [发票分票](migration/versions/V20261229.176__finance_invoice_parts.sql) | 票号扩至 1300 字符，按登记顺序另存各票原币金额，原单票不拆分 |
| `20261229.179` | [进出口凭据与分摊](migration/versions/V20261229.179__trade_fee_allocations.sql) | 保存凭据、船名航次、起讫港和按体积分摊依据，不改原有凭据 |
| `20261229.180` | [销售出库合票来源](migration/versions/V20261229.180__trade_fee_invoice_lines.sql) | 合票另存同一销售出库单的全部来源行，原单行引用继续保留 |
| `20261229.182` | [核销时点](migration/versions/V20261229.182__finance_match_times.sql) | 新增核销确认和撤回时间，旧记录无时间证据时留空 |
| `20261229.183` | [运价币种](migration/versions/V20261229.183__freight_currency.sql) | 运价及审核历史可关联币种，保留未标币种的原记录 |
| `20261229.184` | [出口发票出库行占用](migration/versions/V20261229.184__trade_fee_claim.sql) | 按销售出库行限制有效发票重复占用，按财务单据索引反查 |
| `20261229.190` | [业务联动操作权限](migration/versions/V20261229.190__business_action_permissions.sql) | 在原业务页面追加操作点，按已有页面和查询权限核对，不自动分配授权 |
| `20261229.194` | [菜单导航分组](migration/versions/V20261229.194__navigation_groups.sql) | 新增纯目录并按用途调整既有节点，保留原页面主键、路由、操作和授权 |
| `20261229.195` | [检验项目打印预览](migration/versions/V20261229.195__criterion_print.sql) | [核对查询入口及残留授权](checks/检验项目_打印核对.sql)，只追加一项操作，不自动授权 |
| `20261229.196` | [成品入库单名称](migration/versions/V20261229.196__finished_receipt_names.sql) | 将「自制成品入库单」改为「成品入库单」，将预约与装运的「转自制入库」改为「转成品入库」，保留原节点和权限 |
| `20261229.197` | [档案互通](migration/versions/V20261229.197__archive_sync.sql) | [升级与恢复](#档案互通升级与恢复)；客户编码扩至 255 字符，新增对照、回执和合并记录 |
| `20261230.01` | [逐接口字段限制](migration/versions/V20261230.01__open_endpoint_fields.sql) | `open_endpoint` 增加可空的 `field_rules`，已有授权沿用账号和代办权限上限 |
| `20261230.02` | [外部来源绑定](migration/versions/V20261230.02__open_source.sql) | 新增 `open_source`，分别限制同一应用和资源下的外部标识与本地主键唯一 |
| `20261230.03` | [外部供应商](migration/versions/V20261230.03__supplier_external.sql) | `partner_archive` 增加接入状态和依据，不回填现有档案 |
| `20261230.06` | [外部已办记录](migration/versions/V20261230.06__external_record.sql) | 新增 `open_external_record`，保存独立的单头、明细快照与来源版本 |
| `20261230.07` | [外部已办菜单](migration/versions/V20261230.07__external_record_menu.sql) | 在系统管理下增加一个页面和五个操作点，不写角色、个人或应用授权 |
| `20261230.08` | [外部供应商本地停用](migration/versions/V20261230.08__supplier_local_disabled.sql) | 在往来单位档案上记录本地停用或清退，防止外部恢复时自动启用。见[升级与恢复](#外部供应商本地停用升级) |
| `20261230.09` | [外来凭证账套占用](migration/versions/V20261230.09__finance_voucher_external_claim.sql) | 新增 `finance_voucher_external_claim`，回填有效外来凭证使用的账套与外来号，见[升级与恢复](#外来凭证账套占用升级) |
| `20261230.10` | [物料颜色明细](migration/versions/V20261230.10__material_colors.sql) | 面料、辅料的颜色由色号数组转换成有序的色号及名称明细，详见[颜色升级](#物料颜色升级) |
| `20261230.11` | [出口发票分行计价](migration/versions/V20261230.11__trade_fee_invoice_items.sql) | `finance_trade_fee` 增加可空的 `invoice_items`，只用于新分行票，见[升级与恢复](#出口发票分行计价升级) |
| `20261230.12` | [班组工时继承与产线刷新](migration/versions/V20261230.12__personnel_capacity_inheritance.sql) | 日人力增加工时来源，生产线日容量增加可空唯一来源，见[升级与恢复](#班组工时继承与产线刷新升级) |
| `20261230.13` | [进出口发票与费用申请打印](migration/versions/V20261230.13__trade_fee_print.sql) | 登记打印预览操作，见[升级与恢复](#发票打印与面料开发升级) |
| `20261230.14` | [临时面料和开发明细](migration/versions/V20261230.14__material_development_lines.sql) | 建立临时面料、开发单明细两张表，原单不回填，见[升级与恢复](#发票打印与面料开发升级) |
| `20261230.15` | [面料开发操作](migration/versions/V20261230.15__material_development_actions.sql) | 登记六个业务操作及明细列管理，见[升级与恢复](#发票打印与面料开发升级) |
| `20261231.01` | [款号下单许可](migration/versions/V20261231.01__product_item_order_allowance.sql) | 给款号增加许可标记、允许时间和一致性检查，见[升级与恢复](#款号下单许可升级) |
| `20261231.02` | [款号下单操作](migration/versions/V20261231.02__product_item_order_actions.sql) | 新增允许下单和取消下单两个独立操作，不写授权 |
| `20261231.03` | [款号技术资料审核](migration/versions/V20261231.03__product_item_tech_reviews.sql) | 增加尺寸表、工艺说明的只读审核状态及检查约束，见[升级与恢复](#款号技术资料审核升级) |
| `20261231.04` | [技术资料审核操作](migration/versions/V20261231.04__product_item_tech_review_actions.sql) | 登记四项审核和撤审操作，不写授权 |
| `20261231.05` | [款图与技术附件行审核](migration/versions/V20261231.05__product_item_file_reviews.sql) | 新增两个文件组的行状态和审核记录，先核对历史绑定，见[升级与恢复](#款图与技术附件行审核升级) |
| `20261231.06` | [文件行审核操作](migration/versions/V20261231.06__product_item_file_review_actions.sql) | 新增款图、技术附件各自的行审核和撤审，不写授权 |
| `20261231.07` | [款号阶段权限](migration/versions/V20261231.07__product_item_stage_actions.sql) | 仅登记查询正式款、查询设计款、编辑正式款，先完成[预检与授权核对](#款号阶段权限升级) |
| `20261231.08` | [货品条码长度](migration/versions/V20261231.08__product_barcode_length.sql) | 货品规格主条码、打印明细条码扩大至 150 字符，外部码扩大至 100 字符，见[升级与恢复](#货品条码长度升级) |
| `20261231.09` | [生产明细订单规格](migration/versions/V20261231.09__production_order_sku.sql) | 订单明细增加规格主键、版本和原单条码，见[逐项核对](#生产订单明细规格升级) |
| `20261231.10` | [款号转正时间](migration/versions/V20261231.10__product_item_formal_time.sql) | 记录最近一次由设计转正式款的时间，历史不回填，见[升级与恢复](#款号转正时间升级) |
| `20261231.11` | [独立领用来源](migration/versions/V20261231.11__notice_independent.sql) | 为领料通知增加库存物料及款号用料来源，见[升级与恢复](#独立领用来源升级) |
| `20261231.12` | [制单样衣账](migration/versions/V20261231.12__mps_sample.sql) | 新建借还单并给库存单增加可空来源，见[升级与恢复](#制单样衣账升级) |
| `20261231.13` | [制单样衣账菜单](migration/versions/V20261231.13__mps_sample_menu.sql) | 在生产管理登记 1 个页面、14 项独立操作，无授权数据 |
| `20261231.14` | [样衣配码派工](migration/versions/V20261231.14__sample_assignments.sql) | 原样单行和排期任务各增加一个可空关联，见[升级与恢复](#样衣配码派工升级) |
| `20261231.15` | [裁剪工票打印](migration/versions/V20261231.15__cutting_ticket_print.sql) | 新增一个独立操作，见[检查与恢复](#裁剪工票打印升级) |
| `20261231.16` | [制单开裁许可](migration/versions/V20261231.16__mps_cut_allowance.sql) | 新增制单只读许可标记，默认未允许，见[检查与恢复](#生产制单开裁许可升级) |
| `20261231.17` | [开裁权限](migration/versions/V20261231.17__mps_cut_actions.sql) | 登记允许开裁、取消开裁两个独立操作，不授予角色、人员或应用权限 |
| `20261231.18` | [制单样衣账独立布局](migration/versions/V20261231.18__mps_sample_layout.sql) | 初始化一份空布局，见[检查与恢复](#制单样衣账布局升级) |
| `20261231.19` | [产线正班与加班人时](migration/versions/V20261231.19__schedule_labor_split.sql) | 保存班组刷新时的正班与加班人时，历史不回填，见[检查与恢复](#产线正班与加班人时升级) |
| `20261231.20` | [进口单结构及初始布局](migration/versions/V20261231.20__finance_import_bill.sql) | 新增三张业务表和独立空布局，见[检查与恢复](#进口单升级) |
| `20261231.21` | [进口单菜单](migration/versions/V20261231.21__finance_import_bill_actions.sql) | 新增一页及十六项操作，见[检查与恢复](#进口单升级) |
| `20261231.22` | [面料工艺目录与初始布局](migration/versions/V20261231.22__material_technique.sql) | 新增 1 张表与 1 份独立空布局 |
| `20261231.23` | [面料工艺目录菜单](migration/versions/V20261231.23__material_technique_menu.sql) | 1 个页面和 12 项操作，见[检查与恢复](#面料工艺目录升级) |
| `20261231.24` | [材质分类树和材质图册](migration/versions/V20261231.24__material_gallery.sql) | 2 张空表、2 份空布局，见[检查与恢复](#材质图册升级) |
| `20261231.25` | [材质分类与图册入口](migration/versions/V20261231.25__material_gallery_menu.sql) | 2 个页面、28 项操作，不预授权 |
| `20261231.26` | [面料加工工序与明细](migration/versions/V20261231.26__material_process.sql) | 4 张空表、1 份空布局、1 个空字典，见[检查与恢复](#面料加工工序升级) |
| `20261231.27` | [面料加工工序入口](migration/versions/V20261231.27__material_process_menu.sql) | 1 个页面、16 项操作，不预授权 |
| `20261231.28` | [工位方案与设备组](migration/versions/V20261231.28__workstation_plan.sql) | 新增 4 张表及 2 份布局，详见[工位方案升级](#工位方案升级) |
| `20261231.29` | [工位方案菜单](migration/versions/V20261231.29__workstation_menu.sql) | 仅新增两个页面和 30 项操作，未授角色、个人、范围或应用 |
| `20261231.30` | [年度企划结构](migration/versions/V20261231.30__annual_plan.sql) | 依赖 .29 主线，新增年度企划和分配四表及两条空布局 |
| `20261231.31` | [年度企划菜单](migration/versions/V20261231.31__annual_menu.sql) | 仅新增年度企划、企划分配两页和 29 个独立操作，见[核对及恢复](#年度企划与分配升级) |
| `20261231.32` | [来料加工工序及单据关联](migration/versions/V20261231.32__process_incoming.sql) | 新增两表与专用工序空布局。历史来料不回填。详见[核对脚本](checks/来料加工工序_核对.sql) |
| `20261231.33` | [来料加工工序菜单](migration/versions/V20261231.33__process_incoming_menu.sql) | 在工序档案下新增页面、六项业务和七项设计操作，不预授角色、个人或应用。见[检查与恢复](../../docs/02-业务领域/工序领域/来料加工工序.md) |
| `20261231.34` | [明细列管理](migration/versions/V20261231.34__business_detail_rows.sql) | 五个原页面各增加一个独立的明细列管理操作，见[升级与回读](#明细列管理与草稿导入升级) |
| `20261231.35` | [企划与工位明细导入](migration/versions/V20261231.35__plan_row_imports.sql) | 在工位方案、年度企划与企划分配各增加一个导入操作。依赖 .34 和配套的明细工作簿接口 |
| `20261231.36` | [销售出库凭图](migration/versions/V20261231.36__stock_sale_proof_images.sql) | 在库存单据保留原首图并增加可空附图列，见[升级与回读](#销售出库凭图升级) |
| `20261231.37` | [报价按生产单刷新](migration/versions/V20261231.37__quote_production_materials.sql) | 报价单增加一个独立操作，见[升级与回读](#报价按生产单刷新升级) |
| `20261231.38` | [业务员工工序技能](migration/versions/V20261231.38__personnel_employee_operation.sql) | 新增员工与工序评定关系，不回填历史员工 |
| `20261231.39` | [业务员工工序技能操作](migration/versions/V20261231.39__personnel_employee_operation_actions.sql) | 业务员工页增加七项操作，见[升级和核对](#业务员工工序技能升级) |
| `20261231.40` | [计时工单与页面初始布局](migration/versions/V20261231.40__workpay_hours.sql) | 新增工单和空布局，保留已存工资行 |
| `20261231.41` | [计时工单菜单](migration/versions/V20261231.41__workpay_hours_menu.sql) | 生产管理下新增页面与 17 个操作，见[升级和核对](#独立计时工单升级) |
| `20261231.42` | [样单转外协来源](migration/versions/V20261231.42__sample_processing.sql) | 先给外协单头新增三列及唯一索引，再给明细新增两列。两步分别核对 |
| `20261231.43` | [按样单建外协单](migration/versions/V20261231.43__sample_processing_menu.sql) | 样品订单增加一项操作，不授予角色或个人，见[升级和核对](#样品订单转外协升级) |
| `20261231.44` | [计时工单正班和加班](migration/versions/V20261231.44__workpay_hours_split.sql) | 增加两列和分项合计约束，见[升级和核对](#计时工单正班和加班升级) |
| `20261231.45` | [职务等级档案和员工变更](migration/versions/V20261231.45__personnel_grade.sql) | 新增两张表和职务等级空布局，原等级文字与工资不变 |
| `20261231.46` | [职务等级菜单](migration/versions/V20261231.46__personnel_grade_menu.sql) | 人事考勤新增页面和操作，见[升级和核对](#职务等级升级) |
| `20261231.47` | [配货配比](migration/versions/V20261231.47__stock_allocation_ratio.sql) | 新增 1 表 15 列，不回填原单 |
| `20261231.48` | [配货配比菜单](migration/versions/V20261231.48__stock_allocation_ratio_menu.sql) | 原有配货单页增加 2 个操作，见[升级和核对](#配货配比升级) |
| `20261231.49` | [派工交接登记](migration/versions/V20261231.49__dispatch_handover.sql) | 新增 1 表 9 列，保留旧派工，见[升级和核对](#派工交接登记升级) |
| `20261231.50` | [裁剪责任人](migration/versions/V20261231.50__cutting_crew.sql) | 新增 1 表 9 列，旧裁剪单不回填，见[升级和核对](#裁剪责任人升级) |
| `20261231.51` | [复制版单工时](migration/versions/V20261231.51__pattern_ie_copy.sql) | 原版单页增加 1 个操作，不改表和历史资料，见[升级和核对](#版单工时复制升级) |
| `20261231.52` | [制单成本归集](migration/versions/V20261231.52__mps_cost_closure.sql) | 新增 1 表 12 列，原确认和工资不变，见[升级和核对](#制单成本归集升级) |
| `20261231.53` | [核算归集与结案权限](migration/versions/V20261231.53__mps_cost_closure_actions.sql) | 仅在制单成本核算下新增 4 个动作，见[升级和核对](#制单成本归集升级) |
| `20261231.54` | [版单尺码比](migration/versions/V20261231.54__pattern_size_ratio.sql) | 新增一张空表，按版单与本款尺码唯一。见[升级和核对](#版单尺码比升级) |
| `20261231.55` | [版单尺码比导入权限](migration/versions/V20261231.55__pattern_ratio_import.sql) | 仅新增版单独立导入动作，不预授角色、个人和开放应用 |

## 版单尺码比升级

1. 确认 .53 完成，校验备份、环境、版本和脚本摘要。暂停款号、版单、菜单与授权写入。留存表、索引、菜单和现有授权快照。[只读核对](checks/版单尺码比_核对.sql) 最后一条统计只能在 .54 完成后执行。新表应不存在，原单、款号和款码结构一致。`DEVELOPMENT_ROOT` 到 `PRODUCT_PATTERN` 的有效页面和动作链唯一。不得存在同名、同序、同权限或悬空授权。
2. 只执行一次 [.54](migration/versions/V20261231.54__pattern_size_ratio.sql)。按[产品分册](../../docs/01-全局架构/数据库表结构/产品.md#product_pattern_size_ratio)核 13 列、排序规则、3 组索引、2 个检查约束和空表。DDL 会隐式提交，失败时停止并核对实际结构。有部分结果或定义不符时不得重跑，按备份和实际差异制定恢复。
3. 保持停写，复查菜单末号及原权限。严格模式同一会话逐句执行一次 [.55](migration/versions/V20261231.55__pattern_ratio_import.sql)，插入须只影响一行。原末号 5680 时新动作应为 5681，排序 16，权限 `product:pattern:importSizeRatios`。保留排序 12 的动态列导入、15 的工时复制。提交前失败回滚未提交事务。若结果未知只读核对实际表和菜单，不重发。
4. 开放写入前确认无预授，无历史业务变更，更新配套程序并核对开放目录。五个入口各自默认关闭。若回退，先停写并核对实际使用、授权及审计，保留已写入的系数和历史，不直接删除表、菜单或授权。

## 制单成本归集升级

1. 确认 `20261231.51` 已完成。停写制单、成本、分摊、工资和授权，核对目标库、严格模式及可恢复备份。保存原核算、工资、菜单、角色、个人、数据范围、布局与应用路由清单。先执行[结构核对](checks/制单成本归集_核对.sql)和[动作核对](checks/制单成本归集动作_核对.sql)。新表不存在，根目录到原页和三个依赖动作必须唯一，拟增权限、同位排序及悬空授权均无冲突。
2. 仅执行一次 [.52](migration/versions/V20261231.52__mps_cost_closure.sql)。做[完成后核对](checks/制单成本归集_完成后核对.sql)，仅一张空表、12 列、主键及联合唯一键、三个有效约束，确认所有原始清单未变化。DDL 不能事务回滚，失败时停止写入，核实版本和实际结构，必要时按备份恢复。
3. 保持停写，复查动作清单和菜单末号。原末号 5676 时 [.53](migration/versions/V20261231.53__mps_cost_closure_actions.sql) 只增加 5677 至 5680。严格模式同一会话逐句执行一次，四个插入各影响一行。检查 `MPS_COST` 的顺序 21 至 24，原制单结案归集排序 20 保留。失败回滚未提交事务。提交结果不明时只核对，不重放。
4. 对照原授权及应用逐项核对，恢复写入前不得有自动授权。部署匹配版本后按需分别授予查询、采集、结案及解结权限。已有核算结案时禁止仅退回不识别结案保护的旧版服务。恢复须同步核算事件、原确认、工资、分摊和授权，保留已发生的业务及审计记录。

## 版单工时复制升级

1. 确认 .50 已完成，停写菜单及授权，留存业务、结构、菜单、角色、个人及开放应用快照。执行[只读核对](checks/版单工时复制_核对.sql)，确认父页及原操作唯一、旧字段结构无误、无排序、名称、权限或悬空绑定冲突。
2. 严格模式下，在同一会话逐句执行一次 [.51](migration/versions/V20261231.51__pattern_ie_copy.sql)。原菜单最大主键加一，只增加版单页排序 15 的 `product:pattern:copyIe`。提交后重做只读核对，原权限不变，无预授权，核对完成后再启用匹配版本并按需独立赋权。
3. 未提交时原会话回滚。提交结果不明先复核，禁止重放、按编号批量删除或改写旧单。已启用后需回退时停止该写入口和开放授权，保留目标已写动作、原始来源键及审计，核对匹配版本后恢复。旧版本写回动作可能丢失新来源键，不允许直接降级后继续编辑。


## 裁剪责任人升级

1. 确认主线已至 `.49`。停写裁剪计划、工票和业务员工，保留恢复点。运行只读的[执行前核对](checks/裁剪责任人_核对.sql)，确认目标库、严格模式、来源列、`cutting_crew` 不存在及计划和工票汇总。
2. 只执行一次 [.50](migration/versions/V20261231.50__cutting_crew.sql)。运行[完成后核对](checks/裁剪责任人_完成后核对.sql)，确认 9 列、主键、同岗员工和序号两个唯一索引、员工索引、两个启用的检查约束。恢复写入前新表为空，失配及顺序异常均为 0，重读计划和工票汇总应完全一致。
3. 本次不改菜单或授权。按需授予 `cuttingPlan` 与 `cuttingPlanCreate` 的各岗字段权及员工来源和范围。核对普通无责任人计划、多岗多人、同岗重复拒绝、不可见成员保护、审核前失效和撤审。员工登记不生成工票工资。
4. 建表会隐式提交。结果不明先停写并核实，禁止重复执行。恢复写入前可按备份恢复全库。已有登记时须保留计划和岗位关联，停写后另审恢复方案，勿直接删表或回到忽略人员登记的版本。

## 派工交接登记升级

1. 确认主线已至 `.48`。停写派工、人员、班组、仓库和库位，保留可核实的恢复点。运行只读的[执行前核对](checks/派工交接_核对.sql)，检查目标库、严格模式、五张来源表的列名及类型，确认 `dispatch_handover` 尚不存在，保存派工分状态汇总。
2. 只执行一次 [.49](migration/versions/V20261231.49__dispatch_handover.sql)。运行[完成后核对](checks/派工交接_完成后核对.sql)，确认 9 列、派工主键、仓库和库位两个二级索引、两个启用的检查约束。恢复写入前登记数和失配数均为 0，重读原派工汇总应完全一致。
3. 本次不回填、不改授权或菜单。按需授予派工的四个独立字段及对应来源查询和范围，先核对普通交接，再核对选择班组、跨仓拒绝、分批签收及逐级冲销。新表仅登记地点，库存数量不变。
4. 建表会隐式提交。若结果不明先停写并核实，禁止重复执行。恢复写入前可按备份恢复全库。已有有效登记时应保留派工与登记的一致状态，停写后另审恢复方案，勿直接删表或回到无法识别登记的版本。

### 配货配比升级

1. 核准环境、备份和主线 .46。停写配货、发货、菜单和授权，先执行[配货配比核对](checks/配货配比_核对.sql) A、B 节。原库存单及明细、成品出库下的配货单和查询、按箱转出、打印预览操作须齐全。新表、动作、排序、悬空绑定须无冲突。
2. 单独执行 [.47](migration/versions/V20261231.47__stock_allocation_ratio.sql) 一次，再核对 A、C 节。新表 15 列含有效原行生成列、主键、组内唯一索引、3 项检查约束，无外键，字符集及排序同主库要求。新表应为空，原两表统计不变。DDL 隐式提交，结果不明先核实，缺失或部分异常时停下审查，不重跑。
3. 单独执行 [.48](migration/versions/V20261231.48__stock_allocation_ratio_menu.sql) 一次。严格模式同一会话，每条插入各一行，再核对 B 节排序 54、55 和菜单最大号增加二。原角色、个人和应用授权不变。事务未提交可回滚，已提交或状态不明先核对，确需修复须按备份恢复或另审增量。
4. 首次使用前再按职责分配查看、编辑 `stockAllocate.ratios` 和独立动作。核对保存、尾包、逐行核平、重复转出及全部草稿作废后重办。历史配货无配比仍按原流程办理。

### 职务等级升级

1. 核对 [职务等级核对脚本](checks/职务等级_核对.sql) 与当前实例、备份、严格模式和 .44 状态。检查两张新表、一份布局、页面入口、操作标识、排序和连续 19 个空闲菜单主键，无预留授权冲突。
2. 单独执行 [.45](migration/versions/V20261231.45__personnel_grade.sql) 一次。新建档案及员工变更留痕两表，合计 31 列，初始化一份空布局。核对 16 和 15 列、5 和 4 个索引、各 3 个 CHECK、排序规则与空布局。既有员工、工时与薪资不回填。DDL 会隐式提交，若部分执行成功请保留现场并核对实际对象，禁止直接重跑。
3. 单独执行 [.46](migration/versions/V20261231.46__personnel_grade_menu.sql) 一次。在同一连接中核对“人事考勤”下的原员工页面及查询、修改动作。核对新增 1 页、18 操作、角色及个人新增授权数均为 0。未提交遇冲突先回滚，已提交时保留操作及授权证据，不在现场手改旧菜单或 ID。
4. 同步发布匹配的前后端，按[操作说明](../../docs/02-业务领域/基础档案领域/职务等级与员工关联.md)核查档案、来源和薪资权限。需要回退时暂停写入和新增授权，按确认的备份或独立纠正增量恢复。已产生变更历史时必须保留记录，不直接删除新表。

### 计时工单正班和加班升级

1. 确认主线 .43、公司库、备份和恢复点，暂停计时、工资和授权写入。在强制执行 CHECK 的 MySQL 8 严格模式下运行[只读核对](checks/计时正班与加班_核对.sql)，核准原 26 列、五项有效约束及总量。发现同名分项或约束时停在当前版本核实。
2. [执行 .44](migration/versions/V20261231.44__workpay_hours_split.sql) 一次，复核原工时和工资总量未变，现有 28 列、六项有效约束。运行[分项核对](checks/计时正班与加班_完成后核对.sql)，开放写入前分项行数与异常行数均应为零。按角色成对检查新字段的查看和编辑权限。
3. DDL 隐式提交。尚未恢复写入且分项行数为零时，停用新版应用，按审批的恢复点撤回本次变更。若已有分项写入，保留两列和约束，禁止删列或用历史合计反推明细。事故恢复按备份和日志核准完整业务一致性。

### 样品订单转外协升级

1. 在 .41 完成并核实后，暂停样品订单、外协、菜单与授权写入。核实结构和业务备份可恢复。按[来源和菜单核对](checks/样品订单转外协_核对.sql)先运行 A、B、C 与菜单查询。保留原表类型、排序规则、索引和外键、数量与版本合计及权限摘要。新五列和唯一键必须均不存在。样品订单页、原查询、转生产和收发冲销各唯一。操作码、同名、同位置和待分配菜单主键无历史授权。D 区在对应列就绪后分步查询。
2. 执行 .42 第一条 `ALTER TABLE cooperation_document`，核对 A、B、C 和 D 第一项。三个新列均可空，`active_sample_order_id` 为存储生成列，`uk_coop_active_sample` 是仅此一列的唯一键。再执行 .42 第二条 `ALTER TABLE cooperation_line`，核对 A、B、C 及 D 两项。两个明细新列均可空。表排序规则、外键、旧索引和业务摘要不变，历史行的来源均为空。两条 DDL 各自隐式提交。若只完成第一条，核实现场与上述单头结果一致后只处理未完成的明细部分。
3. 保持停写，在严格模式的同一连接内执行 .43 一次，出错立即停并回滚未提交的菜单事务。复核菜单最大号仅增加一，`SAMPLE_ROOT` 下 `SAMPLE_ORDER` 页新增「按样单建外协单」一项，排序 60，前后端权限均为 `sample:order:transferProcess`，无角色和个人自动授权。检查业务摘要与来源列无变化。版本匹配后再开启业务，按[配置和验收说明](../../docs/02-业务领域/订单与采购领域/报价与样衣.md#样品订单转外协)明确分配外协「来源样品订单」和各业务权限。
4. 出错保留现场，禁止直接删列、按编号删菜单或重放已执行脚本。未开放写入时可在同一维护窗口按原备份整体验证恢复。投入使用后先停用涉及来源的写入，保留单头、明细、扩展、版本、关联和审计，按一致快照恢复匹配版本。在旧服务未包含来源保护的情况下不能恢复外协或样单写入。

### 独立计时工单升级

1. 在主线 .39 后核对公司库、迁移记录、备份和恢复点。暂停人员、计时、工资、派工、裁剪、菜单、授权与页面设计写入。使用强制 CHECK 的 MySQL 8 严格模式。运行[只读核对](checks/计时工单_核对.sql)，确认员工月份、工资来源唯一键，新表与布局不存在，父菜单和查询权限唯一，排序 108、权限码、组件路径与新增 18 个连续菜单主键均可用。
2. 独立执行一次 .40。建表隐式提交，新布局另用显式事务。核对 26 列、一个主键、六个业务索引、五条强制 CHECK、空表和 `workHours` 唯一初始布局。若中断须先查实际结果，仅审阅未完成部分，不可整版重放。
3. 在一个连接中单独执行一次 .41。错误即停并在原连接回滚。菜单按当前最大主键递增，标准 .39 末项为 5635，.41 新增 5636–5653。核对父级、排序、上下文和前后端动作，确认无默认角色、个人或外部应用授权。另按实际职责授予工单动作、字段和记录范围。
4. 配套服务和管理端均就绪后再恢复业务写入。旧工资及 `HOURS` 行不回填。回退前暂停关联业务并保存新增单据、工资来源、设计值、审计和授权。未产生新业务时可从同一恢复点成套恢复。已有 `TIMED` 引用时旧服务无法识别，须保全现场并复核整套恢复，不能只回退程序或清空新增表。


### 业务员工工序技能升级

1. 在主线 .37 完成后，核准公司库、版本清单、备份和恢复点。暂停员工、工序、页面设计、菜单及授权写入。使用支持强制 CHECK 的 MySQL 8 严格模式，先执行[只读核对](checks/业务员工工序技能_核对.sql)。新表和七个动作应不存在，当前人事考勤目录下的业务员工菜单、查询和修改动作应精确匹配，七个连续主键不得有遗留授权。
2. 独立执行一次 .38，复核 11 列、一个主键、三个业务索引、三条强制 CHECK 和零业务行。该 DDL 隐式提交。中断后核对实际结构，禁止重放或自动删除已存在对象。
3. 在同一连接的独立事务中执行 .39。核对七个新增动作、父项、上下文和连续主键，角色及个人链接均应为零。若事务中出错则立即停止并在原连接回滚。已提交后先核对实际增量，禁止重复执行。此处不自动分配角色、个人或应用授权。
4. 安装配套服务端与前端后才恢复业务写入。既有员工主档、工序、技能文字、工资和公司页面布局保持不变。新增分组复用 `personnelEmployee` 当前发布版本。管理员按职责另授技能动作与字段。
5. 若需回退，先停用新增入口和相关写入，保全员工版本、技能行、明细动态值、授权与审计。无后续业务时可从同一恢复点整体恢复。已有新业务时保留现场并评估成套恢复，不能仅回退代码后继续删除工序，也不能单独删表、清空关系或覆盖授权。

### 报价按生产单刷新升级

1. 按主线完成 .36，核实版本回执、目标库和可恢复备份。停写业务、菜单、角色、个人及开放应用授权，保留原始摘要。先查[报价按生产单刷新核对脚本](checks/报价按生产单刷新_核对.sql)。`DEVELOPMENT_ROOT` 下原 `SAMPLE_QUOTE`、查询、修改、按工序重算工费均须唯一有效。记录最大菜单号，核实排序 58、名称、独立权限码和预留的新编号无冲突或残留授权。
2. 在同一连接、严格模式下执行一次 .37。仅新增一项操作，父级和上下文均为原报价页，名称「按生产单刷新用料」，网页和接口权限同为 `sample:quote:refreshProduction`。不改表结构、旧报价、生产单、原字段或原有授权。
3. 停写期间复查核对脚本。原定位不变，最大菜单号加一，第二项仅一条新操作且启用并可见，角色及个人关联均为零，报价合计不变。原应用不自动获得新接口。按需另行授权，并在授权刷新后核对原权限及新动作可见性。
4. 非预期影响立即停止，确认未提交时回滚。结果不明或已提交时按版本和实际业务键核查，切勿重放、套用其他库编号或直接删除菜单。恢复须先核清启用后的授权和业务变更。

### 销售出库凭图升级

1. 先完成 .35，核准目标库、版本回执、可恢复备份和停写窗口。执行[凭图核对脚本](checks/销售出库凭图_核对.sql)中标记“仅升级后执行”之前的查询，保留按单据类别分列的单据数、首图数、版本合计与删除数。应有 `receipt_image`、`receipt_origin_id`，附图列和同名约束均不存在。发现已有部分结构时停止核查。
2. 支持强制检查约束的主库只执行一次 .36。该 DDL 隐式提交，只增加可空列和约束。保持停写并执行完整核对脚本。原汇总不变，附图列为可空的 `varchar(179)`，字符集及排序规则继承 `stock_document` 表设置，约束须启用，最后两项计数均为零。确认无历史回填、菜单或授权变化后再启用配套服务与页面。
3. 仅在独立验收草稿验证上传、移除和版本冲突，历史单只读。遇到异常立即停写，按版本回执核对结构和备份。附图列启用后，旧服务不能完整校验多图审核。已有附图时保留整组数据，先核清新增业务，禁止直接降级写入、删列或重放脚本。

### 明细列管理与草稿导入升级

1. 新库按原基线顺序完成 `20261231.33`。存量库先核对版本回执、目标库与备份，保持业务、菜单、角色、个人和开放应用授权停写。记录原菜单、授权、字段、范围、定义与布局摘要。两个版本各在同一连接和严格模式下执行自己的事务，遇错立即停止并回滚当前未提交事务。
2. 先查[业务明细列管理](checks/业务明细列管理_核对.sql)。按序核对面料加工工序、工位方案、年度企划、企划分配、阶梯损耗与采购价。五个页面、各自原查询和编辑页面动作必须唯一有效，位置、同名操作、权限与连续五个菜单号均未被占用。最后一页由 `20261228.69` 登记，`20261229.194` 将其在物料管理下的排序改为 10。按实际页面业务键和路径定位，不套用其他库的主键。
3. 执行 .34 后用同一核对脚本回读。仅按上述顺序增加五项 `明细列管理`，排序均为 205，前后端权限依次为 `design:materialProcess:rows`、`design:workstationPlan:rows`、`design:annualPlan:rows`、`design:annualAllocation:rows` 和 `design:materialPricing:rows`。每行父级与上下文均指向同一原页面，业务键和原主键保持不变。
4. 再查[企划与工位明细导入](checks/企划与工位明细导入_核对.sql)。三页的查询及上一步明细列管理操作须唯一，连续三个菜单号和各自排序空闲。执行 .35 并回读。按工位方案、年度企划、企划分配顺序分别新增 `workstation:plan:import`、`annual:plan:import`、`annual:allocation:import`，排序分别为 11、8、9。两次升级均只新增菜单。初装时角色、个人和应用没有自动获得操作，原有授权、布局、动态值及业务数据保持不变。
5. 断连或提交结果不明时先独立只读核对该步，保留原始回执和备份。不重发已发送的操作，不删除或重排已存在的菜单。只有上一版已完整核实且下一版确实未发时才可继续下一版。后续复核 .27、.29、.31 的原页面检查结果时须分出追加的明细列管理和导入项，不能用升级后的总操作数替换原批次回执。
6. 按需独立配置页面设计、字段查看与编辑、查询、范围及业务动作。仅配置列需要 `rows` 和相应设计权限。已经发布的明细按生效的查看、编辑和业务权限办理。对[工位方案](../../docs/02-业务领域/仓储与生产执行领域/工位方案与设备组.md)及[年度企划与分配](../../docs/02-业务领域/订单与采购领域/年度企划与设计师分配.md)分别核验授予、撤销、草稿预览、主单保存、重开和过期版本拒绝。

### 面料加工工序升级

1. 新装或增量升级均先完成 `20261231.25`。停止业务、字典、布局、授权和菜单写入并备份。使用[只读核对](checks/面料加工工序_核对.sql)记录菜单、布局、字典最大号。面料管理、开发单和查询操作必须唯一有效。四表、空布局、字典编码、页面排序 9、预留菜单号、范围 1094、字段及开放应用授权均不能有占用。
2. `.26` 四段建表各自隐式提交。逐段回读 `SHOW CREATE TABLE`，比对建表原文的列、类型、默认值、注释、键、生成列、检查约束及排序规则。头表、工序、用料、工艺依次为 16、18、27、11 列，含主键的索引数依次为 7、5、6、3，强制检查数依次为 3、3、3、2，业务行数均为 0。再在同一连接中执行布局及字典事务，新增 `materialProcess` 版本 0 的 `{"fields":[],"actions":[]}` 空布局和 `material_process_craft` 空字典，均为原最大号加一。原布局与原字典不得改变。
3. `.27` 单独在同一连接内执行菜单事务。只读核对确认连续新增 17 行，页面排序 9，业务操作共 9 项，页面设计操作共 7 项，权限双列、上下文及父级均一致。原有菜单、角色、人员、字段、范围、应用和业务资料均不得改变。启用新版服务前完成两步，避免旧库缺表使面辅料合并、删除或外发工序与款号删除检查失败。
4. 任一步失败立即停止。未提交的事务先显式回滚。提交状态不明时由备份、实际结构与只读结果核实已完成部分，保留停写，按缺口评审前向补齐。禁止删除原表、覆盖旧布局或重放已完成的建表及事务。若需整库恢复，使用已批准的恢复方案。业务验收见[面料加工工序](../../docs/02-业务领域/物料领域/面料加工工序.md)。

### 材质图册升级

1. 新装和已有库均先按主线完成 `20261231.23`。停止业务、上传、菜单及授权写入，备份并运行[只读核对](checks/材质图册_核对.sql)。上级、开发单和查询操作应唯一有效，记下两个起始主键。表、布局、菜单、分类排序 7 和图册排序 8 不能有占用。确认类型 18 和 `private/material/gallery/` 的文件数为零，两个范围 1090、1091、应用、权限、动态值、历史事件及预留菜单号均无冲突。已有结果或脚本中断时先查证，不能按名称或版本数字猜测缺失部分。
2. 按一次 `.24` 原顺序执行两段建表和布局事务。DDL 会隐式提交。先后各一次 `SHOW CREATE TABLE material_gallery_category` 和 `SHOW CREATE TABLE material_gallery`，核对列、键、生成列、注释、排序规则及强制检查与原文件完全一致。两表起始均零行，各 15 列、5 个索引含主键、3 个检查。两份布局按分类、图册顺序各新增 1 条，版本和更新人为 0，布局文本为 `{"fields":[],"actions":[]}`。原表、业务行和原布局均不变。
3. 单独在同一连接、事务内按 `.25` 添加分类页和 13 项操作、图册页和 15 项操作。重跑只读核对，连续新增 30 行，其余行和既有授权均不变。两页各有查询、新增、修改、删除、导出、移类和 7 项页面设计操作，图册另有审核和撤销审核。上传沿用 `support:file:upload`，不可给普通用户补通用文件查询来绕过来源验证。读取、编辑、删除、范围、字段、设计与开放路径分开授权。
4. 任一阶段失败即停止。未提交的事务先显式回滚。提交结果不明时用备份、只读核对和原 DDL 逐项核账。完成部分不可重放，不删既有数据，不把旧材质名、采购料号或历史文件迁入新图册。保留停写，按实际缺口评审前向修复，必要时按批准的整库恢复方案恢复。服务启用前确认上两步均完成，私有目录已纳入现有备份策略且无静态映射。业务验收见[材质图册](../../docs/02-业务领域/物料领域/材质图册.md)。


### 面料工艺目录升级

1. 新库按基线与上表逐版安装，存量库先核实已应用文件及分支。升级前停止业务、菜单、设计与授权写入，备份菜单、原有布局、扩展值、通知、角色、个人、应用及相关业务表。执行[只读核对](checks/面料工艺目录_核对.sql)，确认只有一个可用的面料管理上级和开发单查询操作，排序 6、资源、路径、菜单业务键、预留主键及授权无占用。记录菜单与布局下一个主键。
2. 仅在表和布局均不存在时执行 .22。建表隐式提交，复核 [17 列](../../docs/01-全局架构/数据库表结构/物料.md#material_technique)、主键和 4 项辅助索引、4 个检查约束。布局总数及不同资源数各增加 1，materialTechnique 资源、主键、空布局、版本 0 与发布人 0 必须匹配。保留所有旧布局与原数据。
3. 严格模式下单连接执行 .23。仅接受预检主键起的 13 条连续菜单记录，页面放在面料管理下，操作依次为查询、新增、修改、删除、导出、编辑页面、字段管理、布局管理、必填管理、按钮管理、删除动态字段、发布页面。核对两端权限相同，操作与上下文都指向本页。原有授权和配置不变。正式使用前独立授予菜单、操作、字段及范围 1089，开放接口默认关闭。
4. 两份增量均只执行一次。.22 重跑会与已有表或布局冲突。.23 不提供重跑或补发，必须先核对预检结果。建表后中断、事务响应未知或部分安装均先停写、留存当前状态并按对象核实，未提交事务回滚，已提交部分通过备份恢复或另行评审修复增量。不得删表、重编号或覆盖已发布设计。回退应用前先保护新建目录及引用关系。

### 进口单升级

1. 空库按基线逐版升级，存量库核对已执行到 20261231.19 且两版本未执行。暂停采购入库、贸易档案、进口费用、授权和页面发布写入，保留可恢复的结构、业务、布局及授权备份。分阶段执行[只读核对](checks/进口单_升级核对.sql)。先确认三张目标表和同名布局不存在，财务目录与进出口费用查询入口唯一，菜单 35 号位置、路径、权限键及即将使用的 17 个菜单主键均无冲突。记录两个起始主键、原有表和授权计数。
2. 在同一严格模式连接执行一次 [V20261231.20](migration/versions/V20261231.20__finance_import_bill.sql)。先建进口单、有效批次占用和费用关系三表，字段数分别为 21、6、6，索引数为 6、2、2，均为空表。仅在结构全部建成且未有同名布局时执行文件末尾的独立事务，恰新增一条 `financeImportBill` 空布局，初始版本与更新人均为 0。旧费用、采购入库及授权不变。
3. 确认结构和布局正确，再在同一严格模式连接执行一次 [V20261231.21](migration/versions/V20261231.21__finance_import_bill_actions.sql)。只接受新增一页、九项业务操作和七项设计操作。页面和操作按预检主键顺序连续占用 17 个键，未授权给角色、用户或开放应用。复核初始布局不变、原授权及历史数据未改动后再配套升级应用。新页面按[进口单](../../docs/02-业务领域/财务往来领域/进口单.md)独立授权。
4. 任一失败、超出预期或结果不明立即停止。DDL 隐式提交，禁止重放建表。核对三表、布局、权限、迁移历史和校验值。结构完成而布局失败时仅处理缺失的布局，不重复建表。菜单事务确认尚未提交才能回滚。已提交的部分与备份对照后按审批的差异修复或整体恢复。若已有业务、扩展、费用或授权引用，先停写保留现场，禁止删除表、关系或菜单恢复旧版。

### 产线正班与加班人时升级

1. 新库从原基线按主库升级顺序到 `20261231.18`。存量库核对安装历史，确认产线日配置表及原工时列、来源键、唯一索引和约束完整。暂停所有产能和排产写入，核实备份及恢复点。执行[只读核对](checks/产线正班与加班人时_核对.sql)记录结构、行数、已关联数、版本和人时汇总。两个新列及新检查约束应均不存在。只要任一已存在，先核对对应分支和安装历史，不能重复执行。
2. 严格模式下执行一次 [V20261231.19](migration/versions/V20261231.19__schedule_labor_split.sql)。整条 ALTER 隐式提交。结构核对中新增两个允许空值的 decimal(9,2) unsigned 字段和一个启用检查约束，原索引、业务汇总、菜单与授权均不变。启动匹配版本前查验如下结果，两个计数均应为 0。

```sql
SELECT COUNT(regular_person_hours) AS regular_count, COUNT(extra_person_hours) AS extra_count
FROM supply_schedule_capacity;
```

3. 在获准的验证环境通过[班组刷新与宏观计划](../../docs/02-业务领域/仓储与生产执行领域/生产排产与工时产能.md#正班与加班人时)核对新配置、合计未变的换班、权限收回、旧档缺项和已有排产保护。开放平台及既有排产保持原口径。新增列不预设角色、应用、操作或字段权限。
4. 失败或结果未知先停写，回读表结构与业务汇总。只有刚升级、持续停写、两列仍全部为空且没有后续版本依赖时，才能在核实备份的前提下配合旧程序执行[空快照回退](recovery/产线正班与加班人时_空快照回退.sql)。首条保护约束会拒绝存在快照的表。第二条同时移除保护约束、本次检查和本次两列，客户端遇错立即停止。中断时先查实际约束，不能重放已提交语句。已产生快照或有新版本依赖时保留现场，按完整恢复点或后续修复增量处理。回退后复核原先汇总并按现行版本管理规则记录实际恢复状态。

### 制单样衣账布局升级

1. 新库从 `20261223.07` 基线按本表和适用分支升级至 `20261231.17`。存量库先核对实际结构和已安装的脚本，勿重放旧版本。保持页面发布、样衣业务和授权停写，备份 `support_page_design`、动态值、按钮事件、样衣账、菜单和授权。执行[布局核对](checks/制单样衣账布局_核对.sql)，记录下一主键。已安装[排产档案兼容布局](#排产档案升级)的标准环境有 206 份独立布局（含 `apsNode`、`apsWorkflow`、`apsPeriod`）。未安装该分支的主线有 203 份。应先辨明分支，不为凑数执行其他兼容脚本。`mpsOrder` 恰有一份，`mpsSample` 尚无布局、动态值、事件或动态字段授权。确认资源唯一索引、样衣账表及页面、14 个操作和开裁前置项均正确。存在历史分支、同名资源或遗留数据时停止比对，保留原发布内容。
2. 在同一严格模式连接中执行一次 [V20261231.18](migration/versions/V20261231.18__mps_sample_layout.sql)。只接受新增 1 行，核对总数与不同资源数均增加 1，含排产档案兼容布局时各 207，未安装该分支时各 204，新增主键等于预检记录，资源为 `mpsSample`，发布版本和发布人均为 0，字段和按钮列表为空。对照备份确认所有原有布局、动态值、按钮事件、业务单据、自动化设置和授权不变。页面、字段、操作、数据范围和开放接口仍分别授权。
3. 完成核对后再启动匹配版本。在获准的验证环境以有权账号查询 `GET /admin/pageFields/mpsSample/extensions`、打开[制单样衣账](../../docs/02-业务领域/仓储与生产执行领域/生产制单.md#制单样衣账)并核查借还单读写。原制单布局与样衣账相互独立。开放应用未单独授权时不能访问。
4. 出错立即停止并回滚未提交的事务。结果不明时只回读实际布局和业务记录。已存在的资源禁止覆盖或重放。如需恢复，先停写并保全后续发布、动态值、事件及授权，按同一时点备份恢复或复核独立修正方案，禁止仅删除布局行。

### 生产制单开裁许可升级

1. 在 `20261231.15` 已完整升级的隔离库先演练。生产变更只由人工执行。暂停制单、裁剪、排产、公司配置、菜单和授权写入，核对目标、严格模式和可恢复备份。保留制单、裁剪、配置、菜单、角色、个人和应用授权的升级前快照。运行[只读核对](checks/生产制单开裁许可_核对.sql)。原列数 4、原强制约束 3、默认配置检查 1、页面及查询点各 1。新增列、约束、两个操作、各项冲突及残留授权数均为 0。记录父键和两个连续候选主键。已存在同名对象、相同业务键、历史分支或未核实配置时先停下比对。
2. 单独执行一次 `V20261231.16`。DDL 可能阻塞读写并隐式提交。复查 `mps_order.cut_allowed_flag` 紧跟 `closed_by_production`，为非空 `tinyint unsigned`，默认 0。核对 `chk_mps_cut_allowance` 已强制执行，已有单据许可全部为 0，件数、状态、版本及原配置未变。不按历史裁剪回填，不写 `business_automation`。
3. 再次核对脚本，新增列与约束各 1，其余预检仍须符合第一步。使用同一严格模式连接执行一次 `V20261231.17`。只接受实际插入 2 行。核对 `MPS_ORDER` 下排序 53、54 的按钮、上下文、前后端权限码及预检记录的主键，`actions` 和 `exact_actions` 均为 2。此时原排序检查会命中这两行，应逐项核实。检查没有新增角色、个人或应用授权。继续完成[制单样衣账布局升级](#制单样衣账布局升级)，再启用对应版本服务，刷新权限后按需分别授权。公司开关默认关闭。
4. SQL 报错或影响行数异常立即停止，回滚未提交事务。菜单脚本不防重放，重复执行可能生成重复权限。任何预检不符、已有部分变更或影响行数异常均不得重发。DDL 只完成一部分、连接中断或提交结果未知时先回读，再依据备份恢复或审阅单独修复增量。启用后若需退回先停写并停用入口，保留已签发许可和关联裁剪历史，禁止直接清空字段或删授权。

### 裁剪工票打印升级

主线完成 `20261231.14` 后，确认已安装裁剪计划与工票及批量转裁剪计划。只增加 `CUTTING_PLAN` 下排序 13 的“打印工票”，不新增业务字段，不修改工票和授权。

1. 停止菜单、角色、人员和开放应用授权写入。备份菜单、角色菜单、个人授权和应用路由，核对目标库及备份可恢复性。运行[只读检查](checks/裁剪工票打印菜单_核对.sql)，仅单行 `ready=1` 时继续。同名、同码、排序被占、主键残留授权或原菜单异常时停止核对。
2. 在同一严格模式会话执行一次 [V20261231.15](migration/versions/V20261231.15__cutting_ticket_print.sql)。仅在原菜单、查询授权和下一主键无冲突时插入 1 行。核对新动作的父级、上下文、排序、名称以及前后端 `cutting:plan:print`，确认角色、人员及应用授权均无变化，再按需单独授权。
3. 重放会被预检拦截。若未按预检执行且发现插入 0 行，停止并核对原记录，不能按成功登记。报错立即回滚未提交事务。提交结果未知时先回读，禁止盲目重发。已提交需撤销时先停用入口，核对新增授权和后续业务变更，依据备份审阅独立修正增量。

### 样衣配码派工升级

1. 按主线先核对 `20261231.13` 已完成。暂停样衣排期、评审返修、进度、产能、工资和外部写入，核实目标库及备份可恢复。只读检查 `sample_line` 已有 `repair_line_id`，没有 `order_line_id`、`schedule_line_id`、`chk_sample_assignment_keys`，原表主键、`idx_sample_order` 与 `idx_sample_lines` 完整。记录各类型单头数、行数、主键及版本、件数、返修与计件占用。若同名结构已存在，先检查来源和数据，不重放。
2. 只执行一次 [V20261231.14](migration/versions/V20261231.14__sample_assignments.sql)。单表 DDL 隐式提交，约束检查可能占用元数据锁。验证两个新增列紧跟 `repair_line_id`，均为可空无符号大整数且历史值全空。核对约束及旧单数量、版本、主键、累计件数、返修关系和工资占用均未变化。无新增菜单、数据范围或自动授权。再按主线核对 `20261231.15` 裁剪工票打印步骤。
3. 同步客户端和开放应用的新增排期行参数。核实 `sampleSchedule` 的 `orderLineId`，`sampleProgress`、`sampleCapacity` 的 `orderLineId` 和 `scheduleLineId` 及各自新增资源，按职责授予查看、新增和编辑权，同时核对样单、款号阶段、人员、节点与原单详情授权。旧单无键保持原样，不按文本回填。参见[派工与报工](../../docs/02-业务领域/订单与采购领域/样衣返修与试排.md#按配码派工与报工)。
4. 在获准的验证环境检查同色多行和同节点跨人累计、独立返修、历史无键、报工占用、撤审、撤权与重复请求。升级失败先停写核实结构和事务，不能假定 DDL 已回滚。恢复前保全新增关联、单头版本、返修与计件变更。若已写入有效绑定，不能只删列或仅退回旧应用，须先核销关联并复核依赖或整体恢复一致的备份。恢复后核对单数、件数、占用和授权。

### 制单样衣账升级

1. 核对目标库主线到 `20261231.11`。停写相关服务、作业、权限管理和菜单，备份并验证可恢复。只读核对 `mps_sample` 不存在，`stock_document` 有 `target_warehouse_id`，无 `mps_sample_id` 和 `chk_stock_mps_sample_kind`。记录库存单数量、各状态行数、单据版本、成品批次和余额。核对无在途长事务、无表名、列名、权限或脚本冲突，确认 `ZY` 单据前缀、数据范围 774 和日志类型 1088 未被占用。
2. 执行一次 [V20261231.12](migration/versions/V20261231.12__mps_sample.sql)。两个 DDL 会隐式提交，校验库存约束需要检查旧单，预留锁表窗口。核对空表 30 个字段、主键及 5 个其他索引，`stock_document.mps_sample_id` 全空，原库存单主键、版本、状态、批次余额不变。既有样衣借还、样衣仓和历史库存单均不自动转入新账。部分成功时停在现场，对照备份和实际结构恢复，禁止重放。
3. 只读核对 `SUPPLY_BOM_ROOT` 下存在唯一启用可见的 `MPS_ORDER` 及查询操作 `mps:order:query`，路径及组件与脚本一致。父级排序 15 必须空闲。包含已删除菜单在内，检查 `MPS_SAMPLE`、页面路径、组件和 `mps:sample:`、`design:mpsSample:` 开头的接口、页面权限均无冲突。记录 `MAX(id)`，检查接下来 15 个主键和历史角色、个人、字段、开放接口、通配授权及范围规则不会误复用。发现冲突先停下核实。
4. 同一严格模式会话执行一次 [V20261231.13](migration/versions/V20261231.13__mps_sample_menu.sql)。禁止并发写菜单。执行失败立即停止并回滚事务。核对一个新页面的父级、排序及路径，以及 7 个业务操作、7 个设计操作各自的双端权限、上下文及排序。脚本不写任何授权，按实际职责另行批准页面、操作、字段、范围及开放接口。继续执行主线至[制单样衣账布局升级](#制单样衣账布局升级)。启用后通过系统授权维护刷新缓存并重新登录，检查普通账号缺权时不可借阅、审批或越范围查询。
5. 在获准的验证环境中选取真实制单批次，按[操作说明](../../docs/02-业务领域/仓储与生产执行领域/生产制单.md#制单样衣账)核对借出、部分归还、反审核、原单额度及库存余额。草稿不占量。已过账或已被使用的单据不得直接回退版本。恢复前先保全新单、库存来源、事件、批次、动态字段及授权增量。若已产生实际库存，先按业务依赖逆序处理并核对所有余额或整体恢复一致的备份，禁止仅删除样衣单、清空来源键或只回退应用。恢复后逐项复核历史资料、权限与菜单版本。

### 独立领用来源升级

1. 核对主库指纹、授权、已登记版本 `20261231.10`、本次审核结果及可恢复备份。停写后确认 `notice_line` 的 `ck_notice_line_source` 仍有效，旧行均符合生产或加工来源互斥条件。确认七个新增列和 `ck_notice_line_origin` 均不存在，留存行数、旧来源分布与角色授权基准。
2. 仅执行一次 [V20261231.11](migration/versions/V20261231.11__notice_independent.sql)。只调整 `notice_line` 一张表，增加七个可空字段并替换一个来源约束。DDL 会隐式提交，校验存量数据可能占用元数据锁。无订单、库存、菜单、字段授权和角色写入。
3. 回读表结构、旧行总数及来源分布，确认七个新列对原有行均为空，四类来源互斥，原权限不变。分开验证授权不足、受限批次、跨仓、并发占用、下游作废和冲销。完成后再按实际执行结果登记。
4. 若结果不明或核验失败，保持停写、停止后续升级并查明执行状态。不要重放。需要恢复时保全新业务记录，使用已核实备份及相符程序版本恢复，复验结构、授权和库存流水后再开放。

### 款号转正时间升级

1. 主线已到 `20261231.09`。暂停相关业务、导入和同步写入，核实实例、数据库、版本、脚本摘要和恢复方案。备份款号、规格、关联单据、权限及原表结构。核对 `SHOW CREATE TABLE product_item` 中已有 `design_flag` 且不存在 `formal_time`，记录主键、版本、阶段、款号、设计号、规格和引用关系用于对比。已有同名列或版本不符时先查明来源。
2. 仅执行一次 [V20261231.10](migration/versions/V20261231.10__product_item_formal_time.sql)。DDL 隐式提交，确保无长事务阻塞。确认只新增 `design_flag` 后的可空 `datetime` 列，默认值为 `NULL`。恢复写入前核实 `SELECT COUNT(*) FROM product_item WHERE formal_time IS NOT NULL` 为零，原有数据、权限和索引均未变。不得从建档时间、更新时间或设计状态推断历史时间。
3. 服务上线前复核阶段字段、转正时间和字段通配授权，按需给用户开放查看权。验证保留原码、自动发号、补规格、撤权、重复号和同批版本冲突。退回设计保留最近转正时间，直接新建的正式款没有转正时间。见[款号档案](../../docs/02-业务领域/产品领域/款号档案.md#正式款与设计款)。
4. 异常时保持停写并核实实际列定义，不重复提交。可保留新增列退回兼容版本，同时暂停转款，防止旧版漏记新动作。若已有业务写入，先保全新增的款号、转正时间、条码、单据及关联变化，再按批准的恢复方案核对并恢复，禁止直接删列或覆盖新业务。

### 生产订单明细规格升级

1. 主线已到 `20261231.08` 且货品条码扩长已核验。确认目标实例、库名、版本记录和脚本摘要一致。核实 `trade_order_line` 与 `product_sku` 的定义、涉及订单的服务版本、任务、数据同步和导入窗口。暂停相关写入，核实元数据锁、表大小和磁盘余量。
2. 备份原表定义、索引、完整明细和关联订单、款号、规格、字段权限、角色及个人授权。记录一致性备份位置及恢复验证结果，保留明细总数、主键、单号关联、版本和原业务列摘要。备份不得进入 Git 或测试报告。
3. 运行下方只读核查。确认两表均为 InnoDB，明细已有 `size_name` 和 `unit_name`，三列均不存在，规格主键为无符号大整数、版本为无符号整数、主条码最长 150 字符。定义或分支有差异先核实。

```sql
SELECT DATABASE() AS target_schema;
SELECT table_name, engine, table_collation, data_length, index_length
FROM information_schema.tables
WHERE table_schema = DATABASE() AND table_name IN ('trade_order_line', 'product_sku');
SELECT table_name, column_name, ordinal_position, column_type, is_nullable, column_default
FROM information_schema.columns
WHERE table_schema = DATABASE()
  AND ((table_name = 'trade_order_line' AND column_name IN ('size_name','sku_id','sku_version','sku_barcode','unit_name'))
    OR (table_name = 'product_sku' AND column_name IN ('id','version','barcode')))
ORDER BY table_name, ordinal_position;
SELECT COUNT(*) AS total_rows FROM trade_order_line;
```

4. 已核实获批目标后只执行一次 [V20261231.09](migration/versions/V20261231.09__production_order_sku.sql)。脚本只有一条 `ALTER TABLE`，不加索引、外键和默认绑定。执行后重复步骤 3 的只读检查，三列紧跟尺码、均可空且默认空，原单条码为 `varchar(150)`，原主键、行数、版本和原业务列不变。恢复写入前下列只读结果应为 0。

```sql
SELECT COUNT(*) AS unexpected_bindings
FROM trade_order_line
WHERE sku_id IS NOT NULL OR sku_version IS NOT NULL OR sku_barcode IS NOT NULL;
```

5. 隔离库验证中，重复执行应因已存在的列被拒绝。业务库不得用重跑验证。核对完整 150 字符主条码、前导零、有权新选、未选、同码多规格、失效规格、只读字段、品牌及款号范围变化、订单明细与报表一致、旧行仅修改数量和交期。保留原有菜单与应用授权。
6. DDL 会隐式提交。失败或中断后保持停写，复查三列和升级记录。全无才按批准流程续办，三列均已存在则只核对结果和记录，部分存在或定义不符先分析差异。尚未使用新字段可保留新增列并退回兼容应用。已经记录规格时先保全新数据，禁止直接删列、回填旧单或用旧备份覆盖新增业务，按核准的恢复方案处理。

### 款号下单许可升级

1. 主线已到 `20261230.15`，并已安装款号档案和流转功能时，先停止业务写入，核对目标库、分支最高版本及文件摘要。备份并验证可恢复的款号、菜单、角色及个人权限、开放应用授权。旧版本的款号数据和授权保留。
2. 检查 `product_item` 的两个新列及 `ck_product_item_order_allowance` 均不存在后执行 `.01`。DDL 会锁表并隐式提交。核对列位置、类型和约束，并按原主键核对行数、业务列、审核和版本均未变化。历史款号的下单标记为 0，时间为空。
3. 核实款号页面和查询权限对应唯一有效父菜单。确认排序 278、279 可用，新操作名称、权限码和待用主键未占用，旧授权不存在悬空匹配，两个开放路径的管理端及开放端授权键都不存在。用同一严格模式会话运行 `.02`。失败立即回滚，只有两个独立操作均精确匹配时才能继续。确认旧菜单及授权未变，新功能由有权管理员按需单独授权。外部应用默认关闭。
4. 上线前核对[款号申请与流转](../../docs/02-业务领域/产品领域/款号申请与流转.md)。三个下单开关初始均关闭，开启主开关前应先核对允许下单的款号。重试前先查实际结构和完整菜单，已成功的步骤不再执行。结果不明、部分安装或摘要冲突时保持停写，先复核差异。
5. 若只完成结构升级，可继续保留新增列并退回兼容的旧版本。若已启用下单限制，先停写并记录开关和新增业务变化，再关闭限制、收回新操作的授权。需要恢复库时先保全升级后业务记录，按批准的恢复方案从已核实的备份恢复受影响对象，并重核款号、菜单、权限与应用授权。不要直接在有新业务记录的库中删列或覆盖旧数据。

### 款号技术资料审核升级

1. 核实主线已到 `20261231.02`，目标环境未安装本次两份增量。停止写入，备份并核实可恢复的款号、技术资料、菜单、角色及个人权限、字段和开放应用授权。
2. 确认 `product_item` 中两列及对应检查约束均不存在后执行 `.03`。DDL 会锁表并隐式提交。按主键核对旧列和版本未变、历史记录两项均为 0。核对 `product_item_tech` 原正文及明细动态值未改变。
3. 确认款号档案及其查询操作唯一有效，排序位 280 至 283、四个新动作权限码及待用菜单主键均可用。检查待用主键和四条管理端及开放端路径没有遗留授权。严格模式同一会话执行 `.04`，任一步失败立即停止并回滚菜单事务。核对四项与原菜单的归属及权限，按需另授操作和字段，外部应用默认关闭。
4. 同步部署前后端，刷新权限，按[款号档案](../../docs/02-业务领域/产品领域/款号档案.md)核验各自审核、撤审、版本冲突、动态列和无权状态。回退前停止写入，保全新增的审核结果和操作记录，核对变更期间的业务增量后恢复匹配的备份和应用。已执行的脚本不得重放。

### 款图与技术附件行审核升级

1. 核对主线已到 `20261231.04`，目标库未安装本次两份增量。停止相关写入，核实可恢复的款号主档、款图、技术资料、附件关系、文件、菜单、历史审计及各类授权备份。
2. 先单独执行 `.05` 开头两项只读核对。第一项须为零行。若附件正文与有效绑定不同、JSON 主键无效或重复、缺少所属款号或文件，先按款号、真实文件键、原件和业务记录查明原因，保留原关系和历史顺序。需处理时另行审核数据修复脚本，修复后再复查。不得自动补绑、按文件名匹配、按数组位置推断归属或删除原记录。第二项列出已有整组状态却无有效行的旧款，可由原权限人撤整组审核。
3. 确认新列及检查约束不存在，同一严格模式会话执行 `.05` 其余部分。首项检查会在建列前重查，标量子查询返回多行即停止。两条 ALTER 分别隐式提交，随后在独立事务内只对有效款号、有效行且原组明确已审的记录回填审核状态。审核人和时间都留空。核对未审组及已移除行仍未审，旧主档和图片版本、原文件及 JSON 顺序未变，附件版本初始为 0。若中途失败，保持停写，记录已完成的 DDL，先核实结构和回填事务结果，不能整份重放。
4. 停写后先执行[行审核菜单核对](checks/款图及附件行审核菜单_核对.sql)，仅在结果一行且 `ready=1` 时继续。核实父菜单及查询动作唯一有效，排序 284 至 287、四个权限码、名称与拟分配主键均无冲突，管理端和开放端新路径、角色及个人没有悬空授权。停止菜单和授权并发写入，同一严格模式会话执行 `.06`。错误立即停止并回滚菜单事务。核对新增四个操作及旧授权未变。复查已有通配授权，按需单独授予行状态查看、各行动作及应用路径。整组原有权限继续有效。
5. 前后端同时部署后，核验[款图与技术附件行审核](../../docs/02-业务领域/产品领域/款号档案.md#款图与技术附件行审核)、并发冲突、内建款归属、已审保护、整组联动和无权回读。回退前停写并保全升级后新增的文件绑定、版本、审核轨迹和其他业务变化，撤回本次新增授权，按已核实的恢复方案恢复相配的结构、数据和应用并复核增量。旧应用会忽略独立行锁，不可在保留行审业务时直接降级继续写入。

### 款号阶段权限升级

1. 核实主线已到 `20261231.06`，目标库未登记这三个操作。停写菜单、角色和账号授权，保留变更前的操作、功能授权、字段、范围、应用接口及代办人清单，核实备份可以恢复。先按下方只读语句核对。仅当结果一行且 `ready=1` 才继续，保存父菜单与首尾主键。前置不符、存在同名同码、排序占用或悬空授权时先查明来源。禁止覆盖旧操作或直接删除冲突记录。
2. 同一严格模式会话执行 [20261231.07](migration/versions/V20261231.07__product_item_stage_actions.sql)。三次插入各影响一行，任一步出错立即停止并回滚未提交事务。按预检主键核对父菜单、关联菜单、排序 288 至 290、名称及前后端权限码。旧操作和原授权须保持不变，新增主键上暂时没有角色或个人授权。本脚本不具备幂等性，分配主键时也不排斥其他写入。若停写中断或最大主键变化，执行前重新核对。若提交结果不明，先查实际记录，不得重放。
3. **完成授权复核后再启用阶段限制。** 旧程序不执行新的阶段检查。切换前暂停相关网页、接口及异步业务，按[正式款与设计款授权](../../docs/02-业务领域/系统管理领域/角色与个人授权.md#正式款与设计款授权)核对角色、个人、应用及代办人。按批准范围逐项配置，复核调整前后的有效操作、可见款类和部门。包含仅有新增、导入、打印、技术维护或跨模块引用的账号。不要按旧查询权或开放接口白名单统一补权。
4. 核实相关人员、应用专用账号和代办人的权限缓存已换代。通过管理页调整权限会在提交后刷新，离线菜单脚本不会触发会话刷新。同步切换服务端与前端，校验正式、设计、双权、无权、撤销最后来源、隐藏阶段字段、正式款编辑、套装和代办交集。对照原单快照、实时引用和当前文件访问结果，核实不构成越权后再恢复业务。
5. 回退前保持相关入口停用，保存期间新业务、授权和审计记录。核清新增权限的直接与角色来源，再按审批恢复相配的授权、缓存和应用版本。旧服务会放宽已收窄的款类范围，未复核等效访问边界前不得恢复对外服务。菜单已成功登记时保留登记记录，禁止重复执行或覆盖升级后的业务数据。

停写后的只读核对只检查这次菜单安装条件。旧用户的授权等效性和应用访问范围另行核验。

```sql
WITH stage_parent AS (
    SELECT p.id FROM menu p JOIN menu a ON a.parent_id=p.id AND a.context_menu_id=p.id
    WHERE p.menu_no='PRODUCT_ITEM' AND p.menu_type=2 AND p.disabled_flag=0 AND p.visible_flag=1 AND p.deleted=0
      AND p.path='/business/product/item/list' AND p.component='/business/product/item/list.vue'
      AND a.menu_type=3 AND a.deleted=0 AND a.disabled_flag=0 AND a.visible_flag=1 AND a.perms_type=1
      AND a.api_perms='product:item:query' AND a.web_perms=a.api_perms
), base AS (
    SELECT (SELECT CASE WHEN COUNT(*)=1 THEN MAX(id) END FROM stage_parent) AS item_menu,
           CAST((SELECT COALESCE(MAX(id),0) FROM menu) AS DECIMAL(20,0)) AS last_menu
)
SELECT base.item_menu, base.last_menu+1 AS first_id, base.last_menu+3 AS last_id,
    (base.item_menu IS NOT NULL AND base.last_menu BETWEEN 1 AND 9223372036854775804
     AND (SELECT COUNT(*) FROM menu WHERE menu_no='PRODUCT_ITEM' AND deleted=0)=1
     AND (SELECT COUNT(DISTINCT a.sort) FROM menu a
          WHERE a.parent_id=base.item_menu AND a.context_menu_id=base.item_menu
            AND a.menu_type=3 AND a.deleted=0 AND a.disabled_flag=0 AND a.visible_flag=1
            AND a.perms_type=1 AND a.api_perms=a.web_perms
            AND (a.sort,a.api_perms) IN ((284,'product:item:imagesRowApprove'),(285,'product:item:imagesRowRevoke'),
                (286,'product:item:attachmentsRowApprove'),(287,'product:item:attachmentsRowRevoke')))=4
     AND NOT EXISTS (
         SELECT 1 FROM menu
         WHERE (parent_id=base.item_menu AND (sort BETWEEN 288 AND 290
                 OR menu_name IN ('查询正式款','查询设计款','编辑正式款')))
            OR CONCAT_WS(',',web_perms,api_perms) REGEXP
               '(^|,)[[:space:]]*product:item:(queryFormalItem|queryDesignItem|editFormalItem)[[:space:]]*(,|$)'
            OR parent_id BETWEEN base.last_menu+1 AND base.last_menu+3
            OR context_menu_id BETWEEN base.last_menu+1 AND base.last_menu+3
     )
     AND NOT EXISTS (SELECT 1 FROM role_menu WHERE menu_id BETWEEN base.last_menu+1 AND base.last_menu+3)
     AND NOT EXISTS (SELECT 1 FROM user_direct_permission WHERE menu_id BETWEEN base.last_menu+1 AND base.last_menu+3)
    ) AS ready
FROM base;
```

### 货品条码长度升级

依赖 `20261228.18`、`20261229.101`。暂停规格、打印制单和档案互通写入，确认具备同一时点的可恢复备份。用 `SHOW CREATE TABLE` 核对 `product_label_line.barcode`、`product_sku.barcode`、`product_sku.external_barcode` 原为 64 字符，两个主条码列非空，外部码可空，规格主条码有全列唯一索引 `uk_barcode`。两表须采用 `utf8mb4_0900_as_cs`。预留变更窗口，避免长事务持有元数据锁。

按脚本先扩打印明细再扩规格，仅执行一次。执行后按[产品分册](../../docs/01-全局架构/数据库表结构/产品.md#product_sku)核对三列长度、可空性、排序规则、唯一索引及原记录值、数量和权限。配套服务升级后，在隔离库验证 150 字符主码与 100 字符外部码可保存、查询并按主码制单，超长和重码被拒绝。自动组合条码沿用原有生成上限。

两个 `ALTER TABLE` 分别隐式提交，重复执行仍会申请锁。中断后保持停写，核实两表结构，只对未完成步骤单独审核补做。无新写入时可恢复备份及旧程序；已有写入时先保全并核对两端规格、打印明细、对照及回执。任一列有超过 64 字符的值均不得缩列或截断，待核准数据处置和恢复方案后再回退。

### 班组工时继承与产线刷新升级

依赖 `20261229.42`、`20261229.77`、`20261229.92`。停写并备份 `personnel_capacity`、`supply_schedule_capacity` 和菜单授权，检查 `inherit_hours`、`source_capacity_id` 及同名索引和约束尚未建立。按[班组工时和产线核对清单](checks/班组工时继承与产线刷新_核对.sql)逐项确认父菜单、查询入口和孤儿授权。脚本同一连接严格模式执行一次，遇错即停。两个菜单操作使用同一事务，发生异常立即回滚该事务，不预授任何角色、个人、字段或外部应用。存量人力默认手工固定，旧产能不关联班组。核对表行数不变、存量继承标记为 0、旧来源为空、唯一约束和两项检查约束生效。DDL 分步提交，异常时逐表核对定义并只补未执行项。回退先停写并导出新增来源与绑定，核对期间业务增量后按备份和配套应用恢复。

### 发票打印与面料开发升级

按 `20261230.13` 至 `20261230.15` 的顺序逐项核对。停写，备份并确认业务数据、菜单、页面设计及各类授权可恢复。按实际版本、文件摘要和已安装对象判断缺项。只执行缺失的增量。每份脚本在同一个开启严格模式的连接中完整执行，遇错立即停止。

1. **打印预览**依赖 `20261229.92` 的页面与 `20261230.11` 的分行快照。按[打印核对清单](checks/进出口发票_打印核对.sql)确认查询入口唯一且有效。若操作已完整安装，保留原授权并跳过。首次登记前核对名称、排序、权限和新主键无冲突、无遗留授权。执行 `.13` 后确认只有一个 `finance:tradefee:print` 操作。
2. **开发明细**依赖 `20261229.86` 的开发单。首次执行 `.14` 前确认两表均不存在。按[物料分册](../../docs/01-全局架构/数据库表结构/物料.md#material_development_temporary)核对新表初始为空、临时码唯一，明细按临时档案、单内顺序及非空正式面料分别唯一。开发单头、正式档案、库存和采购保持原样。
3. **面料开发操作**依赖 `20261229.92` 的开发单页面和 `.14` 两表。确认查询入口唯一，七个操作均未安装或已全部匹配。若只安装了一部分，或存在排序冲突、孤立授权、预占路由，先停下核实。完整执行 `.15` 后核对新建临时面料、修改临时面料、明细审批、明细驳回、正式建档、明细动态列导入预览和明细列管理各一项。三个版本均不预授角色、个人、字段或应用权限，逐项比对旧授权后再单独审批授权。

菜单脚本中断后，确认当前事务尚未提交再回滚。建表会隐式提交，有同名对象、结果不明或仅建一表时，保持停写并按实际结构单独审核缺项，禁止删表或整批重放。恢复时核对版本、数据、布局与权限。若已新增临时资料、审批或正式档案，先保全并核对对应关系，再按确认的恢复方案处理，禁止用旧备份直接覆盖。

### 开放平台与外部已办升级

适用于完成 `20261229.196` 的主库。本节覆盖 `20261230.01`、`.02`、`.03`、`.06`、`.07`，本批没有 `.04` 和 `.05`。先暂停业务、应用配置、菜单和授权写入，备份并验证可恢复，在隔离副本按顺序演练。保留原表数据、菜单主键、角色、个人、字段、数据范围和应用授权以便比对。

1. **执行前**核对升级记录与校验值。确认 `open_endpoint` 和 `partner_archive` 具备原结构，三列和两张新表尚未安装。确认 `SYSTEM_ROOT` 只有一个未删除且启用的节点，`EXTERNAL_RECORD`、`/system/external-record/list`、对应组件和 `system:externalRecord:` 开头的操作码均未占用。发现已安装对象或历史残留时先核实，不盲目重放。
2. **结构变更**每个脚本用同一连接完整执行，遇错即停。`.01` 识别已有的可空 JSON 列，`.02`、`.03` 和 `.06` 不可重放。核对两张新表为空，`open_source` 有两组业务唯一键，`open_external_record` 有一组业务唯一键和三个普通索引。按主键比对旧列不变，已有行 `field_rules`、`external_mode`、`external_basis` 都为空。字段与索引见[开放平台](../../docs/01-全局架构/数据库表结构/开放平台.md)及[往来单位](../../docs/01-全局架构/数据库表结构/往来单位.md#partner_archive)。
3. **菜单变更**禁止并发写菜单。`.07` 在一个连接内使用事务和当前最大主键分配新编号，重放会产生重复节点。提交后应仅新增 6 行，系统管理下有一个外部已办记录页面，查看、接收、更正、撤销和恢复各有一个操作，父级与上下文都指向该页面。原节点和既有授权保持不变。
4. **启用**先下线旧版网关与应用管理服务，确认所有节点已升级，再开放写入。按需逐项配置页面、操作、字段、记录范围和应用接口。旧版会忽略字段限制，启用限制后不能混用旧版。核对未授权调用被拒绝、重复来源不重复建单、仅展示的供方不能用于采购、外部已办不产生本地库存或资金流水。

中断时仅回滚确认未提交的事务。MySQL 结构变更可能已提交，核对列、索引、业务键和版本记录，仅补经审核的缺失步骤。回退前暂停外部调用，停用已配置字段限制的应用并保持停用。无后续写入时按已验证的同一时点备份恢复。有新增写入时先保全来源绑定、供应商档案、已办记录、相关业务数据和授权变更，核对后成套恢复，防止丢失绑定导致重建单据。

### 外部供应商本地停用升级

完成 `20261230.07` 后一次性执行 [V20261230.08](migration/versions/V20261230.08__supplier_local_disabled.sql)。仅新增 [partner_archive.local_disabled](../../docs/01-全局架构/数据库表结构/往来单位.md#partner_archive) 和初始化标记，原有功能、字段、数据范围和应用授权不变。无须重发历史来源。

1. 暂停档案、准入和外部同步写入，完成一致备份并核实可恢复。核对 `external_basis` 已存在、`local_disabled` 尚未创建、`partner_srm_profile.archive_id` 唯一。按有效供应商主键记录原状态、来源、版本和清退状态。若有未识别的接入状态或已清退且仍启用的异常记录，先核实，不直接切换。
2. 使用同一连接执行脚本，遇错即停。有效外部接入供应商中，已清退的档案和物料或采购获准但已停用的档案应置 1。其余均为 0，仅因外部展示、暂停或撤回而停用的不推断为本地停用。逐行核对原列不变及上述标记，再统一升级服务。复验本地停用后来源暂停与恢复不能自动启用，本地获权启用后可按原核准范围使用。
3. 同名列重放会失败。DDL 可能已提交，检查字段及回填结果，只回滚未提交的事务，缺失步骤单独审核后处理。无新写入时可按备份成套恢复。已有本地变更时须先保存并对账档案、启停申请和来源版本，暂停同步直至恢复本地停用保护，禁止新旧服务混写。

### 外来凭证账套占用升级

完成 `20261230.08` 后执行 [V20261230.09](migration/versions/V20261230.09__finance_voucher_external_claim.sql)。依赖 [V20261229.69](migration/versions/V20261229.69__finance_voucher.sql) 建立的凭证主表及其有效来源唯一键。新增[占用表](../../docs/01-全局架构/数据库表结构/财务往来.md#finance_voucher_external_claim)，不修改原凭证、分录、原单关联、角色或应用授权。

1. 暂停所有节点的凭证写入，包括导入、生成和作废。取得一致备份并确认可恢复。核对新表不存在，原表的 `uk_voucher_external` 生效。逐笔检查未删除、未作废且外来号非空的凭证，其账套存在、外来号非空白，同一账套内无重复，记录凭证主键、版本、账套及外来号用于比对。发现异常先停止。
2. 先建表，核对主键、两个唯一键和生成列，再执行单句回填，遇错即停。旧版每张有效外来凭证对应恰好一行，首次占用主键与凭证主键相同，账套和外来号一致，`released=0`、`live_marker=1`、`version=0`。手工、模板、已删除和已作废凭证均无回填行。核对原表行数、逐行原值与原有授权未变。
3. 统一升级服务后恢复写入，禁止新旧版本混写。用演示外来草稿从甲账套改到乙账套再换回，确认甲、乙两个账套均拒绝重复导入。作废后两笔占用均释放。同一凭证的再次保存不应重复占用。
4. 建表隐式提交，遇到同名表、重复占用或不明确的执行结果时保留现场，禁止重放。只回滚已确认未提交的事务。若已建空表，核清失败原因后只补经审核的回填。无后续写入可恢复同一时点的应用和数据库。有后续写入先停写、保全并核对凭证及全部历史占用，存在跨账套占用时禁止回退旧版服务，否则原账套可能重复制证。

### 物料颜色升级

在使用新版面辅料接口前，暂停物料、字典及作业写入，保存可恢复的 `material_item` 和字典备份。执行前核实同档色号没有重复、单档颜色数不超过 100，记录非空数组的档案数作为预期更新行数。只对仍用字符串数组的旧版执行一次；含逻辑删除的档案，空数组及 SQL 空值不改。脚本按原字典的色号精确取名，保留旧顺序，不修改字典、权限、历史单据或已存款号用料。升级后核对脚本末尾未转换数为零，再比对总档数、颜色行数、色号、名称和顺序。任一项不符或受影响行数异常时不要发布，复核原字典与旧数组，不能猜名称。中断先检查内容是否已转换；恢复旧版本前在停写期间按备份还原原颜色列，核实后再开放写入。新版保存过的数据须先另行核对，不能直接覆盖。

### 出口发票分行计价升级

按主线在 `20261230.10` 后执行 [V20261230.11](migration/versions/V20261230.11__trade_fee_invoice_items.sql)。开发期曾按未发布的 `V20261230.10__trade_fee_invoice_items.sql` 手工加列的库，先核对列定义和位置，已一致则跳过本条，切勿重复执行。依赖 `20261229.180` 的全部出库行号和 `20261229.184` 的[有效占用表](../../docs/01-全局架构/数据库表结构/财务往来.md#finance_trade_fee_claim)。

1. 暂停各节点进出口费用和销售出库的写入与冲销，备份并确认可恢复。核实 `invoice_items` 尚不存在。核对每张有效出口票的全部行号与占用逐行相符、作废票无占用。记录旧票金额、行号、版本和占用以备复核。
2. 仅执行一次新增列。核对 `invoice_items` 是位于 `invoice_line_ids` 后、可空且默认空的 JSON 列，升级时旧记录全为空。原金额、行号、占用、索引、角色及应用授权均保持不变。统一升级应用后验证旧票回显、新票跨出库合票、非首单冲销拒绝和整票作废释放。
3. 同名列重放会失败。DDL 可能已提交，遇错先检查现有结构和数据，禁止盲目重试。无新增写入时可按同一时点备份恢复。已有分行票时先保全单据与占用、核清所有关联出库行，成套恢复数据库和兼容服务。禁止单独删列或用只识别首单的旧版服务恢复写入。

### 档案互通升级与恢复

**实施条件。** 先核对主线至 `.196` 的实际对象、版本记录及 [客户结构](../../docs/01-全局架构/数据库表结构/客户.md#customer_archive)。衣智脚本只用于测试库 `192.168.1.243:3308/cy`，与[迪加测试库](../../.project-rules/persistence-and-sql.md#数据库操作权限) `di_plus_coop_qa` 配对，禁止放入主线。两端均需 MySQL 8 支持表达式索引和生效的 CHECK 约束。变更须先独立审核、确认具体 SQL 和执行授权；不随服务启动执行。

1. 暂停两端涉及的档案写入和同步作业。保存两端原表定义、索引、数据备份、日志位置与作业进度；确认备份可恢复。客户生成列扩容可能重建表，衣智索引也要扫描整张共享表，预留磁盘和锁等待窗口，避开其他租户高峰。
2. 分别在对应库运行[迪加核对](checks/diplus_archive.sql)和[衣智核对](checks/yizhi_archive_171.sql)。对照原索引及新对象占用情况。按输出的表、主键和所属对象核实空码、重码、超长、字符集、无主键关系及历史导入来源。保留前导零和首尾空格；只有去空格才冲突的行须用原值验证。旧来源字段、同码或同名均不能自动建立对照，首次导入须另核实两端原建清单与历史对应；来源、关联或转换不明时停止该批。单端独有资料留在原系统，逐项记录差异。
3. 新库按主线顺序、存量库只补缺失版本。DiPlus 执行 `.197`，衣智客户联调执行[客户与接收记录](test/yizhi_archive_sync_171.sql)。衣智已有客户唯一键包含名称，保留它，再加仅约束 171 的企业编码唯一键。空编码由业务拒绝，唯一键本身不排除 NULL。独立作业还需核实发号函数权限；只读预检不调用函数。
4. 其他领域启用前分表审核[衣智编码约束](test/yizhi_archive_indexes_171.sql)。物料、部门含外厂、款号分类和尺寸部位分类保留普通索引前缀及名称，改成条件唯一键。品牌、配送地址、配送公司新增条件唯一键。非 171 行末列为 NULL，不增加查重限制。款号、供应商、仓库、库位、款内色码及尺码沿用已有约束。往来单位分类须区分身份；供应商和加工厂合并时会直接改挂分类，同一分类可能重复，两张分类关系表只核对重复行，不能增加会阻断合并的唯一键。物料分类存在按树根查重的入口，套装部位有款内同码，不把这些对象一律按企业编码限制。
5. 重跑核对并比对行数、编码原值、旧权限和[新增表定义](../../docs/01-全局架构/数据库表结构/档案互通.md)。确认客户两列皆为 255、原有效编码唯一键仍在，新表初建为空；另在获授权的隔离库验证新装、同码并发、非 171 同码、删除后重新建档、重复回执、失败回滚与恢复。核实两端日志起点后才启动作业。

**中断与恢复。** 每条结构变更可能单独提交，禁止整份重放。停止双方作业和相关写入，对照备份逐表确认已生效部分。尚无新写入时按变更前定义恢复被替换的普通索引、撤销本次新增对象；其他企业数据保持原状。有新写入时先保全日志和对照、回执、合并记录；长码超过 64 字符时不能直接缩列。先在隔离库恢复一致快照，核对并补回后续合法变更，再按独立审核的定向修复脚本恢复相关对象和两端进度。禁止清空共享库或以单租户备份覆盖整张共享表。

### 成品入库单名称调整

先核对 `20261228.08`、`20261228.42`、`20261229.92` 和 `20261229.194` 安装的原菜单、分组及操作。暂停菜单和授权写入，保留变更前记录，在同一连接执行 `20261229.196`。升级前后分别运行[名称核对](checks/成品入库单_名称核对.sql)，确认页面和操作各一行，`identity_ok` 均为 1，`name_conflicts` 均为 0。核对旧名标志由 1 变为 0、新名标志由 0 变为 1，节点主键、父级、排序、路径、操作上下文、前后端权限码及原授权保持不变。

该版本只修改两个显示名称，不改历史单据和日志，不新增授权。重复执行或入口、名称冲突时应在写入前停止。发生错误立即回滚未提交事务，结果不明时先核对两个节点。已提交后如需恢复，按变更前记录核对当前主键、父级和名称，确认无后续改名或同级重名后，以单独审核的增量恢复两处原名。不要重放旧菜单脚本。

### 供应商配置与业务联动升级

先核对主线已完成至 V20261229.129。本批 34 份增量从 `.130` 至 `.194`，按表中实际存在的版本升序执行，序号有空档。[结构汇总](../../docs/01-全局架构/数据库表结构.md#20261229-供应商配置与业务联动增量)列出受影响的表和列数。升级前暂停相关业务、自动任务、菜单和授权写入，保留同一时点的可恢复备份。先在隔离副本核对依赖、表量、空间和元数据锁等待。每个脚本使用同一连接，严格模式下遇错即停。

**新增页面和操作默认无授权。** 主线增量保留原角色、个人和外部应用授权。角色授权脚本单独交付，不在升级顺序内。完成菜单核对后，再按获批的角色、页面和操作范围单独执行并回读差异，不能把某个开发环境的授权复制到其他公司。

| 范围 | 升级前后核对 |
| --- | --- |
| 供应商和面辅料 | `.130`、`.131` 依赖 `.129` 的原菜单、路由和操作。核对系统支撑下新增供应商配置，原组织与周期、业务开关的操作主键不变。此时评分规则仍在往来单位，最终位置见 `.194`。面料、辅料档案各保留一处可见入口，只隐藏两个重复导航。保留原授权，按需另授新页面。 |
| 选商和评估 | `.132`、`.133` 依赖供货组合、评估和选商事件，新增表均不回填。再执行 `.134`，核实增加一个页面、四个操作点，原角色、个人和外部应用均不增加授权。 |
| 人事与班次 | `.135` 按编码补缺。已有同码目录停用或已删除时先核实，不重复创建。核对 `.136` 旧班次没有新增时段。执行 `.139` 前检查奖励类型和原唯一键，核对旧奖励期次均为 1，任务绩效期次为空，原员工与占用月份的唯一键已包含期次。 |
| 款号与样品 | `.140` 依赖 `.35` 的技术资料和套装组成，`.141` 依赖 `.79` 的款号申请，`.148` 须已有样品订单和生产订单。旧包装、原申请和已转产订单不自动生成新关联。核对关联报价唯一键及转产有效占用唯一键。 |
| 采购引价 | `.149` 依赖 `.31`。核对报价原供应商索引名称，替换后按供应商、采购单和首条来源行校验未停用报价的唯一性。旧记录两列均为空。 |
| 送货与签收 | `.150` 依赖 `.50`。停写送货、采购入库、调拨和加工领料。逐一核实已签收送货对应未删除且已过账的入库单，采购单、物料、批次一致，实物量为正且不超过送货量。调拨、领料不得同时存在或被多个签收重复引用。以原签收入库主键对比新表行数和数量合计。 |
| 品质与订单 | `.153` 与 `.155` 依赖 `.48` 的检验项目，保留旧主上级，原物测默认项保持空值。`.157` 至 `.160` 分别核对生产订单行、定制单、销售订单行及项目和标段，保留既有颜色、技术资料、结案和整单结果。`.161` 依赖 `.87`，旧项目不自动分配设计师。 |
| 车间与仓储 | `.164` 先增加工作号，再建独立占用表。保留原工资来源行唯一键，不补造旧工作号。核实 `.167` 将原已签收且未记录签收量的派工补为整单量，其他派工不变，不推算已修复数量。车间质检须已执行 `.47`，同一条改表语句替换原数量检查，复核仅已出结果的派工可分批返修，合计不超过不良量。`.171` 保留有效来源唯一键，原来源查询索引改为外箱码索引，先核实无旧索引依赖。`.172` 须在 `.159` 增加结案调拨列后执行，旧件码归属不变。`.174` 仅补收货箱码，保留原工票额度。 |
| 财务与运价 | `.175` 不把历史凭证重复登记为新来源，禁止新旧程序混写。执行 `.176` 前核实原票号宽度为 64，升级后核对票号、金额和原行数。`.179` 不补造航次、凭据和港口。`.180` 在 `.179` 后登记合票来源，原单行保持不变。`.182`、`.183` 的旧核销时间及未标币种的历史运价保持空值。 |
| 出口发票 | `.184` 依赖 `.180`。停写进出口发票，核实未作废且未删除的出口发票逐张有来源，合票数组非空且包含首行，出库行有效且未重复占用。旧单按单行、合票按数组回填，逐行对比来源和占用，已作废单据不得占用。 |
| 业务操作 | `.190` 在结构升级完成后运行。执行前和执行后首次授权前各运行一次[业务联动核对](checks/业务联动_操作核对.sql)。核实首尾编号不变，`baseline` 为 1，`occupied_keys` 和 `block_size` 由 0 变为 34，其他冲突与授权计数均为 0。第二组逐项核对 34 个操作的 `prerequisites` 均为 1，`occupied_slots`、`valid_count` 由 0 变为 1。 |
| 导航分组 | `.194` 在前述菜单和操作全部登记后执行，先按脚本核对原目录、名称及排序。执行后同一连接运行[导航分组核对](checks/导航分组核对.sql)，确认首行各列均为 1、第二组结果为空，新增 13 个纯目录并调整 160 个节点。最终入口为「系统支撑 → 系统配置 → 供应商配置」和「供应商管理 → 评分规则」。若有自定义排序冲突，先协调保留原布局，不强行重放。分组示例见[菜单导航与排序](../../docs/02-业务领域/系统管理领域/菜单导航与排序.md)。 |

**重复执行与中断恢复。** 已完成版本不重放。`.130`、`.131`、`.134`、`.190` 和 `.194` 在重复或依赖冲突时应拒绝写入，`.135` 再执行不改已有同码目录。结构脚本为一次性增量，同名表、列或索引冲突时先核实对象与版本，不能把冲突视为安装成功。只回滚确认尚未提交的事务。DDL 会隐式提交，出现半完成状态时记录最后成功语句，逐项比对表、列、约束、业务键和已回填行，再审阅单独修复方案。特别检查 `.139` 的加列、回填和唯一键替换，`.150` 的建表与签收迁移，`.167` 的派工加列、数量回填与质检约束替换，以及 `.184` 的建表和逐行占用回填。禁止在新业务已发生后重复回填。

应用切换前核对原业务数据、角色和个人授权，检查新增菜单与操作点，自动化保持原配置。需回退时，在停写状态下恢复同一时点的完整备份并配套回退应用。已有新业务时先隔离并对账新增签收和库存流水、奖励期次、分票与凭证来源，禁止删除关联表或截断票号。演示数据按[单独说明](#开发演示数据)处理。

### 供应商管理和面辅料库升级

适用于已核实主线至 .115 的公司库。停止写入并保存可恢复备份，先在隔离副本核对版本、原档案字段、目标表及菜单键。按上表逐个执行 .116 至 .129，本组没有 .126。旧物料和收款账户改表须评估表量、空间及元数据锁等待。每份脚本的变量和事务在同一连接内使用，不跨连接提交。

结构脚本只运行一次。核对新表、唯一索引和旧字段，确保原记录数不变。物料、账户和账户变更分别新增 4、4 和 28 列，不回填旧单。先核对 .128 的十个资源不存在，再校验布局数量。按[菜单核对](checks/供应商管理_菜单核对.sql)核实 .129 前后业务键、路由、操作及残留授权。禁止用复制角色、默认全选等方式代替按需授权。先配置人员与规则，试算成功再分入口启用。旧衣智保持只读。

任何一步出错立即停下并记录最后成功语句。回滚未提交的数据事务，已提交的 DDL 逐表核对结构与备份，禁止整份重跑。若必须回退，在写入仍暂停时恢复切换前一致备份并配套回退应用。已产生新业务数据时先隔离并对账，保留新增申请、明细及审批记录，不能直接删除新表。

### 20261229 业务扩展升级

从已核对的 V20261228.101 起，按[主库升级顺序](#主库升级顺序)补齐本日实际存在的版本。序号有空档，超过 .99 后按整数排序。[结构汇总](../../docs/01-全局架构/数据库表结构.md#20261229-业务结构增量)逐版列出受影响的表。新旧程序不要混写。所有相关结构、布局和菜单齐备并通过核对后，再启动配套应用。自动化新开关默认关闭。

**执行前**

1. 核对目标库、分支、版本记录、校验值和实际结构。停写单据、库存、审批、配置和同步任务。备份同一时点的库、程序和文件，并在隔离环境验证恢复。先按版本演练升级及重复执行行为，记录表行数、唯一键与检查约束、已审来源、仓库余额及流水、财务余额、菜单和授权基数。改主键、重建唯一键及生成列可能重建表或等待元数据锁，先确认维护时间、磁盘和锁情况。
2. [.11](migration/versions/V20261229.11__warning_purchase_lines.sql) 先查采购明细主键及采购单与安全库存行组合是否唯一。[.14](migration/versions/V20261229.14__finished_sample_and_wash.sql) 确认原成品检验有制单号、生产单号及配码。[.10](migration/versions/V20261229.10__material_pricing_ranges.sql) 先于 [.31](migration/versions/V20261229.31__material_pricing_reviews.sql)，[.12](migration/versions/V20261229.12__quality_plan_scope.sql) 先于 [.30](migration/versions/V20261229.30__quality_material_rates.sql)，[.35](migration/versions/V20261229.35__product_tech_links.sql) 先于 [.36](migration/versions/V20261229.36__item_customer_measure.sql)，[.70](migration/versions/V20261229.70__finance_payable.sql) 先于 [.71](migration/versions/V20261229.71__finance_receivable.sql) 和 [.108](migration/versions/V20261229.108__finance_payable_review.sql)，[.65](migration/versions/V20261229.65__stock_transport.sql) 和 [.105](migration/versions/V20261229.105__product_price_ratio_size_translate.sql) 先于 [.110](migration/versions/V20261229.110__product_dispatch_charge.sql)。按实际列、约束名和最终索引列顺序逐步比对。既有预留、出入库、核销和审批缺少明确来源时不补关联。
3. 在首次授权前分别复核[业务补齐菜单](checks/业务补齐_菜单核对.sql)、[业务扩展菜单](checks/业务扩展_菜单核对.sql)和[开放接口](checks/业务补齐_开放接口核对.sql)。按各核对脚本列出的键与前置条件取数。发现旧授权命中新键、父级缺失、布局同名或部分节点已存在时暂停。核对脚本以其列明的范围为准，其他操作按实际注册清单另查。
4. [.111](migration/versions/V20261229.111__cooperation_receipt_whole_outsource.sql) 依赖 [.32](migration/versions/V20261229.32__production_stock_close.sql)。先查生产订单中 stock_close_kind 为 processin 的记录，须为 0 行。若已有记录，暂停并核对自动结案的原始依据。[.112](migration/versions/V20261229.112__purchase_line_close.sql) 依赖 [.99](migration/versions/V20261229.99__purchase_reply.sql)，先确认 chk_purchase_reply_review 约束存在，升级后核对结案、复核和反结案事件的修订号连续。[.113](migration/versions/V20261229.113__sample_review_pictures.sql) 依赖 V20261228.39，核对三列新图片均为空，回退前先导出新增图片的关联。

**历史数据与初始化核对**

| 版本 | 范围及核对方法 |
| --- | --- |
| [.17](migration/versions/V20261229.17__product_material_confirmation.sql) | 先核对技术附件为正整数主键数组。按款号与文件去重，包括已删除款号，行数不超过原非空附件总数。无附件不产生记录 |
| [.35](migration/versions/V20261229.35__product_tech_links.sql) | 检查包装、洗唛、充绒的非空图片可转换为有效文件主键。按款号、分组、字段和文件去重，旧行同时有移除和有效记录时保留有效归属。记录数不超过上述非空图片行数 |
| [.39](migration/versions/V20261229.39__contract_agreement_capacity.sql) | 核对采购合同抬头主键和名称列均不存在，既有订单新增两列均为空。已存在同名列时先比较类型、含义和位置，禁止重放 |
| [.67](migration/versions/V20261229.67__stock_month_locks.sql) | 面辅料送货关期只初始化主键为 1 的一行，原库存月结的锁月标记默认关闭 |
| [.90](migration/versions/V20261229.90__business_followup_actions.sql)、[.91](migration/versions/V20261229.91__business_page_layouts.sql)、[.92](migration/versions/V20261229.92__business_extension_actions.sql) | 按表内上限核对 .90 和 .92 的菜单及操作共 1603 行，.91 的初始布局共 65 行。各版本按脚本在同一会话内执行，核对新增业务键、路由、布局资源及父子层级。保留旧菜单、人员、角色、个人、字段、数据范围和开放应用授权 |
| [.95](migration/versions/V20261229.95__material_conversion_order.sql) | 只填充未删除且新顺序为零的单位换算行，按创建时间、主键倒序从 1 连续编号。影响不超过升级前未删除行数。核对原业务版本、单位及换算关系不变 |
| [.110](migration/versions/V20261229.110__product_dispatch_charge.sql) | 派工计价的调整单价为 DECIMAL(35,8)，金额为 DECIMAL(51,14)。旧单不补算，同一派工限一笔有效计价 |
| [.115](migration/versions/V20261229.115__business_permission_reconcile.sql) | 完成 .92 后，在更新前及提交前核对[业务权限补遗](checks/业务权限补遗_核对.sql)。托盘操作 design:basicPallet:webhook 只匹配 1 条，主键不变，可见、禁用标志由 1、0 变为 0、1，其他七项检查均为 0。此操作仍计入 .92 新增行数，不再可用。异常时停止并回滚未提交事务，已提交时先比对备份，不重放 |

**验收与恢复**

- 在隔离库核对新增空表、字段默认值、生成列、唯一键和检查约束，再抽查旧单与新单。按来源复核预留、过账、冲销、撤审和作废，按批次核对实存、占用及有向流水。客供、裁片、半成品与样衣分别核对专账。检查审批、财审、价格、工资分摊与凭证权限，不向真实设备、付款或外部系统发送请求。
- 新增列、主键与约束调整通常不能重放。使用 IF NOT EXISTS 的建表遇同名表会保留原对象，不能据此判定结构一致。数据事务出错时停止，确认仍未提交后回滚当前事务。DDL 可隐式提交，按版本历史、实际表定义与已写入的业务键核对断点，禁止重发请求或整批重跑。
- 恢复时保持停写，先保留升级后产生的单据、文件、审批和流水。已有占用时核实释放情况，不能单独删流转记录或新字段。按审核后的恢复方案还原同一时点的关联表、版本历史、布局、授权、文件和程序，或另行审阅只补缺项的修复增量。核对主从数量、库存、财务、授权和原单可读性后恢复写入。演示样例与核对脚本均不计入主线版本。

### 业务自动化与表格升级

1. **核对分支与备份。** 先确认本仓库已升级至 [20261228.72](#订单任务与品质采购联动升级)。按上表实际文件名和版本升序执行，当前批次未收录 .73 至 .85 和 .93。共享库已有的生产节点、流程、周期等表由原分支维护，核对各自版本、对象及菜单后保留，不能按序号补造或重放。先用副本演练，再停写，备份业务数据、表定义、版本记录、菜单、布局、角色、个人与应用授权，记录原有库存、成本和财务对账结果。
2. **升级前检查。** 对照[结构增量](../../docs/01-全局架构/数据库表结构.md#业务自动化与表格结构增量)逐项确认新增对象未占用。检查原制单状态约束 `chk_mps_status`、制单编号唯一键、成本表、领料通知和配码来源均完整。评估制单、检验、采购等大表扩列及建索引的元数据锁和重建耗时。停写后运行[公司自动化菜单核对](checks/公司自动化配置_菜单核对.sql)、[业务联动开放接口核对](checks/业务联动与动态列_开放接口核对.sql)、[自动执行权限核对](checks/自动执行权限_菜单核对.sql)和[销售调整与追溯接口核对](checks/销售调整与追溯_开放接口核对.sql)。保留结果，检查冲突和现有授权来源。已完整升级至 .100 的库核实版本、对象与备份后直接执行第 7 步。
3. **依次执行 .86 至 .92。** 保持严格模式，逐个文件核对定义及原表行数。新建的 `business_automation` 只有主键 1、版本 1 的一行，`settings` 为空对象。制单编号及检验单制单号均为 384 字符，检验单款名为 300 字符，原 `uk_mps_number` 仍生效。旧制单拆分列为空，`sales_production` 初始为空，历史采购、加工单不补自动归属。款名流水仅有空前缀且流水为 0，核对 `idx_product_customer_policy_code` 和 `idx_mps_policy_item` 两个索引。确认 `chk_mps_close_status` 已替换原约束，旧成本 `collected` 均为 0。
4. **依次执行 .94 至 .97。** 旧订单 `material_plan_approved` 为 0。旧分期、预付款没有自动归属，旧检验未补提交、扣分或自动退单记录。检查 `uk_supply_auto_return` 唯一索引和两个检查约束。旧库存单 `notice_allot_id` 保留空值，原仓库、批次、可用量和往来金额与升级前一致。
5. **安装 .98 并复核。** 菜单预检后若主键分配发生变化，先重新预检。在同一连接执行完整事务。重新运行公司自动化菜单、业务联动开放接口核对脚本并比对原授权、布局和菜单顺序。
   - 菜单核对的首尾主键与预检一致，`occupied_keys` 和 `block_size` 从 0 变为 29，其余冲突、授权及相关布局计数为 0。目录链始终为 1。新增 1 个页面和 28 个操作，原页面前置计数始终为 1，新页面从 0 变为 1，位置和有效记录计数均从 0 变为 1。
   - 业务联动与动态列按方法和路径模板核对 33 项操作与 66 个新旧授权键。首次授权前 `existing_grants` 应为 0，已使用的环境与原授权逐项比对，不自行清理。公司自动化配置仅限管理端。
6. **先执行 .99，再执行 .100。** 确认 `sample_document.production_order_id` 尚未创建。执行 .99 后该列允许为空，非空值须为报价单上的正数，旧报价按款号沿用原匹配方式，不推断来源订单。
   - 在 .100 前后分别运行[生产订单套装核对](checks/生产订单套装_核对.sql)。首次授权前，角色和个人对 `productionOrderBom`、`productionOrderBomCreate` 的 `childItemId` 授权查询均应无记录。发现同名旧授权时停止，先核实授权来源。
   - 用同一连接执行完整的 .100。结构核对从 0 行变为 2 行，`trade_order.suit_data` 为可空 JSON，`trade_order_bom.child_item_id` 为可空无符号 bigint。旧单不回填，历史单首次拆单时复核组成和规格。中断时分别核对订单与用料行的列定义，不能盲目重放。
7. **执行 .101 并核对。** 确认 .100 已完成，保持停写。在执行前后分别核对两份菜单脚本及销售接口授权，首尾主键区间必须与预检一致。严格模式下在同一连接执行完整事务，遇错立即停止并回滚尚未提交的事务。
   - [自动执行权限核对](checks/自动执行权限_菜单核对.sql)在 .98 之前会预留其 29 个主键。按升级前、.100 后、.101 后三个时点，`automation_page` 依次为 0、1、1，`occupied_keys`、`block_size` 依次为 0、0、15。游离引用、角色授权、个人授权和销售接口冲突始终为 0。第二组共 15 行，`prerequisites` 始终为 1，`occupied_slots`、`valid_count` 依次为 0、0、1。
   - [销售调整与追溯接口核对](checks/销售调整与追溯_开放接口核对.sql)单独核对 2 项操作与 4 个新旧授权键，分别对应 `PUT /openapi/sales/order/adjust` 和 `GET /openapi/sales/order/{id}/production`。首次授权前 `existing_grants` 应为 0。若发现同名旧授权，先核实来源，不删除授权或跳过检查。
   - 本批共增加 1 个页面和 43 个操作。其中 .98 新增 1 个页面和 28 个操作，.101 仅补以下 15 项。原角色、个人、应用授权与页面布局逐项对照备份。
8. **启用前验收。** 部署匹配的前后端，在开关全关的情况下先核对原手工流程。按职责分别赋予查看、参数修改、启停、字段与目标动作权限。用隔离样例验证单一动作、组合联动、无权、重复提交、下游失败回滚，以及明细列值的保存和工作簿回读。参考[业务自动化与表格](../../docs/02-业务领域/README.md#业务自动化与表格)和[验收记录](../../docs/02-业务领域/业务自动化与表格验收.md)。

**.101 执行权限清单**

| 原页面 | 新增操作及权限码 |
| --- | --- |
| 生产制单 | 按子款下达 `mps:order:suit`，审核联动下达 `mps:order:autoGenerate` |
| 销售订单 | 审核自动配货 `sales:order:autoAllocate` |
| 订单物料计划 | 自动抵扣库存 `order:materialplan:autoHold`，自动抵扣在途 `order:materialplan:autoTransit`，审核自动转采购 `order:materialplan:autoPurchase` |
| 面料、辅料申购单 | 审核自动转采购 `order:fabricrequisition:autoPurchase`、`order:accessoryrequisition:autoPurchase` |
| 面料、辅料送货单 | 审核自动生成收货单 `supply:fabricdelivery:autoReceipt`、`supply:accessorydelivery:autoReceipt` |
| 面料检验单 | 合格自动入库 `supply:fabricquality:autoInbound`，审核自动生成退货单 `supply:fabricquality:autoReturn` |
| 辅料检验单 | 合格自动入库 `supply:accessoryquality:autoInbound`，审核自动生成退货单 `supply:accessoryquality:autoReturn` |
| 来料质检 | 合格自动入库 `supply:quality:autoInbound` |

**中断恢复**　停止后续脚本并保持停写。记录错误与已提交的对象，在原连接回滚未提交的事务。DDL 可能逐条提交，建表和初始行也可能只有一项完成。逐表核对列、约束和索引，特别检查 .87 的三张表、.91 的初始行及索引、.92 的状态约束和 .95 的两张表。从同一备份点恢复并比对，或另行审查差异修复脚本。已产生下游业务时先停用相关开关，保全新增单据、来源、预付款及库存财务流水，禁止直接删列、整批重跑或用旧备份覆盖新业务。

### 订单任务与品质采购联动升级

1. **核对起点并停写。** 核实实例、库名和脚本全名，确认主线已完整应用至 [20261228.60](#制单执行与排期核算升级)。先在副本演练升级与恢复，再停写并备份数据、表结构、菜单、授权和页面设计。保留升级前的采购与加工明细、检验单、库存及流水对账结果。应用启动不会代替脚本。
2. **核对冲突。** 从 .60 升级时，对照[结构增量](../../docs/01-全局架构/数据库表结构.md#2026122861-至-2026122872-结构增量)检查 7 张新表、4 个旧表新增列和检查约束均未占用。确认 `trade_order_line` 上的 `idx_req_line` 仍为 `(requisition_line_id, deleted)`。核对原采购明细、检验主单和明细，以及 .34 的两张基础抽检表。运行[菜单与布局核对](checks/订单任务与品质协同_菜单核对.sql)，第一组 9 项均为 1，第二组从 `occupied_keys` 起的各项计数及后面三组的 `occupied_slots`、`valid_count` 均为 0。有冲突先核实分支和已执行的脚本。已完整升级至 .70 或 .71 的库先停写、备份并核对已安装的对象，分别从第 6 步或第 7 步继续。
   - 升级前和升级后首次授权前运行[开放接口只读核对](checks/订单任务与品质协同_开放接口核对.sql)。新增操作数应为 85，含历史路径的授权键应为 170，已有授权数应为 0。异常时先停下核对授权基线，保留原授权记录。
3. **按顺序执行 .61 至 .68。** 保持严格模式，逐个执行并核对表定义。版本 .64 可能重建索引并等待元数据锁，大表应提前评估耗时，安排在低峰操作。
   - 新表应为空，按脚本顺序为任务 25 列、成品检验 30 列、检验项目 19 列、加工调整 11 列、损耗与采购价 19 列、预警转采购 8 列、品质方案 21 列。核对表达式唯一索引 `uk_pricing_active` 和 `uk_quality_plan_day`。
   - 旧采购明细 `processing_line_id` 为空，`idx_req_line` 扩展为 `(requisition_line_id, deleted, processing_line_id)`。
   - 旧检验主单 `quality_customer_id`、`quality_plan_id` 为空，明细 `tests` 默认为空数组。执行[面辅料分缸与理化检验核对](checks/面辅料分缸与理化检验_核对.sql)，第一组返回新增 3 列、2 个生效的检查约束，后面三组的无效方案、异常理化明细与缺失缸号数均为 0。
4. **保留历史口径。** 不按现行方案重算旧检验或改写收发额度，不反推加工来源、预警转单历史、节点任务及原合同。原采购按仓库、物料和单位参与补货测算，旧单价保留。核对原表行数、单据金额与数量、库存和流水与备份一致。
5. **依次执行 .69 和 .70。** 停写期间每个脚本都在同一连接内完整执行。复跑[菜单与布局核对](checks/订单任务与品质协同_菜单核对.sql)，第一组不变，第二组 `occupied_keys`、`block_size` 均为 85，游离关系和授权数均为 0。末三组分别返回 4、81、4 行，各行两项计数均为 1。比对原有角色、个人、应用授权、菜单顺序和布局，不能被本次变更覆盖。
6. **执行 .71。** 确认 `finished_inspection` 存在，尚无 `batch_qty` 和 `chk_finished_batch`。记录旧检验单数量及原实检件数。升级后主表应为 31 列，旧单的送检件数 `batch_qty` 以实检件数 `inspection_qty` 回填，前者非空。逐单核对合格与不良件数之和等于实检件数，实检件数不超过送检件数，送检件数不超过配码件数。按配码行累计非作废初检的送检件数，历史累计超出配码时保留原值并禁止继续占用。复检不重复占用。
7. **执行 .72。** 先运行[面辅料检验明细权限核对](checks/面辅料检验_明细权限核对.sql)，确认面料和辅料检验单的页面、编辑权限与布局均完整，两个新操作位置和权限码均未占用。在严格模式的同一连接内完整执行 .72，遇错立即停止并回滚未提交事务。复跑核对脚本并逐项比对备份。
   - 第一组的 `occupied_keys`、`block_size` 均从 0 变为 2，`stray_links`、`role_grants`、`direct_grants` 始终为 0。第二组返回 2 行，`prerequisites` 始终为 1，`occupied_slots`、`valid_count` 各从 0 变为 1。
   - 两项「明细列管理」权限分别为 `design:supplyFabricQuality:rows`、`design:supplyAccessoryQuality:rows`。保留原布局和已有授权，设计权限不包含明细查看、填写或工作簿导入导出权。连同 .69 的 85 条菜单记录，本批共增加 87 条，其中 4 个页面、83 个操作点。
8. **切换并核验。** 部署匹配的前后端，按职责配置页面、操作、字段和数据范围，重新登录。用有权、无权账号分别验证来源与仓库、责任人办理、复检、调价、审核、转单、[检验明细动态列与工作簿](../../docs/02-业务领域/仓储与生产执行领域/面辅料分缸与理化检验.md#检验明细动态列与工作簿)以及列表与导出。参考[业务入口](../../docs/02-业务领域/README.md#订单任务与品质采购联动)与[联动验收](../../docs/02-业务领域/订单任务与品质采购联动验收.md)。[演示脚本](demo/demo.md#p1-第一批隔离样例)仅用于隔离样例库，不随主线执行。

**中断恢复**　任一检查失败立即停止后续脚本并保持停写，保留报错、已执行语句和结果。只在原连接回滚尚未提交的事务。DDL 可能逐条提交，分别检查 .62 的两张表、.68 的两项变更及 .71 的加列、回填、非空与数量约束。菜单与布局在 .69 和 .70 分别提交。按备份在独立库恢复比对后，恢复到一致的升级前状态或另行审查差异修复脚本。已恢复写入时先保全新单、申请、转单关联及消息，避免整批重放、删表或覆盖新数据。

### 制单执行与排期核算升级

适用于已完成 `20261228.50` 的主库。本轮未使用 .55、.56、.58，按上表所列 **7 份** 文件顺序执行。两类报表按来源查询，排产沿用原入口，三个新页面无需另装布局。旧服务无法校验新关联、锁排与来源占用，升级窗口内停止应用写入和定时任务，禁止新旧版本混跑。

1. 核实目标实例、库名、版本清单和文件摘要。备份全库并在隔离副本验证可恢复性。保存[结构与回补预检](checks/制单执行与排期核算_升级核对.sql)的三组结果。第一组均为 0，第二组前三项须为 1、0、0，后两项是本库预计回补的领料和退料行数，第三组是原表行数。执行[菜单核对](checks/订单进度与制单成本_菜单核对.sql)，前置项须为 1、1、1、3，新编号段、名称、位置及现存授权不得冲突。
2. 依次执行 .51、.52、.53、.54。逐条核对 .53 的两次更新，影响行数须与预检相符。原有未明确指定制单的单据保持空值。核对[领补退料](checks/领补退料制单_升级核对.sql)和[成品来源](checks/stock-mps.sql)。状态、数量、金额、版本与原有流水不应变化。
3. 执行 .57 和 .59。用[排期核对](checks/订单排期_升级与演示核对.sql)检查第一组为 1、1、10、1，第二组若有旧异常先与备份核实。确认新增的[产线日容量](../../docs/01-全局架构/数据库表结构/仓储与生产执行.md#supply_schedule_capacity)和[制单成本](../../docs/01-全局架构/数据库表结构/仓储与生产执行.md#mps_cost)表各 10 列、均为空，复合唯一键和检查约束齐备。
4. 开启严格模式，在同一连接完整执行 .60。再次执行结构与回补预检，第一组为 6、2、5，后两组与升级前相同。菜单核对第二组的 `occupied_keys` 与 `block_size` 均为 22，冲突和授权项均为 0。末两组各 5 行、17 行，每行目标位置和正确记录各 1 条。原角色、个人、应用授权和布局与备份逐项比对。排产整单导出单独授权 `supply:schedule:exportPlan`，原动态字段导出权限不扩大。
5. 切换匹配的前后端并重新登录，分别验证有权和无权用户的来源选择、下钻、锁排、核算与导出。隔离样例另见[制单执行与排期核算演示](demo/demo.md#制单执行与排期核算)，执行证据见[联动验收](../../docs/02-业务领域/制单执行与排期核算验收.md)。

**中断恢复**　任一步不符立即停写并保存错误、已执行语句和返回行数。仅在原连接回滚确认尚未提交的事务。多条 DDL 会分别提交，.53 的两次回补也可能部分成功。核清列、约束、回补范围、表及菜单后，从同一备份点在独立库恢复比对，按已审查的差异脚本修复。不得整批重放、猜测旧单来源、覆盖授权或删除流水。已恢复写入时先保留期间新增业务。

### 制单、领料、预付与物料月结升级

以完成 .42 的库为起点。先在隔离副本演练，核对目标地址、库名和版本校验值，停写后备份并验证恢复。保留菜单、角色与个人授权、财务余额、月结状态和库存流水的变更前结果。八张新表必须不存在，已有字段、检查约束和索引须符合[表结构](../../docs/01-全局架构/数据库表结构.md)所列来源版本。

1. 运行[菜单核对](checks/生产制单与物料协同_菜单核对.sql)。六个原目录和生产订单转单操作各一条。新增编号、路由、排序位置、权限点和五个布局资源均未占用，没有孤立关联或历史授权冲突。发现同名或自定义位置冲突时停止，保留原设置。
2. 记录[预付核对](checks/预付款与核销_核对.sql)前三组和[月结核对](checks/物料月结_升级与演示核对.sql)第 1 组。确认 `finance_line` 启用 `chk_finance_origin`，`stock_month.uk_stock_month` 为仓库和月份两列。预留检查旧行及重建唯一索引所需的时间和空间。
3. 按表中 .43 至 .48 顺序逐份执行。旧服务不区分成品和物料，结构变更期间停止旧应用和后台任务，升级后禁止混跑。验收[制单](../../docs/01-全局架构/数据库表结构/仓储与生产执行.md#mps_order)、[领料通知](checks/领料通知_升级核对.sql)、[采购进度](checks/采购进度_升级核对.sql)和[工作日历](../../docs/01-全局架构/数据库表结构/基础档案.md#basic_workday)共 8 张空表、121 列，来源索引及约束齐全。复查预付约束仅保留 `chk_finance_origin_v45`，旧行和金额不变。月结核对第 1、2 组应显示原状态全部为 `finished`，`material` 为零条，唯一键为 `warehouse_id, stock_type, period_start`，原版本、封账数和流水数不变。
4. 开启严格模式，.49 和 .50 各自使用同一连接整份执行。重新运行菜单核对。菜单及操作共增加 123 行，五个布局各一条，原角色、个人与应用授权无变化。采购进度复用采购单动态字段，物料月结只汇总流水，均不新增布局。切换配套前后端并刷新会话，按[业务入口](../../docs/02-业务领域/README.md#制单领料与预付联动)分别验证授权和拒绝访问。开发演示另见[脚本与核对](demo/demo.md#制单领料与预付联动)。

**中断和恢复。** 遇错立即停写。仅回滚确认尚未提交的当前事务，DDL 可能已经提交。核实实际表、列、索引、约束、菜单、布局和版本记录，禁止整批重放。尚未恢复业务写入时可用已验证的整库备份和配套旧版本一起恢复，再比对授权和余额。恢复写入后若已有预付来源、物料月结或下游领料，须保留新增业务及流水，在副本审查修复增量。不要直接缩回来源白名单、删除物料月结记录或用旧唯一键覆盖同仓同月两种状态。

### 业务菜单调整与恢复

基于 .41，先备份并在副本验证恢复。核对[默认目录](../../docs/02-业务领域/系统管理领域/菜单导航与排序.md#默认目录)及脚本中每一项的原父级、原顺序。存在自定义位置、同名同序冲突、目录编码占用或待分配主键残留引用时停止，逐项核实差异，保留人工调整。已迁移的库不要重放。

暂停菜单和授权编辑。在开启严格模式的同一 MySQL 连接内执行，保留事务使新建目录与移动页面一起生效。遇错立即停止并在原连接执行 `ROLLBACK`，禁止忽略错误继续执行。核对 `moved_nodes` 和 `expected_nodes` 均为 86，包含换组 42 项和仅调序 44 项。核对新增 12 个目录、原页面和操作点的主键及路由、角色和个人授权、页面布局。用有权账号刷新导航并核对无权页面不可搜索。

提交后如需恢复，先暂停菜单和授权编辑，逐项对照备份和当前父级、顺序，确认没有后续变更。仅回填本次 86 项的原位置，确认新目录没有残余子项、授权和上下文引用后再按子目录、父目录的顺序移除。在副本预演后执行，避免覆盖后续业务数据。

### 销售、送货、库存与往来业务升级

以已完成 .30 的副本为起点，核对脚本校验值、表和列、索引及检查约束。执行[菜单核对](checks/销售送货和往来联动_菜单核对.sql)，确认九个上级节点各一条、编号和操作码无占用、没有遗留授权，七个布局资源不存在。暂停业务和授权写入，先备份并验证可恢复，再按表中顺序执行。确保 .32 重建库存来源索引时有足够空间，.37 和 .38 完成前保持停写。.34、.40、.41 各自全程使用同一个数据库连接，遇错即停。

升级后复核新增六张表、旧表新增列和原列的历史值，抽样配置应有 45 个批量区间和 96 条判定规则。再次执行菜单核对，确认 160 个新节点一一匹配，原授权未变。核对新布局为空且没有覆盖旧方案，确认原批次未推测规格、未新增业务流水或自动对账。再启动配套应用并重新登录。

DDL 会独立提交。中断后保留现场，核清已提交的结构和配置，未提交事务只在原连接回滚。禁止整组直接重放或删除已有业务行。需回退时，在恢复写入前恢复已核对的升级前整库备份和对应程序。恢复写入后须先保全并核对新增业务。

### 跨模块联动升级与恢复

确认已完成 .16，暂停写入并保留结构、数据和授权的整库备份。在历史副本上按 .17 至 .30 逐份预演，再使用同一批文件升级目标库。核对新增 7 张表和 ALTER 补充的 28 列（其中 3 列加在新技术资料版本表），执行[操作核对](checks/跨模块操作_升级核对.sql)与[审核权限核对](checks/款号包装与费用审核_升级核对.sql)，确认新增 45 项操作且没有隐式授权，保留原菜单主键和角色关系。

完成后再启动配套版本。升级前已登录的用户请重新登录，获取最新字段目录和操作权限。出现中断应先核对已生效的 DDL 与数据，必要时恢复配套备份和旧程序，禁止直接重跑全部脚本。跨模块演示脚本仅供隔离库，见[演示说明](demo/demo.md)。

### 明细动态列升级与恢复

先核对目标库、备份及当前定义，依序完成 20261225.01 至 .03 后再升级 .04。若已有 row_id 或 uk_page_position 已含行键，先核对定义，不要重放。检查旧值数量、row_id=0 和唯一索引顺序。已发布明细列后退回旧应用前须清空访问流量并恢复成套备份，不能直接删列或还原旧唯一键。仅在开发演示库按 [演示手册](demo/demo.md) 加载样例。

共享开发库的结构需要逐项比较。存在其他分支的字段、生成列或索引时保留远端扩展。按路径、权限键、字典编码和业务键识别同义记录，重新映射主键和外键，禁止整表覆盖账号及授权。历史迁移表只代表对应记录，不等同于全库的最新结构。

## 执行前核对要求

安装或升级前，执行者须完成以下核对：

1. **目标和备份确认**：确认当前连接指向获准的目标实例和库，核实已应用变更及可恢复的备份。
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
4. 记录基线并按[主库升级顺序](#主库升级顺序)检查后续增量。
5. 如需启用分布式任务调度，另行建库导入 `xxl-job/3.4.2/tables_xxl_job.sql`。

## 早期版本脚本

只适用于未覆盖对应变更的旧库，新库基线已包含这些变更。

| 文件路径 | 用途 |
| :--- | :--- |
| [`261221_字段级权限.sql`](261221_字段级权限.sql) | 存量库增量建表脚本：新增 `role_field_permission`、`user_direct_permission` 两张授权表（初始为空，不含删表语句） |
| [`261221_字段级权限_菜单.sql`](261221_字段级权限_菜单.sql) | 存量库增量菜单脚本：向 `menu` 登记 `system:user:permission:update`（「个人授权」）与 `system:role:field:update`（「字段权限」），不插入 `role_menu` |
| [`261222_款号管理.sql`](261222_款号管理.sql) | 存量库新增 17 张产品表，含建档部门，只执行一次 |
| [`261222_款号管理_字典.sql`](261222_款号管理_字典.sql) | 7 个产品字典目录，无预设业务选项 |
| [`261222_款号管理_菜单.sql`](261222_款号管理_菜单.sql) | 款号管理目录、6 个页面及操作，不预授权 |

完成以上对应的缺失变更后，再按下表顺序核对。已导入 `20261223.07` 或更新基线的库跳过本表，直接查看[主库升级顺序](#主库升级顺序)。

| 基线内版本 | 文件 | 变更内容 |
| --- | --- | --- |
| `20261222.04` | [`V20261222.04__dict_active_key.sql`](migration/versions/V20261222.04__dict_active_key.sql) | 同一字典分类的有效键唯一；先核对历史重复键 |
| `20261222.05` | [`V20261222.05__product_theme.sql`](migration/versions/V20261222.05__product_theme.sql) | 新增款号主题等共享选项 |
| `20261222.06` | [`V20261222.06__product_option_permission.sql`](migration/versions/V20261222.06__product_option_permission.sql) | 追加款号选项操作，不自动授权 |
| `20261223.01` | [`V20261223.01__material_schema.sql`](migration/versions/V20261223.01__material_schema.sql) | 物料基础表 |
| `20261223.02` | [`V20261223.02__material_dictionaries.sql`](migration/versions/V20261223.02__material_dictionaries.sql) | 物料字典和单位，核对既有键与标签 |
| `20261223.03` | [`V20261223.03__material_menu.sql`](migration/versions/V20261223.03__material_menu.sql) | 物料菜单与操作 |
| `20261223.04` | [`V20261223.04__system_code_rules.sql`](migration/versions/V20261223.04__system_code_rules.sql) | 通用单号规则，归档旧物料编号规则 |
| `20261223.05` | [`V20261223.05__material_item_details.sql`](migration/versions/V20261223.05__material_item_details.sql) | 面辅料档案明细 |
| `20261223.06` | [`V20261223.06__material_variants_and_style_snapshots.sql`](migration/versions/V20261223.06__material_variants_and_style_snapshots.sql) | 规格、款号用料及来源取值 |
| `20261223.07` | [`V20261223.07__material_archives_and_product_details.sql`](migration/versions/V20261223.07__material_archives_and_product_details.sql) | 面料与辅料独立授权，款号技术明细和用料对应 |

## 存量库升级步骤（字段级权限）

1. 完成数据库备份与上述父节点、权限码核实。
2. 先执行建表脚本 `261221_字段级权限.sql`，创建 `role_field_permission` 与 `user_direct_permission`。
3. 暂停后台及其他入口对 `menu` 表的写入，在同一数据库连接中顺序执行 `261221_字段级权限_菜单.sql`（脚本内按 `COALESCE(MAX(id), 0)` 初始化并逐项递增主键，不插入 `role_menu`）。
4. **中断恢复注意**：若执行过程中发生中断，必须先查询 `information_schema.tables` 与 `menu` 表核对已生效语句，仅补齐未生效部分，**严禁整份重放**脚本。
5. **导入后核对**：确认原有角色、成员、菜单与数据范围关系未被改动，两张新表为空，且 `system:user:permission:update`、`system:role:field:update` 已正确挂载在 `USER`、`ROLE` 页面下且未预授给任何角色，再按需手工授予管理员及业务角色权限。
6. 版本切换时先停用旧节点，隔离旧缓存，回退前确认受控写入口已停用。


## 款号管理存量升级

备份后确认尚无 `product_*` 表、`product_*` 字典和 `PRODUCT_*` 菜单。先执行建表，再在同一会话按顺序执行字典及菜单增量。新库已包含以上内容，请勿重跑。已有审阅稿旧表的库须先核对建档部门及历史归属，禁止直接覆盖。

### 款号字典升级检查

核对字典键、主题分类及操作授权是否已存在。仅未覆盖的历史库按 20261222.04 至 .06 依次核对唯一键、主题及新增权限。重复键或菜单部分已安装时先解决冲突，不能直接重跑。产品资料见[产品分册](../../docs/01-全局架构/数据库表结构/产品.md)。

## 物料管理

在 `20261222.06` 上顺序执行 `20261223.01` 至 `20261223.07`，新库已含这些变更。暂停字典和菜单写入，先备份并确认 `product_unit` 字典有效。详见[物料领域表结构设计](../../docs/01-全局架构/数据库表结构/物料.md)。不自动调整现有角色。

`20261223.04` 将既有的 `material_rule` 改名为 `archived_material_rule`，仅供升级库留档。新库不创建此表。升级前确认归档表名未占用，暂停建档和菜单维护。原面辅料记录标记为自动编码，其他既有档案保留手填来源，编码原值不改。原序列号仅隐藏。新操作不预授，按需分配通用单号查询、档案导入及相应字段权限。

`20261223.06` 扩展面辅料和款号引用。先备份并暂停档案和字典写入。检查 `material_color`、`material_year` 字典键与新表名未被占用，保留现有 `product_season`、`product_unit`。升级会按原有次序拆出规格，把旧颜色文本保留为色号和显示名。核对规格行数、颜色字典和新增操作权限。导出、批量移动分类、辅助单位、年份季节及款号面辅料不预授。见[操作说明](../../docs/02-业务领域/物料领域/面辅料档案.md)。

`20261223.07` 将面料和辅料分开授权，增加款号技术资料、用料对应及批量操作。新库共 66 张表。旧“面辅料档案”页面和授权继续用于面料，面料、纱线以外的物料归入辅料，普通账号须单独配置辅料权限。升级前核对自定义物料类型，升级后复核原主面料被判定为辅料的记录。

## 往来单位首期增量升级

**已执行旧版往来单位脚本的库请先停下。** 如果迁移历史中的 `20261223.01～03` 对应往来单位而非物料，或已手工安装往来单位表、字典或菜单，请先备份，核对历史记录与实际结构，单独制定迁移方案。不要重放脚本或改写历史。

### 核对与恢复步骤

1. **升级前核对**：完成可恢复备份，暂停后台对 `dict` 和 `menu` 表的并发写入；确认目标库尚未建立 `partner_*` 表、未登记同名 `partner_*` 字典编码和 `PARTNER_*` / `partner:*` 菜单权限码。若目标库已手工安装过部分 26 表审阅稿，先停下比对实际表和索引差异，禁止直接执行迁移。
2. **分步核验**：只在对应安装阶段按主线 .08 至 .11 逐步执行，核对结果：
   - 按当前全量快照初始化的库，业务与底座表合计 77 张（66 张基线表 + 11 张往来单位表，不含 `partner_supplier_certificate`），`flyway_schema_history` 另计；
   - 11 张表的生成列、索引和唯一键与 `V20261223.08__partner_tables.sql` 一致；
   - `dict` 新增 17 条 `partner_*` 目录且 `dict_data` 未新增记录；
   - `menu` 新增 1 目录、4 页面、80 操作，原有 `role_menu` 授权记录完全不变；
3. **中断与恢复**：保留失败日志和已生效对象，优先从备份恢复；禁止盲目重放或修改历史记录。
4. 管理员按角色配置菜单、操作、数据范围和字段权限。核实旧资料的身份映射、账户锁及文件后再迁入。

## 基础档案升级

先备份，核对 `basic_currency`、`basic_country`、`basic_company` 与 `BASIC_ROOT` 等菜单均不存在，再由 MySQL 客户端在 .16 上执行一次 [V20261223.17](migration/versions/V20261223.17__basic_archives.sql)。本分支已移除自动迁移程序。旧库中的 Flyway 历史只反映移除工具前的记录，手工增量以表结构和菜单核对为准，禁止重复执行。确认菜单功能后按需授权并重新登录。

### 汇率结转、国家地区根与往来单位引用

在 .17 基础上执行 [V20261223.18](migration/versions/V20261223.18__basic_reference_and_currency_month.sql) 一次。执行前备份数据、存储过程、触发器和事件。先确认地区表编号 1 未被旧数据占用、三项 BASIC 菜单各有一个、没有同版本或同名索引。若冲突先核对来源，禁止自动覆盖。MySQL 的 ALTER 会隐式提交，中途失败应暂停应用、用完整备份恢复并核对后重试。不要重复执行 DDL。无额外角色授权。

核查 3 个页面、18 个 basic 操作、地区根 1、默认币种唯一索引、往来单位汇率 decimal(24,10)。演示数据另按[前提条件](demo/demo.md)准备。标记 demo.basic.v18 限制补种一次，在示例本位币可用时提供上月港币，示例加工厂和供应商的空白关联补充接单公司与币种，示例加工厂补付款公司。全新安装预期 6 条币种期间、7 个地区节点（含根）、3 家公司。默认币种不自动指定。

月初任务由应用配置 `basic.currency.monthly-enabled=true` 单独启用，默认关闭。多实例建议仅启用一个调度实例。上海时间每月一日 00:05 执行。停机错过可在列表手工选择补齐，手工会覆盖目标月完整日期范围，已有期间直接跳过。短期间应使用新增汇率期间单独维护。没有自动回写旧业务单。

## 配送与供应商地址

完成 20261223.23 后备份目标库并验证可恢复性。检查同版本、表名及菜单冲突，确认 BASIC_ROOT 和 PARTNER_ROOT 各有一个有效节点。按顺序执行一次 [配送档案建表](migration/versions/V20261224.01__delivery_archives.sql) 和 [菜单及权限](migration/versions/V20261224.02__delivery_menus.sql)。两份增量都不写角色授权。菜单脚本发现任一同编号页面会跳过整组，部分安装需先核对再修复，不得覆盖已有授权。

核对五个页面各有七个操作，刷新登录态。新库基线未合并本次增量。开发环境可在已有往来单位演示数据后运行 [demo.sql](demo/demo.sql)。不在生产环境执行示例。DDL 会隐式提交，失败后应先核对已完成的表和菜单，按备份恢复或仅补缺项。见[验收与数据关系](../../docs/02-业务领域/基础档案领域/配送与供应商地址.md)。

## 客户档案增量升级

如已手工执行过客户档案分支的脚本，请按表、字典和菜单逐项核实，只补缺失的增量，不要按新编号重复执行。

先完成 .18 的基础资料联动。初始升级到客户档案阶段的结构见[客户表结构](../../docs/01-全局架构/数据库表结构/客户.md)。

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

工序档案紧接客户档案 `V20261223.21` 顺序追加两个增量版本，不修改全量快照 `di_plus.sql` 与任何已发布版本，不新增字典目录（外发工序直接复用既有 `partner_factory_type` 专管字典），同样使用**原生 `mysql` 客户端**在隔离 MySQL 8 测试库或备份后的目标库按序执行并运行 SQL 断言核验，详见[工序领域表结构设计](../../docs/01-全局架构/数据库表结构/工序.md)：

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

按[演示数据说明](demo/demo.md)单独准备，勿在生产环境执行。

## 仓库和库位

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
- **索引数量核对**：按本工作树标准基线升级的两份隔离库，仓库和客户应各有五个非主键索引。部分旧库客户表另有 `uk_active_factory`，共六个。该差异单独核对，不影响重试菜单，不要因此重跑建表或删除旧索引。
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

在完整安装本分支依赖的新建和备份恢复两份隔离测试库中，分别连续两次执行 `SOURCE sql/mysql/demo/demo.sql`，检查已有演示记录及关系未被覆盖。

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
确认基础仓库表和菜单已按仓库档案章节安装，按下文区分菜单和仓库不同的 .23 脚本。部署后重新登录。在全新执行的库核对下方结果为 2、25、147，再比对角色和个人授权数量。按[演示说明](demo/demo.md)在隔离副本核对样例。增量不写演示库存或财务流水。

```sql
SELECT COUNT(*) FROM information_schema.tables WHERE table_schema=DATABASE() AND table_name IN ('supply_record','supply_event');
SELECT COUNT(*) FROM menu WHERE LEFT(menu_no,7)='SUPPLY_' AND deleted=0;
SELECT COUNT(*) FROM menu WHERE api_perms LIKE 'supply:%' AND deleted=0;
```

## 仓库统一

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

核对 7 个一级目录、6 张 open_ 表、OPEN_PLATFORM 入口及 10 项 open:app: 操作。角色菜单与个人授权关系应保持不变。开发环境先执行 [demo.sql](demo/demo.sql)，再执行 [demo-open.sql](demo/demo-open.sql) 和 [demo-check.sql](demo/demo-check.sql)。[覆盖清单](demo/demo.md)列出样本范围和环境依赖。实际接入见[开放平台接入指南](../../docs/03-开放平台/开放平台接入指南.md)。

## 产品基础、款工艺路线与物料超数控制增量升级

本批两份增量紧接 `V20261224.25` 之后顺序编号为 `20261224.26`、`20261224.27`，不修改全量基线 `di_plus.sql`（`20261223.07`）与任何已发布脚本，不预授 `role_menu`。详见[产品领域表结构设计](../../docs/01-全局架构/数据库表结构/产品.md)与[物料领域表结构设计](../../docs/01-全局架构/数据库表结构/物料.md)：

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

## 页面设计分权升级

新装和存量库均在 .04 后执行 .05，基线不提前写入依赖后续页面和菜单的授权点。先备份 menu、role_menu、user_direct_permission、role_field_permission 及角色和范围关系。暂停菜单维护，使用支持临时表的账号在同一连接执行。父级按业务查询权限码匹配。权限点缺失、重复或冲突导致校验失败时停止执行并回滚，断开连接清理临时表，核对业务菜单后重试。旧脚本不改号。

核对 design: 前缀的 478 项操作，确认旧授权不变。隔离还原库重复执行新增 0 项。角色管理刷新后即可搜索。需要回退时先停用新增按钮，核查是否已有授权和发布后的字段变更，不覆盖其他开发者的菜单和授权。详见[业务说明](../../docs/02-业务领域/系统管理领域/档案页面设计.md#页面设计授权和表头)。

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

若表或菜单只装了一部分，停止启动和后续脚本。MySQL DDL 会隐式提交，核对备份并在无后续写入时恢复整库，再按前置条件验证。不要重放已成功的版本。样本与迁移分离，见[示例字典](demo/demo-page-design.sql)和[操作验收](../../docs/02-业务领域/系统管理领域/档案页面设计.md)。

## 报价与样衣及 Webhook 授权

执行 .08 至 .11 之前对开发库做可恢复备份，避开菜单、字典及页面设计并发写入。逐版执行，出现错误立即停止，DDL 可能已经提交，须核对实际结构与版本记录，按备份恢复或仅补缺失项。完成后比对角色、个人授权记录，复查样衣两个表、字典节点、八个入口、页面布局和独立调用权。没有权限的账号不会自动获得访问或外发权限。仅在隔离演示库先执行 demo.sql，再执行 [demo-sample.sql](demo/demo-sample.sql)。操作和验收见[报价与样衣](../../docs/02-业务领域/订单与采购领域/报价与样衣.md)。

## 外协管理升级

适用于已完成 `20261225.11` 的库。升级前停写并留存可恢复备份，核对 `supply_record`、`supply_event`、`support_page_design` 和授权表齐备。确认外协两表尚未创建，以下三项检查均应为 0。发现冲突先核对版本、同名节点或残留授权，不重放脚本。

```sql
SELECT COUNT(*) AS occupied_menu_keys FROM menu
WHERE menu_no REGEXP '^COOPERATION_' OR path LIKE '/business/cooperation/%'
   OR web_perms REGEXP '^(cooperation:|design:cooperation)'
   OR api_perms REGEXP '^(cooperation:|design:cooperation)';
SELECT COUNT(*) AS occupied_layouts FROM support_page_design WHERE resource_code LIKE 'cooperation%';
WITH base AS (SELECT COALESCE(MAX(id),0) AS last_id FROM menu)
SELECT
  (SELECT COUNT(*) FROM role_menu, base WHERE deleted=0 AND menu_id BETWEEN last_id+1 AND last_id+304)
  + (SELECT COUNT(*) FROM role_data_scope WHERE deleted=0 AND data_scope_type BETWEEN 701 AND 714)
  + (SELECT COUNT(*) FROM role_field_permission WHERE deleted=0 AND resource_code LIKE 'cooperation%')
  + (SELECT COUNT(*) FROM user_direct_permission, base WHERE deleted=0
     AND (menu_id BETWEEN last_id+1 AND last_id+304 OR data_scope_type BETWEEN 701 AND 714
          OR resource_code LIKE 'cooperation%')) AS conflicting_grants;
```

逐份执行 `20261228.01` 至 `.03`，每份脚本在同一会话内完整执行且只执行一次。菜单表没有业务键唯一索引，.02 遇到重复键时会拒绝分配主键，首条插入报错即停。核对单号唯一索引 `uk_coop_number`、两表的来源追溯索引、授权表与备份一致。外协管理下成品外购、外协加工、物料加工分别有 3、6、5 个页面。以下查询应返回 14 行，每页一个初始布局、9 个设计与调用操作点。成品外购单与物料加工单各有 9 个业务操作点，外协加工单另含从生产单转入的转单权，共 10 个。其余 11 个页面各有 12 个，包含转单、过账与冲销。

```sql
SELECT p.path, COUNT(DISTINCT d.id) AS layouts,
       COUNT(DISTINCT CASE WHEN a.web_perms LIKE 'cooperation:%' THEN a.web_perms END) AS business_actions,
       COUNT(DISTINCT CASE WHEN a.web_perms LIKE 'design:cooperation%' THEN a.web_perms END) AS design_actions
FROM menu p
LEFT JOIN menu a ON a.parent_id=p.id AND a.context_menu_id=p.id AND a.menu_type=3
  AND a.deleted=0 AND a.api_perms=a.web_perms
LEFT JOIN support_page_design d ON d.resource_code=CONCAT('cooperation',SUBSTRING(p.menu_no,13,1),LOWER(SUBSTRING(p.menu_no,14)))
WHERE p.deleted=0 AND p.menu_type=2 AND p.menu_no REGEXP '^COOPERATION_'
GROUP BY p.id,p.path ORDER BY p.path;
```

失败立即停止。仅对确认尚未提交的当前事务回滚，DDL 可能已提交。核对对象、行数和版本记录后，按备份恢复或单独审核缺失项。若已有业务写入，先保全增量并核对外协单据、库存批次和流水，须成套恢复 `supply_record`、`supply_event` 及相关业务、设计和授权数据，禁止只移除外协表。

仅在本机隔离库 `di_plus_coop_qa` 按[演示手册](demo/demo.md)运行[外协样本](demo/demo-cooperation.sql)。首次生成 11 单，通过业务页面审核并过账外购入库和外协入库样本，再次执行样本脚本补齐其余 3 单。样本不参加版本升级。

## 库存管理升级

流水表更换唯一索引时，表级物理校验值可能变化。升级前后按主键排序，逐行比较所有原字段和行数，另核对原有角色、人员、字段和数据范围授权。盘点以批次非零流水笔数为版本，先收后发净额为零也须复盘。

仅在隔离库按[库存演示脚本](demo/demo-stock.sql)的分阶段说明生成样例。共享开发库从页面录单，统一使用 `DEMO-STOCK-` 备注前缀。[库存流程核对](checks/库存演示_流程核对.sql)可检查原始记录、双向流水、冲销净额和余额，第三组应为空。

适用于已完成 `20261228.03` 的库。停写后备份全库并验证可恢复，保留授权表及 `supply_event` 的升级前校验值。确认支持函数索引，核对外协两表、仓库与批次表 `supply_record`、页面布局及授权表齐备。以下检查中，库存目录应恰有 1 个，`uk_supply_event` 应为 `record_id,record_version` 两列唯一索引，其余各项均应为 0。冲突时先核对业务键、旧授权和已执行版本。

```sql
SELECT COUNT(*) AS stock_roots FROM menu WHERE menu_no='MATERIAL_STOCK_ROOT' AND menu_type=1 AND deleted=0;
SHOW INDEX FROM supply_event WHERE Key_name='uk_supply_event';
SELECT COUNT(*) AS occupied_tables FROM information_schema.tables
WHERE table_schema=DATABASE() AND table_name IN ('stock_document','stock_line');
SELECT COUNT(*) AS occupied_events FROM supply_event WHERE action_name IN ('stock-in','stock-out','stock-revin','stock-revout');
SELECT COUNT(*) AS occupied_menu_keys FROM menu
WHERE menu_no REGEXP '^STOCK_' OR path LIKE '/business/stock/%'
   OR web_perms REGEXP '^(stock:|design:stock)'
   OR api_perms REGEXP '^(stock:|design:stock)';
SELECT COUNT(*) AS occupied_layouts FROM support_page_design WHERE resource_code LIKE 'stock%';
WITH base AS (SELECT COALESCE(MAX(id),0) AS last_id FROM menu)
SELECT
  (SELECT COUNT(*) FROM role_menu, base WHERE deleted=0 AND menu_id BETWEEN last_id+1 AND last_id+178)
  + (SELECT COUNT(*) FROM role_data_scope WHERE deleted=0 AND data_scope_type BETWEEN 721 AND 728)
  + (SELECT COUNT(*) FROM role_field_permission WHERE deleted=0 AND resource_code LIKE 'stock%')
  + (SELECT COUNT(*) FROM user_direct_permission, base WHERE deleted=0
     AND (menu_id BETWEEN last_id+1 AND last_id+178 OR data_scope_type BETWEEN 721 AND 728
          OR resource_code LIKE 'stock%')) AS conflicting_grants;
```

按 `20261228.04` 至 `.06` 逐份执行，每份在同一会话完整执行一次，遇错即停。单号、卷匹条码各自唯一，非卷匹行的条码为 NULL，作废、删除及冲销均不释放历史条码。数量和合计允许调减，盘点差异允许盘亏。流水继续以业务记录和操作后版本防重，第三个索引项仅把 `stock-in`、`stock-revin` 分到入库侧，调拨和卷匹可以同版本同时记出入两笔，旧业务仍只能记一笔。报表按仓库及来源权限实时读取，未创建数据库视图。

升级后先核对授权表及存量流水与备份一致，两个新表为空，单号、卷匹条码唯一索引生效，`uk_supply_event` 第三项为方向表达式。下方页面查询应有 12 行。7 类过账单据各有 11 个业务操作点，安全库存设置有 9 个，以上 8 页各有 9 个设计与调用操作点及 1 份布局。4 个报表各有查询、导出两项，无设计操作及布局。

```sql
SHOW INDEX FROM stock_document WHERE Key_name='uk_stock_number';
SHOW INDEX FROM stock_line WHERE Key_name='uk_stock_barcode';
SHOW INDEX FROM supply_event WHERE Key_name='uk_supply_event';
SELECT (SELECT COUNT(*) FROM stock_document) AS documents, (SELECT COUNT(*) FROM stock_line) AS line_count;
SELECT p.path, COUNT(DISTINCT d.id) AS layouts,
       COUNT(DISTINCT CASE WHEN a.web_perms LIKE 'stock:%' THEN a.web_perms END) AS business_actions,
       COUNT(DISTINCT CASE WHEN a.web_perms LIKE 'design:stock%' THEN a.web_perms END) AS design_actions
FROM menu p
JOIN menu r ON r.id=p.parent_id AND r.menu_no='MATERIAL_STOCK_ROOT' AND r.deleted=0
LEFT JOIN menu a ON a.parent_id=p.id AND a.context_menu_id=p.id AND a.menu_type=3
  AND a.deleted=0 AND a.api_perms=a.web_perms
LEFT JOIN support_page_design d ON d.resource_code=CONCAT('stock',SUBSTRING(p.menu_no,7,1),LOWER(SUBSTRING(p.menu_no,8)))
WHERE p.deleted=0 AND p.menu_type=2 AND p.menu_no REGEXP '^STOCK_'
GROUP BY p.id,p.path ORDER BY p.path;
```

失败时回滚当前未提交事务。建表与变更索引会隐式提交，先核对每一步的实际结果，按备份恢复或单独审核缺失步骤，不重放已执行脚本。若已有业务写入，先保全增量并核对单据、仓库、批次、实存及流水。同一行同一版本可能已有两笔流水，禁止直接恢复旧唯一键或删除任一侧流水。恢复时保持库存、外协、供货单据及 `supply_record`、`supply_event`、菜单、布局、授权与版本记录同一时点。

## 外协在外与自制入库升级

适用于已完成 `20261228.06` 的 MySQL 8.0.16 及以上版本，需支持函数索引及强制检查约束。先在隔离环境验证备份可恢复。升级窗口暂停应用写入、授权维护及菜单和布局修改。核对目标库、最新版本、同号脚本与业务键后，分别在升级前和升级后、恢复业务前运行[库存扩展升级核对](checks/库存扩展_升级核对.sql)，保留两次结果。上文 .03 和 .06 的菜单数量只适用于对应升级节点。

1. 升级前确认外协加工、库存管理两个目录和[仓库档案兼容菜单](migration/compatibility/V20261224.17__warehouse_menu.sql)的 `BASIC_WAREHOUSE` 页面各有一个，均启用且父级有效。检查脚本第二组前四项、第四和第五组均为 0，末组为空。核对原 `stock_line` 的款号和物料索引仍为 .04 所建的 `idx_stock_style` 和 `idx_stock_material`，均按商品键、删除标志和单头键排列。发现业务键冲突、历史授权或同时关联物料及款号的旧行，先停止并核实来源。记录原业务表行数、流水及全部角色、个人、字段、范围和应用授权的逐行校验结果。
2. 依次执行 .07 → .08 → .09。每个文件在同一连接完整执行一次，报错即停。.07 的两次改表可能重建索引并等待元数据锁，须留出临时空间和维护时间。历史行新增的报工、库位和损耗均为空，历史外协领料按已有出库流水追溯，禁止再补一笔在外期初。库存明细通过 `ck_stock_line_goods` 保持物料、款号互斥，同号跨档案仍按实际列区分。合并原两个商品索引为 `idx_stock_goods` 后新增 `idx_stock_progress`，报工反查不扫描全部库存明细。非主键索引仍为 5 个，卷号唯一键和库存流水防重键不变。
3. .08 从现有菜单最大主键后分配连续 86 个编号。外协加工下增在外台账、退料和核销，库存管理下增自制成品入库，默认仓库规则跟随仓库档案的现有上级。目录缺失或业务键重复时不分配主键。.09 由布局资源唯一键阻止重复写入。未授权用户需按业务另行配置菜单、操作、来源、仓库、范围及字段。外部应用须单独授权接口。
4. 恢复业务前，核对新增 2 张表、3 个字段、1 个检查约束，商品冲突数为 0。两张新表均为空，旧业务列、流水和各类授权与备份逐行一致。改表后物理校验值可能变化，比较原列时按主键排序。核对 86 个菜单键、4 份布局，五项授权冲突数均为 0。三种单据各有 12 个业务和 9 个设计及调用操作点，默认规则为 8 和 8，在外台账为 2 和 0。隔离库按[库存扩展示例](demo/demo-stock-extension.sql)验证业务，样例不参加版本升级。

中断时先回滚未提交的菜单或布局事务，保持停写。MySQL DDL 可能已经提交，按脚本顺序逐项比对实际列、约束、索引、菜单及布局。严禁直接重放成功部分。无后续写入时恢复已验证的同一时点整库备份，或另行审核缺失步骤。回退至 .06 时，按 .04 核对恢复后的 `idx_stock_style(style_id,deleted,document_id)`、`idx_stock_material(material_id,deleted,document_id)`，确认函数索引、报工索引及新约束均已随备份回退后，再启动配套旧版本。已有业务写入时先保全新增数据和流水，核对报工、领料、退料、核销、库位及库存批次的关联后再成套恢复，不能单独删索引、删表或覆盖余额。

## 财务往来、检验与成品业务升级

适用于已完成 `20261228.09` 的库。沿用上一节 MySQL 版本、函数索引及检查约束要求。先在隔离副本验证升级和备份恢复。维护窗口内暂停业务写入、菜单调整、页面发布和授权修改，备份全库并保存当前脚本版本、原表行数、按主键核对的旧列数据及角色、个人、字段、范围和应用授权清单。

1. **升级前**核对四张新表均不存在，库存单头、库存明细、货品规格及供货记录尚无本次八列，`stock_line` 仍有 .07 的 `idx_stock_progress`。下表所列四个目录与原 `STOCK_SALE` 各有一个有效节点。按 .15 的菜单编号、路径、组件及操作码排查重复和历史授权，按 .16 的资源码排查同名布局。任一冲突先核对已应用版本。
2. **执行 .10 至 .14**，按序逐份执行一次。改表可能等待元数据锁，提前预留索引重建空间。.10 两次改表分别提交。核对 `ck_stock_line_source` 及 `idx_stock_source` 取代旧报工单列来源索引，原报工数据不变。.11 核对单号、有效期初及每单每种流水事件唯一。.12 日期可单边为空，均有值时起日不晚于止日。.13 历史检验附加列为空。.14 同一仓库、月首日期唯一，状态只允许 0 或 1。此时新表均为空，历史单据不自动过账、月结或生成期初。
3. **执行 .15 再 .16**，每个文件在同一连接中完整执行。菜单使用当前最大主键后连续 240 个编号，布局使用当前最大主键后 11 个编号。冲突时立即停止并回滚未提交的事务，禁止跳过错误继续执行。不能复用旧角色的菜单或字段授权来代替新增业务的独立授权。

| 既有上级 | 新增页面 | 新增操作点 | 新增布局 |
| --- | ---: | --- | ---: |
| 财务管理 `SUPPLY_SETTLEMENT_ROOT` | 6 | 每页 10 项业务、9 项设计及调用 | 6 |
| 库存管理 `MATERIAL_STOCK_ROOT` | 4 | 次品退厂、客户退货各 21 项，配货 20 项，成品月结 4 项 | 3 |
| 原成品销售出库单 `STOCK_SALE` | 0 | 追加 `stock:sale:transfer`，原操作点保留 | 0 |
| 收货与入库 `SUPPLY_RECEIPT_ROOT` | 2 | 每页 9 项业务、8 项设计及调用 | 2 |
| 产品档案 `PRODUCT_ROOT` | 2 | 条码管理 5 项，价格管理 6 项 | 0 |

恢复业务前逐项比对上述数量、索引和检查约束。旧表原列、库存流水、已发布布局及各类授权应与备份一致。新增菜单、设计和外部调用权限按实际岗位及应用另行分配。样例不参加升级，隔离库操作见[财务、检验、成品与条码价格演示](demo/demo.md#财务检验成品与条码价格)。

**中断恢复。** 保持停写，按对象逐项核实隐式提交的 DDL 和已提交的菜单、布局事务。成功的增量不得重放。尚无新业务写入时，可恢复同一时点的整库备份及配套旧程序，或另行审核缺失步骤。回到 .09 要复核报工索引、原菜单和权限。若已有写入，先保全新增数据，成套核对配货与销售退货来源、批次流水与月结、检验与收退、条码价格及财务单据和冲销流水。禁止单独清空月结、删除过账记录或覆盖原业务数据。

## 排产档案升级

排产分支的四份脚本与主线同号，以下按完整文件名区分。先核对实际表、订单列、字典、菜单和授权。已经应用的变更保留原状，不改号重放；部分完成或来源不明时，先核对原分支和备份。仅在确认缺失并通过审核后按下文补齐。

| 分支版本 | 脚本 | 内容 |
| :--- | :--- | :--- |
| `20261228.17` | [排产档案结构与订单引用](migration/compatibility/V20261228.17__aps_archives.sql) | 新建 13 张排产表；`trade_order` 加可空 `period_id`，`trade_order_milestone` 加 4 列及 3 索引；不建 `advance_days`，保留历史订单文本、日期与完工记录 |
| `20261228.18` | [排产档案字典](migration/compatibility/V20261228.18__aps_dictionary.sql) | 新增 `order_report_node` 及 19 条前导零上报节点（`'001'`～`'020'`，排除 `'009'`），复用 `order_class`、`sample_node` |
| `20261228.19` | [排产档案菜单与布局](migration/compatibility/V20261228.19__aps_menus.sql) | `ARCHIVE_ROOT` 下新增排产档案分组、3 页及 59 项操作点、3 份空布局；`PRODUCTION_ORDER` 追加选方案与预览 2 项操作点；不写授权表 |
| `20261228.20` | [排产档案 ADMIN 合并授权](migration/compatibility/V20261228.20__aps_admin.sql) | 按有效编码 `role_code = 'ADMIN'` 唯一定位角色，合并授予菜单、数据范围（101/403/801/802/803=全部）及静态/动态字段权限，输出差异与受影响账号清单 |

适用于已完成 `20261228.16` 的 MySQL 8.0.16 及以上版本（依赖 `trade_order`、`trade_order_milestone`、`support_page_design`、`support_page_value` 及 `order_class`/`sample_node` 字典）。必须先在获准的 MySQL 8 隔离库分别基于新库基线与带历史订单的升级前备份演练并验证备份可恢复，再由数据库操作人按序执行。

### 1. 维护窗口、备份与升级前核对

维护窗口内暂停全部业务写操作（`trade_order` 与 `trade_order_milestone` 改表存在元数据锁与索引构建窗口）、暂停字典与菜单维护、暂停页面设计发布，并**冻结角色与用户授权变更**直至 `.20` 提交与会话核销完毕。完成可恢复全库备份后，留存历史生产订单（`period_name`、`cycle_days`、里程碑明细）与授权表快照，并执行以下只读前置核对：

```sql
-- 1) 13 张排产新表与订单新增列尚未存在（均应为 0）
SELECT COUNT(*) AS occupied_aps_tables FROM information_schema.tables
WHERE table_schema = DATABASE()
  AND table_name IN (
      'aps_node','aps_node_ref','partner_factory_node',
      'aps_workflow','aps_workflow_row','aps_workflow_row_ref','aps_workflow_child',
      'aps_workflow_calc','aps_workflow_term',
      'aps_period','aps_period_category','aps_period_row','aps_period_child'
  );
SELECT COUNT(*) AS occupied_order_cols FROM information_schema.columns
WHERE table_schema = DATABASE()
  AND ((table_name = 'trade_order' AND column_name = 'period_id')
       OR (table_name = 'trade_order_milestone'
           AND column_name IN ('node_id','workflow_row_id','manual_adjusted_flag','active_workflow_row_id')));

-- 2) 字典前置：order_class、sample_node 均有效（应为 2），order_report_node 尚未占用（应为 0）
SELECT COUNT(*) AS reused_dicts FROM dict WHERE dict_code IN ('order_class','sample_node') AND deleted = 0;
SELECT COUNT(*) AS occupied_report_dict FROM dict WHERE dict_code = 'order_report_node' AND deleted = 0;

-- 3) 菜单与角色前置：三个父级/联动节点均恰有 1 条有效记录，排产菜单/权限/布局占用均为 0，ADMIN 角色恰有 1 条有效记录
SELECT menu_no, COUNT(*) AS cnt FROM menu
WHERE deleted = 0 AND disabled_flag = 0
  AND ((menu_type = 1 AND menu_no = 'ARCHIVE_ROOT')
       OR (menu_type = 2 AND menu_no IN ('PARTNER_FACTORY','PRODUCTION_ORDER')))
GROUP BY menu_no;
SELECT COUNT(*) AS occupied_aps_menus FROM menu
WHERE menu_no IN ('ARCHIVE_APS_ROOT','APS_NODE','APS_WORKFLOW','APS_PERIOD')
   OR path IN ('/business/archive/aps','/business/aps/node/list','/business/aps/workflow/list','/business/aps/period/list')
   OR api_perms REGEXP '^(aps:|design:aps(Node|Workflow|Period):)'
   OR web_perms REGEXP '^(aps:|design:aps(Node|Workflow|Period):)'
   OR api_perms IN ('order:productionorder:apsSelect','order:productionorder:milestonePreview')
   OR web_perms IN ('order:productionorder:apsSelect','order:productionorder:milestonePreview');
SELECT COUNT(*) AS occupied_aps_layouts FROM support_page_design
WHERE resource_code IN ('apsNode','apsWorkflow','apsPeriod');
SELECT COUNT(*) AS active_admin_roles FROM role WHERE role_code = 'ADMIN' AND deleted = 0;
```

发现任一冲突、父菜单异常或有效 `ADMIN` 角色数量不等于 1 时立即停止，先核查来源后再推进。

### 2. 逐脚本执行与分步核验

使用支持 `DELIMITER` 的原生 MySQL 8 客户端，在同一会话按序逐份执行一次，遇错即停：

1. **执行 `V20261228.17__aps_archives.sql`**（结构与订单引用）：
   - 核对 13 张新表齐全、字符集均为 `utf8mb4` / `utf8mb4_0900_as_cs`、无 `AUTO_INCREMENT`、每表非主键索引均 `<= 5`，且 `aps_period_row` **不存在** `advance_days` 列（提前期固定按 0 计算）。
   - 核对 `trade_order.period_id` 可空，且既有历史订单的 `period_name`、`cycle_days` 及原有 `trade_order_milestone` 记录的计划/实际日期与文本全部原样保留，新增 `period_id`、`node_id`、`workflow_row_id` 均为 `NULL`、`manual_adjusted_flag = 0`。
   - 核对 `trade_order_milestone` 的 3 个新索引（`uk_auto_row`、`idx_node`、`idx_workflow_row`）与生成列 `active_workflow_row_id`（逻辑删除行释放 `uk_auto_row` 唯一键）。
2. **执行 `V20261228.18__aps_dictionary.sql`**（排产字典）：
   - 核对 `order_report_node` 下有效 `dict_data` 恰有 19 条，保留前导零 `'001'`～`'008'`、`'010'`～`'020'`，**不包含 `'009'`**；`order_class` 与 `sample_node` 未被改动。
3. **执行 `V20261228.19__aps_menus.sql`**（菜单、操作点与初始布局）：
   - 核对在 `ARCHIVE_ROOT` 下新增 1 个分组目录 `ARCHIVE_APS_ROOT`、3 个页面（`APS_NODE`、`APS_WORKFLOW`、`APS_PERIOD`）和 59 项排产操作点（流程与周期均含「明细工作簿导入」），并在 `PRODUCTION_ORDER` 下追加 2 项联动操作点（`order:productionorder:apsSelect`、`order:productionorder:milestonePreview`），合计 65 条菜单记录；`support_page_design` 新增 3 份空布局（`apsNode`、`apsWorkflow`、`apsPeriod`）。本脚本不写入任何授权表。
4. **执行 `V20261228.20__aps_admin.sql`**（系统管理员合并授权）：
   - 仅按 `role_code = 'ADMIN' AND deleted = 0` 唯一定位角色（不按角色名匹配，不修改任何账号的 `administrator_flag`），在角色排他锁内合并授予菜单、数据范围（`101` 款号分类、`403` 生产订单、`801` 生产节点、`802` 生产流程、`803` 生产周期统一为 `view_type = 10` 全部且 `department_ids = '[]'`）及字段权限（含排产三档主从静态目录、加工厂 `nodeIds`、生产订单联动、上游来源查看权及已发布动态字段）；恢复已撤销项、升级较窄数据范围、清理本次域重复有效项，跳过已满足项，绝不修改无关域与其他角色/个人授权。
   - 保存脚本返回的 3 个结果集：结果集 1（变更汇总与 `revocation_required`）、结果集 2（逐项差异明细）与结果集 3（去重后的全部有效受影响账号清单）。

升级后核验查询：

```sql
-- 1) 验证无 advance_days，且 13 表与订单新增列/索引到位
SELECT COUNT(*) AS has_advance_days FROM information_schema.columns
WHERE table_schema = DATABASE() AND table_name = 'aps_period_row' AND column_name = 'advance_days';
SHOW INDEX FROM trade_order_milestone WHERE Key_name IN ('uk_auto_row','idx_node','idx_workflow_row');

-- 2) 验证 order_report_node 恰有 19 项（前导零完整且排除 009）
SELECT COUNT(*) AS cnt,
       SUM(d.data_value = '001') AS has_001,
       SUM(d.data_value = '009') AS has_009,
       SUM(d.data_value = '020') AS has_020
FROM dict t JOIN dict_data d ON d.dict_id = t.id
WHERE t.dict_code = 'order_report_node' AND t.deleted = 0 AND d.deleted = 0;

-- 3) 验证 3 页操作点与布局（apsNode 6+8、apsWorkflow 17+9、apsPeriod 10+9）及生产订单 2 项新增操作
SELECT p.menu_no, COUNT(DISTINCT d.id) AS layouts,
       COUNT(DISTINCT CASE WHEN a.web_perms LIKE 'aps:%' THEN a.web_perms END) AS business_actions,
       COUNT(DISTINCT CASE WHEN a.web_perms LIKE 'design:aps%' THEN a.web_perms END) AS design_actions
FROM menu p
LEFT JOIN menu a ON a.parent_id = p.id AND a.context_menu_id = p.id AND a.menu_type = 3
  AND a.deleted = 0 AND a.api_perms = a.web_perms
LEFT JOIN support_page_design d ON d.resource_code = CASE p.menu_no
    WHEN 'APS_NODE' THEN 'apsNode' WHEN 'APS_WORKFLOW' THEN 'apsWorkflow' WHEN 'APS_PERIOD' THEN 'apsPeriod' END
WHERE p.deleted = 0 AND p.menu_type = 2 AND p.menu_no IN ('APS_NODE','APS_WORKFLOW','APS_PERIOD')
GROUP BY p.id, p.menu_no ORDER BY p.menu_no;
SELECT web_perms FROM menu
WHERE deleted = 0 AND menu_type = 3
  AND web_perms IN ('order:productionorder:apsSelect','order:productionorder:milestonePreview')
ORDER BY web_perms;

-- 4) 验证 ADMIN 数据范围在 5 个域均唯一有效且为 10（全部），且无只读字段被误授修改权
SELECT ds.data_scope_type, COUNT(*) AS active_rows, MIN(ds.view_type) AS min_vt, MAX(ds.view_type) AS max_vt
FROM role_data_scope ds JOIN role r ON r.id = ds.role_id AND r.role_code = 'ADMIN' AND r.deleted = 0
WHERE ds.deleted = 0 AND ds.data_scope_type IN (101,403,801,802,803)
GROUP BY ds.data_scope_type ORDER BY ds.data_scope_type;
SELECT COUNT(*) AS illegal_readonly_edits
FROM role_field_permission fp JOIN role r ON r.id = fp.role_id AND r.role_code = 'ADMIN' AND r.deleted = 0
WHERE fp.deleted = 0 AND fp.action_type = 2
  AND (
      (fp.resource_code = 'apsPeriodRow' AND fp.field_code IN ('summaryDays','diffDays'))
      OR (fp.resource_code IN ('apsNode','apsWorkflow','apsPeriod') AND fp.field_code IN ('createBy','createTime','updateBy','updateTime'))
      OR (fp.resource_code = 'productionOrder' AND fp.field_code IN ('orderNo','status'))
      OR fp.resource_code IN ('processGroup','processOperation','processOutsource','materialCategory','productCategory')
  );
```

### 3. 提交后会话失效、重试与后续动态字段

- 仅当 `V20261228.20` 已成功提交且结果集 1 中 `total_changes > 0`（`revocation_required = 'YES'`）时，由具备全员用户管理范围且拥有 `system:user:disabled` 权限的操作人，按结果集 3 逐账号调用 `DELETE /admin/user/sessions`（请求体 `{"id": "<userId>"}`）注销在线终端并同步清理权限缓存；**当前操作人自身必须最后处理**（注销后重新登录并核验三页及联动入口）。
- 若调用失败或返回部分失败码 `30039`，**仅对失败列表中的 `failedUserIds` 重试**，严禁重复执行 `.20`；重试仍失败时暂停开放新入口，先恢复缓存/会话节点后再补齐注销。
- 若 `.20` 发生回滚或 `total_changes = 0`（无实际授权变更），**严禁注销任何账号会话**。
- 其他业务角色、个人直接授权与开放应用不自动授权，按岗位按需配置；升级后通过页面设计新发布的动态字段，按既有的发布后授权流程分配，不再重跑 `.20`。

### 4. 中断恢复与测试演示

- **DDL 中断恢复（`.17`）**：MySQL 的建表与改表语句会隐式提交。若 `.17` 中途失败，立即停写并保留报错，按 `information_schema` 核对已生效的表、列与索引；尚无业务写入时优先从同一时点整库备份恢复，**严禁整批重放已成功的 DDL**。
- **事务脚本恢复（`.18`～`.20`）**：三份脚本均采用单事务并在前置校验不符时报错回滚。回滚后仅排查原因并重跑该份脚本；若仅过程清理语句失败，须先核对数据是否已提交，确认未提交后才可重跑。
- **已有写入后的回退**：先停写保全增量，成套恢复排产 13 表、订单 2 表、字典、菜单、布局与授权表至同一时点，禁止仅删除新表、新列或手动清空授权表。
- **演示数据**：测试环境隔离库可按[排产档案演示说明](demo/demo.md#排产档案)执行 [demo-aps.sql](demo/demo-aps.sql)，演示样本不参加正式升级。

## 工位方案升级

按[主线](#选择起点)确认之前批次、严格模式及支持强制 CHECK 的 MySQL 8 版本。已有制单、工序、人员、班组、工票、派工及页面设计是必要前提。每份脚本仅执行一次，应用不会自动建表或登记菜单。生产变更遵循原升级要求。

1. 核对授权、备份与停写安排。至少记录菜单、授权、公司配置、人员、制单、派工和动态值的前态，保留可恢复快照。运行[只读前置检查](checks/工位方案_核对.sql)，须恰有一组合法的生产管理、工序派工及查询操作，新增布局、四表、权限、历史引用和排序占位均不存在。记录菜单和布局的下一主键。不可依靠跳号或临时修改原菜单解决冲突。
2. 在无写入期间执行一次 [.28 结构和初始布局](migration/versions/V20261231.28__workstation_plan.sql)，按前置检查再次复核。四表依次 18、16、18、10 列，含主键的索引数依次 5、6、5、4，生效检查依次 4、2、2、1。两份空布局从记录的下一主键连续新增，资源依次为 `workstationPlan` 和 `workstationEquipment`。执行[四表只读检查](checks/工位方案_结构完成后核对.sql)，首次部署应均为空。原表、单据、配置和授权不变。
3. 复核预留的连续 32 个菜单键及排序 54、56，执行一次 [.29 新增菜单](migration/versions/V20261231.29__workstation_menu.sql)。设备组与机台为第 1 条及随后 13 个操作，工位方案为第 15 条及随后 17 个操作。检查父级、组件、页面权限、上下文、启用状态和顺序。再次运行两份检查，核对角色、个人、范围、开放授权、通知和动态值没有新增。与原快照逐项比对已有配置。启用配套前后端后按[操作说明](../../docs/02-业务领域/仓储与生产执行领域/工位方案与设备组.md)仅对需要的入口设置字段、操作与最小范围。
4. 中途失败时停止并核对已创建对象。DDL 隐式提交，不重放 .28，不以删表处理半成品。菜单事务尚未提交可原会话回滚。已提交时保留现场，停止新增入口并回切配套前后端。若没有后续业务且实际需要恢复数据库，在原停写范围内从升级前快照整体恢复并核对原记录。若已产生工位、派工、布局或授权，则保留新数据和关联，先核查增量与版本再制定保留业务的恢复方案。不要按编号范围直接删除。


## 年度企划与分配升级

1. 在主线 .29 完成后停止相关写入，留存结构与数据备份、当前版本、菜单与布局原始状态。先运行[只读前置核对](checks/年度企划_核对.sql)。任何非预期结果均需人工核实，不能改已有菜单或历史单号腾位置。
2. 同一维护窗口按顺序各执行一次 .30 与 .31。MySQL DDL 分步提交，结构脚本和菜单脚本均无动态幂等分支。确认四表、两条空布局完成后再进行纯新增菜单，确保分配主键期间没有并发菜单或布局写入。只有两个新增页面、29 个操作，没有角色或应用授权。
3. 用[结构和权限核对](checks/年度企划_结构完成后核对.sql)检查实际结果，复核没有额外授权、原记录无变化。先完成数据库升级再启用匹配版本服务，款号删除和退回设计款的引用校验依赖新表。权限由管理员按岗位明确分配，人员、分类、款类和字段仍依赖各自范围。
4. 升级中断时先保留已完成的步骤与实际版本，停止新入口，核对差异后只处理失败部分。未启用前可用维护窗口备份整体恢复。已有新业务后保留原单、明细、扩展、生成款及审计，先停用相关写口，恢复匹配的应用与一致数据快照。禁止直接删表或重跑菜单增量，禁止在引用保护缺失的旧版本开放款号删除。

[业务规则、接口和验证](../../docs/02-业务领域/订单与采购领域/年度企划与设计师分配.md)
