-- 排产档案结构与生产订单引用增量（MySQL 8）。作者：lzl
-- 前置版本：V20261228.16（依赖已有 trade_order、trade_order_milestone 等基线与单据表）。
-- 说明：
--   1. 新建排产档案 13 张表：aps_node、aps_node_ref、partner_factory_node、aps_workflow、aps_workflow_row、
--      aps_workflow_row_ref、aps_workflow_child、aps_workflow_calc、aps_workflow_term、aps_period、
--      aps_period_category、aps_period_row、aps_period_child。
--   2. 扩展 trade_order（新增可空 period_id）与 trade_order_milestone（新增 node_id、workflow_row_id、
--      manual_adjusted_flag、active_workflow_row_id 及三个索引），保留历史订单文本、日期与完工记录。
--   3. 提前期固定按 0 计算，aps_period_row 不建 advance_days 列。
--   4. 执行前须停写并完成可恢复备份；MySQL DDL 会隐式提交，中断时先核对已生效对象，禁止整份重放。

CREATE TABLE aps_node (
    id bigint(20) unsigned NOT NULL COMMENT '主键',
    name varchar(100) NOT NULL COMMENT '节点名称',
    short_name varchar(20) DEFAULT NULL COMMENT '简称',
    external_id int DEFAULT NULL COMMENT '外部ID（普通整数，允许负值，不作主键、唯一键或关联键）',
    node_type tinyint unsigned DEFAULT NULL COMMENT '节点类型',
    order_type tinyint unsigned DEFAULT NULL COMMENT '适用订单类型',
    sort_order int unsigned NOT NULL COMMENT '序号',
    remark varchar(255) DEFAULT NULL COMMENT '备注',
    source_type smallint unsigned DEFAULT NULL COMMENT '数据来源',
    date_type tinyint unsigned DEFAULT NULL COMMENT '日期类型',
    date_source tinyint unsigned DEFAULT NULL COMMENT '日期来源',
    term_type tinyint unsigned DEFAULT NULL COMMENT '期限类型',
    material_source tinyint unsigned DEFAULT NULL COMMENT '物料来源',
    main_material_flag tinyint unsigned DEFAULT NULL COMMENT '主料范围',
    close_need_qty_flag tinyint unsigned DEFAULT NULL COMMENT '结案取需求数',
    process_group_type tinyint unsigned DEFAULT NULL COMMENT '工序组类型',
    process_group_id bigint(20) unsigned DEFAULT NULL COMMENT '工序组主键',
    send_type tinyint unsigned DEFAULT NULL COMMENT '车间交接点',
    external_process_id bigint(20) unsigned DEFAULT NULL COMMENT '单选加工工序主键',
    process_id bigint(20) unsigned DEFAULT NULL COMMENT '生产工序主键',
    process_match_type tinyint unsigned DEFAULT NULL COMMENT '生产工序匹配方式',
    online_flag tinyint unsigned NOT NULL DEFAULT 0 COMMENT '上线工序',
    report_node_code varchar(64) DEFAULT NULL COMMENT '订单或样板上报节点编码',
    reach_rate decimal(5,2) unsigned DEFAULT NULL COMMENT '达成率百分比',
    full_capacity_rate decimal(8,4) unsigned DEFAULT NULL COMMENT '当天产能全算的占比下限',
    previous_day_rate decimal(8,4) unsigned DEFAULT NULL COMMENT '产能计入前一天的占比上限',
    finish_percent_type tinyint unsigned DEFAULT NULL COMMENT '完成比例口径',
    qty_source tinyint unsigned DEFAULT NULL COMMENT '数量来源',
    actual_rate_type tinyint unsigned DEFAULT NULL COMMENT '实际比率口径',
    handover_qty_type tinyint unsigned DEFAULT NULL COMMENT '交接数量口径',
    manual_finish_flag tinyint unsigned NOT NULL DEFAULT 0 COMMENT '手填完成数',
    order_closed_flag tinyint unsigned NOT NULL DEFAULT 0 COMMENT '订单结案',
    merge_flag tinyint unsigned NOT NULL DEFAULT 0 COMMENT '合并',
    by_finish_qty_flag tinyint unsigned NOT NULL DEFAULT 0 COMMENT '按完成数',
    precise_time_flag tinyint unsigned NOT NULL DEFAULT 0 COMMENT '精确到时间',
    release_stock_type tinyint unsigned DEFAULT NULL COMMENT '库存释放方式',
    department_id bigint(20) unsigned NOT NULL COMMENT '建档部门',
    version int unsigned NOT NULL DEFAULT 0 COMMENT '版本号',
    deleted tinyint unsigned NOT NULL DEFAULT 0 COMMENT '逻辑删除',
    create_by bigint(20) unsigned NOT NULL DEFAULT 0 COMMENT '创建人',
    create_time datetime NOT NULL COMMENT '创建时间',
    update_by bigint(20) unsigned NOT NULL DEFAULT 0 COMMENT '更新人',
    update_time datetime DEFAULT NULL COMMENT '更新时间',
    active_name varchar(100) GENERATED ALWAYS AS (IF(deleted = 0, TRIM(name), NULL)) VIRTUAL COMMENT '有效名称',
    PRIMARY KEY (id),
    UNIQUE KEY uk_name (active_name),
    KEY idx_sequence (deleted, sort_order, id),
    KEY idx_group (process_group_id, deleted),
    KEY idx_external (external_process_id, deleted),
    KEY idx_process (process_id, deleted)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_as_cs COMMENT='排产档案：生产节点';
-- deleted：0 正常，1 已删除。
-- node_type：NULL 未选择，0 其他，1 工艺，2 关键事项，3 自购主料齐料，4 客供主料齐料，5 自购辅料齐料，6 客供辅料齐料，7 子流程，8 洗水厂。
-- order_type：NULL 通用，0 大货，1 样板。
-- source_type：1 制单，2 裁单，3 生产汇报，4 车间交接，5 成品入库，6 产量上报，7 上线，8 车缝下线，9 尾部下线，10 外协入库，
--     11 面料采购，12 辅料采购，13 面料入库，14 辅料入库，15 面料出库，16 辅料出库，17 成品出库，18 物料加工按入库取数，
--     19 订单进度上报，20 样板上报，21 外协加工，22 样板收客资料，23 生产订单，24 款号档案，25 样板订单，26 成品装箱，
--     27 加工领面料，28 加工领辅料，29 加工面料入库单，30 加工辅料入库单，31 报价单，32 成品质检，33 样衣入库，34 样衣出库，
--     35 样衣评审，36 面料BOM，37 辅料BOM，38 面料送货单，39 辅料送货单，40 工艺路线，41 应收对账单，42 应收收款单，43 预收款单，
--     44 预约入库，45 车间计划，46 样品销售订单，47 物料加工单，48 外协领面料通知单，49 外协领辅料通知单，
--     50 外协领面料单，51 外协领辅料单，1401 车缝辅料入库，1402 包装辅料入库。
-- date_type：1 最早，2 最晚（默认），6 明细日期（仅来源 23）。date_source：1 填单，2 交货，3 工厂交货，4 加工分配，5 出厂，6 审核，
--     7 汇报开始，8 汇报结束，9 确认，10 收货，11 财务审核，12 结案日期（仅来源 23）。
-- term_type：1 前期物料，2 中期物料，3 后期物料。material_source：1 自购，3 客供。main_material_flag：0 全部，1 主料。
-- process_group_type：1 裁床，2 车缝，3 尾部。process_match_type：0 编号，1 名称。online_flag：0 否，1 是（仅来源 3）。
-- send_type：1 裁床，2 裁片加工-收，3 车缝，4 外发加工-收，5 尾部，6 裁片加工-发，7 外发加工-发。
-- finish_percent_type：0 订单数，1 裁剪数，2 成品入库数，3 成品出库数。actual_rate_type：1 订单数，2 裁剪数。
-- qty_source：0 工艺正品数，1 最早转出，2 最晚转出，3 最早转入，4 最晚转入，5 累计转出，6 累计转入，7 最小序号累计转出。
-- handover_qty_type：0 片数，1 件数。release_stock_type：0 面辅料，1 面料，2 辅料。
-- close_need_qty_flag、manual_finish_flag、order_closed_flag、merge_flag、by_finish_qty_flag、precise_time_flag：0 否，1 是。

CREATE TABLE aps_node_ref (
    id bigint(20) unsigned NOT NULL COMMENT '主键',
    node_id bigint(20) unsigned NOT NULL COMMENT '生产节点主键',
    ref_type tinyint unsigned NOT NULL COMMENT '条件用途',
    ref_id bigint(20) unsigned NOT NULL COMMENT '来源档案主键',
    deleted tinyint unsigned NOT NULL DEFAULT 0 COMMENT '逻辑删除',
    create_by bigint(20) unsigned NOT NULL DEFAULT 0 COMMENT '创建人',
    create_time datetime NOT NULL COMMENT '创建时间',
    update_by bigint(20) unsigned NOT NULL DEFAULT 0 COMMENT '更新人',
    update_time datetime DEFAULT NULL COMMENT '更新时间',
    active_flag tinyint unsigned GENERATED ALWAYS AS (IF(deleted = 0, 1, NULL)) VIRTUAL COMMENT '有效关联标记',
    PRIMARY KEY (id),
    UNIQUE KEY uk_ref (node_id, ref_type, ref_id, active_flag),
    KEY idx_source (ref_type, ref_id, deleted)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_as_cs COMMENT='排产档案：节点多选取数条件';
-- deleted：0 正常，1 已删除。active_flag：1 有效，删除后为 NULL。
-- ref_type：1 发出厂，2 接收厂，3 归属厂，4 面料分类，5 辅料分类，6 工艺路线加工工序。

CREATE TABLE partner_factory_node (
    id bigint(20) unsigned NOT NULL COMMENT '主键',
    factory_id bigint(20) unsigned NOT NULL COMMENT '加工厂主键',
    node_id bigint(20) unsigned NOT NULL COMMENT '生产节点主键',
    deleted tinyint unsigned NOT NULL DEFAULT 0 COMMENT '逻辑删除',
    create_by bigint(20) unsigned NOT NULL DEFAULT 0 COMMENT '创建人',
    create_time datetime NOT NULL COMMENT '创建时间',
    update_by bigint(20) unsigned NOT NULL DEFAULT 0 COMMENT '更新人',
    update_time datetime DEFAULT NULL COMMENT '更新时间',
    active_flag tinyint unsigned GENERATED ALWAYS AS (IF(deleted = 0, 1, NULL)) VIRTUAL COMMENT '有效关联标记',
    PRIMARY KEY (id),
    UNIQUE KEY uk_factory_node (factory_id, node_id, active_flag),
    KEY idx_node (node_id, deleted, factory_id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_as_cs COMMENT='加工厂档案：可承接的生产节点';
-- deleted：0 正常，1 已删除。active_flag：1 有效，删除后为 NULL。

CREATE TABLE aps_workflow (
    id bigint(20) unsigned NOT NULL COMMENT '主键',
    name varchar(255) NOT NULL COMMENT '流程名称',
    order_type tinyint unsigned NOT NULL COMMENT '适用订单类型',
    reverse_date_type tinyint unsigned DEFAULT NULL COMMENT '倒排依据',
    start_date_calc tinyint unsigned DEFAULT NULL COMMENT '开始日期算法',
    order_class varchar(100) DEFAULT NULL COMMENT '订单类别',
    bill_tag tinyint unsigned DEFAULT NULL COMMENT '单据标签',
    report_type tinyint unsigned DEFAULT NULL COMMENT '汇报方式',
    forward_date_type tinyint unsigned DEFAULT NULL COMMENT '正排依据',
    delay_day_type tinyint unsigned DEFAULT NULL COMMENT '延期天数口径',
    department_id bigint(20) unsigned NOT NULL COMMENT '建档部门',
    version int unsigned NOT NULL DEFAULT 0 COMMENT '版本号',
    deleted tinyint unsigned NOT NULL DEFAULT 0 COMMENT '逻辑删除',
    create_by bigint(20) unsigned NOT NULL DEFAULT 0 COMMENT '创建人',
    create_time datetime NOT NULL COMMENT '创建时间',
    update_by bigint(20) unsigned NOT NULL DEFAULT 0 COMMENT '更新人',
    update_time datetime DEFAULT NULL COMMENT '更新时间',
    active_name varchar(255) GENERATED ALWAYS AS (IF(deleted = 0, TRIM(name), NULL)) VIRTUAL COMMENT '有效名称',
    PRIMARY KEY (id),
    UNIQUE KEY uk_name (active_name)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_as_cs COMMENT='排产档案：生产流程';
-- deleted：0 正常，1 已删除。
-- order_type：0 大货，1 样板，2 面料生产订单。reverse_date_type：0 出厂日，1 交货日。
-- start_date_calc：0 结束日减准备期和生产期，1 结束日减准备期。bill_tag：0 首单，1 返单。
-- report_type：1 按节点顺序，2 不限顺序。forward_date_type：1 开单日，2 预计上线日，3 审核时间。delay_day_type：1 最新日期，2 最早日期。

CREATE TABLE aps_workflow_row (
    id bigint(20) unsigned NOT NULL COMMENT '主键',
    workflow_id bigint(20) unsigned NOT NULL COMMENT '生产流程主键',
    node_id bigint(20) unsigned NOT NULL COMMENT '生产节点主键',
    schedule_type tinyint unsigned NOT NULL COMMENT '排产类型',
    sort_order int unsigned NOT NULL COMMENT '序号',
    previous_row_id bigint(20) unsigned DEFAULT NULL COMMENT '前置流程行主键',
    next_row_id bigint(20) unsigned DEFAULT NULL COMMENT '后续流程行主键',
    control_row_id bigint(20) unsigned DEFAULT NULL COMMENT '前置控制流程行主键',
    end_flag tinyint unsigned NOT NULL DEFAULT 0 COMMENT '结束标志',
    deleted tinyint unsigned NOT NULL DEFAULT 0 COMMENT '逻辑删除',
    create_by bigint(20) unsigned NOT NULL DEFAULT 0 COMMENT '创建人',
    create_time datetime NOT NULL COMMENT '创建时间',
    update_by bigint(20) unsigned NOT NULL DEFAULT 0 COMMENT '更新人',
    update_time datetime DEFAULT NULL COMMENT '更新时间',
    active_flag tinyint unsigned GENERATED ALWAYS AS (IF(deleted = 0, 1, NULL)) VIRTUAL COMMENT '有效关联标记',
    main_workflow_id bigint(20) unsigned GENERATED ALWAYS AS (IF(deleted = 0 AND schedule_type = 1, workflow_id, NULL)) VIRTUAL COMMENT '有效主节点所属流程',
    end_workflow_id bigint(20) unsigned GENERATED ALWAYS AS (IF(deleted = 0 AND end_flag = 1, workflow_id, NULL)) VIRTUAL COMMENT '有效结束节点所属流程',
    PRIMARY KEY (id),
    UNIQUE KEY uk_node (workflow_id, node_id, active_flag),
    UNIQUE KEY uk_main (main_workflow_id),
    UNIQUE KEY uk_end (end_workflow_id),
    KEY idx_node (node_id, deleted),
    KEY idx_sequence (workflow_id, deleted, sort_order, id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_as_cs COMMENT='排产档案：流程节点';
-- deleted：0 正常，1 已删除。active_flag：1 有效，删除后为 NULL。
-- schedule_type：1 主排产，2 次要排产，3 不排产。end_flag：0 否，1 是。

CREATE TABLE aps_workflow_row_ref (
    id bigint(20) unsigned NOT NULL COMMENT '主键',
    workflow_row_id bigint(20) unsigned NOT NULL COMMENT '流程行主键',
    ref_type tinyint unsigned NOT NULL COMMENT '关联用途',
    ref_id bigint(20) unsigned NOT NULL COMMENT '来源档案主键',
    deleted tinyint unsigned NOT NULL DEFAULT 0 COMMENT '逻辑删除',
    create_by bigint(20) unsigned NOT NULL DEFAULT 0 COMMENT '创建人',
    create_time datetime NOT NULL COMMENT '创建时间',
    update_by bigint(20) unsigned NOT NULL DEFAULT 0 COMMENT '更新人',
    update_time datetime DEFAULT NULL COMMENT '更新时间',
    active_flag tinyint unsigned GENERATED ALWAYS AS (IF(deleted = 0, 1, NULL)) VIRTUAL COMMENT '有效关联标记',
    PRIMARY KEY (id),
    UNIQUE KEY uk_ref (workflow_row_id, ref_type, ref_id, active_flag),
    KEY idx_source (ref_type, ref_id, deleted)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_as_cs COMMENT='排产档案：流程节点多选关联';
-- deleted：0 正常，1 已删除。active_flag：1 有效，删除后为 NULL。
-- ref_type：1 工序组，2 指定部门。

CREATE TABLE aps_workflow_child (
    id bigint(20) unsigned NOT NULL COMMENT '主键',
    workflow_row_id bigint(20) unsigned NOT NULL COMMENT '所属流程行主键',
    node_id bigint(20) unsigned NOT NULL COMMENT '生产节点主键',
    schedule_type tinyint unsigned NOT NULL COMMENT '排产类型',
    sort_order int unsigned NOT NULL COMMENT '序号',
    deleted tinyint unsigned NOT NULL DEFAULT 0 COMMENT '逻辑删除',
    create_by bigint(20) unsigned NOT NULL DEFAULT 0 COMMENT '创建人',
    create_time datetime NOT NULL COMMENT '创建时间',
    update_by bigint(20) unsigned NOT NULL DEFAULT 0 COMMENT '更新人',
    update_time datetime DEFAULT NULL COMMENT '更新时间',
    active_flag tinyint unsigned GENERATED ALWAYS AS (IF(deleted = 0, 1, NULL)) VIRTUAL COMMENT '有效关联标记',
    PRIMARY KEY (id),
    UNIQUE KEY uk_child (workflow_row_id, node_id, active_flag),
    KEY idx_node (node_id, deleted)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_as_cs COMMENT='排产档案：流程子节点';
-- deleted：0 正常，1 已删除。active_flag：1 有效，删除后为 NULL。
-- schedule_type：2 次要排产，3 不排产。

CREATE TABLE aps_workflow_calc (
    id bigint(20) unsigned NOT NULL COMMENT '主键',
    workflow_id bigint(20) unsigned NOT NULL COMMENT '生产流程主键',
    start_type tinyint unsigned NOT NULL COMMENT '起点类别',
    start_row_id bigint(20) unsigned DEFAULT NULL COMMENT '起点流程行主键',
    target_row_id bigint(20) unsigned NOT NULL COMMENT '目标流程行主键',
    deleted tinyint unsigned NOT NULL DEFAULT 0 COMMENT '逻辑删除',
    create_by bigint(20) unsigned NOT NULL DEFAULT 0 COMMENT '创建人',
    create_time datetime NOT NULL COMMENT '创建时间',
    update_by bigint(20) unsigned NOT NULL DEFAULT 0 COMMENT '更新人',
    update_time datetime DEFAULT NULL COMMENT '更新时间',
    active_flag tinyint unsigned GENERATED ALWAYS AS (IF(deleted = 0, 1, NULL)) VIRTUAL COMMENT '有效关联标记',
    start_key bigint(20) unsigned GENERATED ALWAYS AS (COALESCE(start_row_id, 0)) VIRTUAL COMMENT '推算起点判重键',
    PRIMARY KEY (id),
    UNIQUE KEY uk_calc (workflow_id, start_type, start_key, target_row_id, active_flag),
    KEY idx_target (target_row_id, deleted),
    CONSTRAINT chk_aps_calc_start CHECK ((start_type = 1 AND start_row_id IS NOT NULL) OR (start_type IN (2, 3) AND start_row_id IS NULL))
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_as_cs COMMENT='排产档案：流程推算目标';
-- deleted：0 正常，1 已删除。active_flag：1 有效，删除后为 NULL。
-- start_type：1 流程行，2 开单日，3 倒排基准。默认推算用流程行向后累加、倒排基准向前扣减。

CREATE TABLE aps_workflow_term (
    id bigint(20) unsigned NOT NULL COMMENT '主键',
    calc_id bigint(20) unsigned NOT NULL COMMENT '推算目标主键',
    workflow_row_id bigint(20) unsigned NOT NULL COMMENT '参与计算的流程行主键',
    `mode` tinyint unsigned NOT NULL COMMENT '推算方式',
    deleted tinyint unsigned NOT NULL DEFAULT 0 COMMENT '逻辑删除',
    create_by bigint(20) unsigned NOT NULL DEFAULT 0 COMMENT '创建人',
    create_time datetime NOT NULL COMMENT '创建时间',
    update_by bigint(20) unsigned NOT NULL DEFAULT 0 COMMENT '更新人',
    update_time datetime DEFAULT NULL COMMENT '更新时间',
    active_flag tinyint unsigned GENERATED ALWAYS AS (IF(deleted = 0, 1, NULL)) VIRTUAL COMMENT '有效关联标记',
    PRIMARY KEY (id),
    UNIQUE KEY uk_term (calc_id, workflow_row_id, active_flag),
    KEY idx_row (workflow_row_id, deleted)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_as_cs COMMENT='排产档案：参与推算的周期节点';
-- deleted：0 正常，1 已删除。active_flag：1 有效，删除后为 NULL。
-- mode：1 加周期，2 减周期。

CREATE TABLE aps_period (
    id bigint(20) unsigned NOT NULL COMMENT '主键',
    name varchar(160) NOT NULL COMMENT '周期名称',
    workflow_id bigint(20) unsigned NOT NULL COMMENT '生产流程主键',
    flexible_days int unsigned NOT NULL DEFAULT 0 COMMENT '机动周期天数',
    fabric_warning_days int unsigned DEFAULT NULL COMMENT '面料入库预警天数',
    accessory_warning_days int unsigned DEFAULT NULL COMMENT '辅料入库预警天数',
    expiry_lead_days int unsigned DEFAULT NULL COMMENT '到期提前天数',
    disabled_flag tinyint unsigned NOT NULL DEFAULT 0 COMMENT '禁用标志',
    department_id bigint(20) unsigned NOT NULL COMMENT '建档部门',
    version int unsigned NOT NULL DEFAULT 0 COMMENT '版本号',
    deleted tinyint unsigned NOT NULL DEFAULT 0 COMMENT '逻辑删除',
    create_by bigint(20) unsigned NOT NULL DEFAULT 0 COMMENT '创建人',
    create_time datetime NOT NULL COMMENT '创建时间',
    update_by bigint(20) unsigned NOT NULL DEFAULT 0 COMMENT '更新人',
    update_time datetime DEFAULT NULL COMMENT '更新时间',
    active_name varchar(160) GENERATED ALWAYS AS (IF(deleted = 0, TRIM(name), NULL)) VIRTUAL COMMENT '有效名称',
    PRIMARY KEY (id),
    UNIQUE KEY uk_name (active_name),
    KEY idx_workflow (workflow_id, deleted)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_as_cs COMMENT='排产档案：生产周期';
-- deleted：0 正常，1 已删除。
-- disabled_flag：0 启用，1 禁用。

CREATE TABLE aps_period_category (
    id bigint(20) unsigned NOT NULL COMMENT '主键',
    period_id bigint(20) unsigned NOT NULL COMMENT '生产周期主键',
    category_id bigint(20) unsigned NOT NULL COMMENT '款号分类主键',
    deleted tinyint unsigned NOT NULL DEFAULT 0 COMMENT '逻辑删除',
    create_by bigint(20) unsigned NOT NULL DEFAULT 0 COMMENT '创建人',
    create_time datetime NOT NULL COMMENT '创建时间',
    update_by bigint(20) unsigned NOT NULL DEFAULT 0 COMMENT '更新人',
    update_time datetime DEFAULT NULL COMMENT '更新时间',
    active_flag tinyint unsigned GENERATED ALWAYS AS (IF(deleted = 0, 1, NULL)) VIRTUAL COMMENT '有效关联标记',
    PRIMARY KEY (id),
    UNIQUE KEY uk_category (period_id, category_id, active_flag),
    KEY idx_category (category_id, period_id, deleted)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_as_cs COMMENT='排产档案：周期适用款号分类';
-- deleted：0 正常，1 已删除。active_flag：1 有效，删除后为 NULL。

CREATE TABLE aps_period_row (
    id bigint(20) unsigned NOT NULL COMMENT '主键',
    period_id bigint(20) unsigned NOT NULL COMMENT '生产周期主键',
    workflow_row_id bigint(20) unsigned NOT NULL COMMENT '流程行主键',
    ready_days int unsigned DEFAULT NULL COMMENT '准备期天数',
    production_days int unsigned DEFAULT NULL COMMENT '生产期天数',
    warning_days int unsigned DEFAULT NULL COMMENT '预警期天数',
    target_capacity decimal(18,4) unsigned DEFAULT NULL COMMENT '目标产能',
    parallel_flag tinyint unsigned DEFAULT 1 COMMENT '子流程并行标志',
    deleted tinyint unsigned NOT NULL DEFAULT 0 COMMENT '逻辑删除',
    create_by bigint(20) unsigned NOT NULL DEFAULT 0 COMMENT '创建人',
    create_time datetime NOT NULL COMMENT '创建时间',
    update_by bigint(20) unsigned NOT NULL DEFAULT 0 COMMENT '更新人',
    update_time datetime DEFAULT NULL COMMENT '更新时间',
    active_flag tinyint unsigned GENERATED ALWAYS AS (IF(deleted = 0, 1, NULL)) VIRTUAL COMMENT '有效关联标记',
    PRIMARY KEY (id),
    UNIQUE KEY uk_row (period_id, workflow_row_id, active_flag),
    KEY idx_row (workflow_row_id, deleted)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_as_cs COMMENT='排产档案：周期节点参数';
-- deleted：0 正常，1 已删除。active_flag：1 有效，删除后为 NULL。
-- parallel_flag：0 串行，1 并行。子流程父行的准备期、生产期留空，按参与子节点计算。

CREATE TABLE aps_period_child (
    id bigint(20) unsigned NOT NULL COMMENT '主键',
    period_row_id bigint(20) unsigned NOT NULL COMMENT '周期行主键',
    workflow_child_id bigint(20) unsigned NOT NULL COMMENT '流程子节点行主键',
    selected_flag tinyint unsigned NOT NULL DEFAULT 1 COMMENT '参与计算标志',
    ready_days int unsigned DEFAULT 0 COMMENT '准备期天数',
    production_days int unsigned DEFAULT 0 COMMENT '生产期天数',
    warning_days int unsigned DEFAULT 0 COMMENT '预警期天数',
    deleted tinyint unsigned NOT NULL DEFAULT 0 COMMENT '逻辑删除',
    create_by bigint(20) unsigned NOT NULL DEFAULT 0 COMMENT '创建人',
    create_time datetime NOT NULL COMMENT '创建时间',
    update_by bigint(20) unsigned NOT NULL DEFAULT 0 COMMENT '更新人',
    update_time datetime DEFAULT NULL COMMENT '更新时间',
    active_flag tinyint unsigned GENERATED ALWAYS AS (IF(deleted = 0, 1, NULL)) VIRTUAL COMMENT '有效关联标记',
    PRIMARY KEY (id),
    UNIQUE KEY uk_child (period_row_id, workflow_child_id, active_flag),
    KEY idx_child (workflow_child_id, deleted)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_as_cs COMMENT='排产档案：周期子节点参数';
-- deleted：0 正常，1 已删除。active_flag：1 有效，删除后为 NULL。
-- selected_flag：0 不参与，1 参与。

-- 保留原有名称、日期和周期天数，不按名称绑定历史订单。周期反查沿用原索引的 kind、deleted 前缀。
ALTER TABLE trade_order
    ADD COLUMN period_id bigint(20) unsigned DEFAULT NULL COMMENT '生产周期主键' AFTER period_name;

ALTER TABLE trade_order_milestone
    ADD COLUMN node_id bigint(20) unsigned DEFAULT NULL COMMENT '生产节点主键' AFTER position_no,
    ADD COLUMN workflow_row_id bigint(20) unsigned DEFAULT NULL COMMENT '自动排入的流程行主键' AFTER node_name,
    ADD COLUMN manual_adjusted_flag tinyint unsigned NOT NULL DEFAULT 0 COMMENT '计划日期手调标志' AFTER planned_date,
    ADD COLUMN active_workflow_row_id bigint(20) unsigned GENERATED ALWAYS AS (IF(deleted = 0, workflow_row_id, NULL)) VIRTUAL COMMENT '有效自动来源' AFTER remark,
    ADD UNIQUE KEY uk_auto_row (order_id, active_workflow_row_id),
    ADD KEY idx_node (node_id, deleted),
    ADD KEY idx_workflow_row (workflow_row_id, deleted);
-- manual_adjusted_flag：0 未手调，1 已手调。历史或手工行的自动来源为 NULL，不参与来源判重；逻辑删除后 active_workflow_row_id 为 NULL 自动释放唯一约束。
