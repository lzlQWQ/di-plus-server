-- 排产档案测试环境合成演示数据（MySQL 8）。作者：lzl
-- 仅限本机隔离测试库执行（禁止用于生产或共享开发库）；依赖 V20261228.20 与基础演示脚本 demo.sql。
-- 专用保留号段：860728000007001 至 860728000007999；幂等标记：config_key = 'demo.aps.1228'。
-- 说明：
--   1. 合成 11 个生产节点（含通用、大货、样板、可空类型、子流程及各类取数条件与前导零上报编码）、
--      加工厂节点多对多关联、三类生产流程（大货含 2 条推算及 4 参与项、样板、仅用通用节点的面料生产）、
--      启用/禁用生产周期（匹配业务规则 −4, 0, 0, +3, +5 天数推算样例）。
--   2. 严格保留既有历史纯文本生产订单 DEMO-MO-BOM（不改写原字段与空来源里程碑），
--      另新增 1 张已绑定启用周期的草稿生产订单 DEMO-MO-APS（含自动未手调、自动已手调、纯手工三态里程碑）。
--   3. 不修改既有业务记录，不授予任何角色、个人或外部应用权限。

DROP PROCEDURE IF EXISTS demo_aps_1228;
DELIMITER $$
CREATE PROCEDURE demo_aps_1228(IN chosen_db VARCHAR(64))
aps_demo: BEGIN
    DECLARE base_id BIGINT UNSIGNED DEFAULT 860728000007000;
    DECLARE dev_user BIGINT UNSIGNED DEFAULT 860723000000030;
    DECLARE buy_user BIGINT UNSIGNED DEFAULT 860723000000031;
    DECLARE dev_dept BIGINT UNSIGNED DEFAULT 860723000000011;
    DECLARE buy_dept BIGINT UNSIGNED DEFAULT 860723000000012;
    DECLARE factory_a BIGINT UNSIGNED DEFAULT 860723000000611;
    DECLARE factory_b BIGINT UNSIGNED DEFAULT 860723000000612;
    DECLARE group_sew BIGINT UNSIGNED DEFAULT 860724000003001;
    DECLARE group_finish BIGINT UNSIGNED DEFAULT 860724000003002;
    DECLARE op_sew BIGINT UNSIGNED DEFAULT 860724000003010;
    DECLARE op_button BIGINT UNSIGNED DEFAULT 860724000003011;
    DECLARE os_outsource BIGINT UNSIGNED DEFAULT 860724000003016;
    DECLARE os_cut BIGINT UNSIGNED DEFAULT 860724000003017;
    DECLARE mat_fabric_cat BIGINT UNSIGNED DEFAULT 860723000000201;
    DECLARE mat_acc_cat BIGINT UNSIGNED DEFAULT 860723000000203;
    DECLARE prod_cat_coat BIGINT UNSIGNED DEFAULT 860723000000101;
    DECLARE prod_cat_pant BIGINT UNSIGNED DEFAULT 860723000000102;
    DECLARE demo_customer BIGINT UNSIGNED DEFAULT 860724000002030;
    DECLARE demo_style BIGINT UNSIGNED DEFAULT 860723000000303;
    DECLARE legacy_order BIGINT UNSIGNED DEFAULT 860724000002300;
    DECLARE stamp DATETIME DEFAULT CURRENT_TIMESTAMP;
    DECLARE EXIT HANDLER FOR SQLEXCEPTION
    BEGIN
        ROLLBACK;
        RESIGNAL;
    END;

    -- 1. 严格守卫：仅允许本机隔离测试库执行，拒绝生产/共享主库
    IF chosen_db IS NULL
       OR chosen_db IN ('di_plus', 'di_plus_prod', 'mysql', 'information_schema', 'performance_schema', 'sys')
       OR chosen_db NOT REGEXP '_(qa|test|demo|aps|dev)$'
       OR SUBSTRING_INDEX(USER(), '@', -1) NOT IN ('localhost', '127.0.0.1', '::1') THEN
        SIGNAL SQLSTATE '45000' SET MESSAGE_TEXT = 'demo-aps.sql is restricted to local isolated test databases (*_qa/*_test/*_demo/*_aps/*_dev)';
    END IF;

    -- 2. 校验排产表结构与订单扩展列均已升级就绪
    IF (
        SELECT COUNT(*) FROM information_schema.tables
        WHERE table_schema = chosen_db
          AND table_name IN (
              'aps_node', 'aps_node_ref', 'partner_factory_node',
              'aps_workflow', 'aps_workflow_row', 'aps_workflow_row_ref', 'aps_workflow_child',
              'aps_workflow_calc', 'aps_workflow_term',
              'aps_period', 'aps_period_category', 'aps_period_row', 'aps_period_child'
          )
    ) <> 13
    OR (
        SELECT COUNT(*) FROM information_schema.columns
        WHERE table_schema = chosen_db
          AND (
              (table_name = 'trade_order' AND column_name = 'period_id')
              OR (table_name = 'trade_order_milestone' AND column_name IN ('node_id', 'workflow_row_id', 'manual_adjusted_flag', 'active_workflow_row_id'))
          )
    ) <> 5 THEN
        SIGNAL SQLSTATE '45000' SET MESSAGE_TEXT = 'APS archive tables or trade_order extension columns are missing (apply V20261228.17 first)';
    END IF;

    -- 3. 幂等标记：已导入则直接跳过，保护手工修改
    IF EXISTS (SELECT 1 FROM config WHERE config_key = 'demo.aps.1228' AND deleted = 0) THEN
        SELECT 'skipped (demo.aps.1228 already applied)' AS status,
               (SELECT COUNT(*) FROM aps_node WHERE deleted = 0 AND id BETWEEN base_id + 1 AND base_id + 999) AS demo_nodes,
               (SELECT COUNT(*) FROM aps_workflow WHERE deleted = 0 AND id BETWEEN base_id + 1 AND base_id + 999) AS demo_workflows,
               (SELECT COUNT(*) FROM aps_period WHERE deleted = 0 AND id BETWEEN base_id + 1 AND base_id + 999) AS demo_periods;
        LEAVE aps_demo;
    END IF;

    START TRANSACTION;

    -- 4. 校验前置基础演示档案、字典与历史纯文本订单均齐全
    IF NOT EXISTS (SELECT 1 FROM config WHERE config_key = 'demo.execution.1224' AND deleted = 0)
       OR (
           SELECT COUNT(*) FROM `user`
           WHERE deleted = 0 AND disabled_flag = 1 AND administrator_flag = 0
             AND (id, username, department_id) IN ((dev_user, 'demo.archive.1', dev_dept), (buy_user, 'demo.archive.2', buy_dept))
       ) <> 2
       OR (
           SELECT COUNT(*) FROM partner_archive a
           JOIN partner_factory f ON f.id = a.id AND f.deleted = 0
           WHERE a.deleted = 0 AND a.status = 1
             AND (a.id, a.code) IN ((factory_a, 'DEMO-PF-01'), (factory_b, 'DEMO-PF-02'))
       ) <> 2
       OR (
           SELECT COUNT(*) FROM process_group
           WHERE deleted = 0 AND (id, code) IN ((group_sew, 'DEMO-PG-01'), (group_finish, 'DEMO-PG-02'))
       ) <> 2
       OR (
           SELECT COUNT(*) FROM process_operation
           WHERE deleted = 0 AND (id, code) IN ((op_sew, 'DEMO-OP-01'), (op_button, 'DEMO-OP-02'))
       ) <> 2
       OR (
           SELECT COUNT(*) FROM process_outsource
           WHERE deleted = 0 AND status = 1
             AND (id, code) IN ((os_outsource, 'DEMO-OS-01'), (os_cut, 'DEMO-OS-02'))
       ) <> 2
       OR (
           SELECT COUNT(*) FROM material_category
           WHERE deleted = 0 AND (id, code) IN ((mat_fabric_cat, 'DEMO-F1'), (mat_acc_cat, 'DEMO-A1'))
       ) <> 2
       OR (
           SELECT COUNT(*) FROM product_category
           WHERE deleted = 0 AND (id, code) IN ((prod_cat_coat, 'DEMO-C1'), (prod_cat_pant, 'DEMO-C2'))
       ) <> 2
       OR NOT EXISTS (SELECT 1 FROM customer_archive WHERE id = demo_customer AND deleted = 0)
       OR NOT EXISTS (SELECT 1 FROM product_item WHERE id = demo_style AND code = 'DEMO-KH-04' AND deleted = 0)
       OR NOT EXISTS (
           SELECT 1 FROM dict t JOIN dict_data d ON d.dict_id = t.id
           WHERE t.dict_code = 'order_report_node' AND t.deleted = 0 AND d.deleted = 0 AND d.data_value = '004'
       )
       OR NOT EXISTS (
           SELECT 1 FROM dict t JOIN dict_data d ON d.dict_id = t.id
           WHERE t.dict_code = 'sample_node' AND t.deleted = 0 AND d.deleted = 0 AND d.data_value = '1'
       )
       OR NOT EXISTS (
           SELECT 1 FROM dict t JOIN dict_data d ON d.dict_id = t.id
           WHERE t.dict_code = 'order_class' AND t.deleted = 0 AND d.deleted = 0 AND d.data_value = '服装'
       )
       OR NOT EXISTS (
           SELECT 1 FROM trade_order
           WHERE id = legacy_order AND order_no = 'DEMO-MO-BOM' AND deleted = 0 AND period_id IS NULL
       ) THEN
        SIGNAL SQLSTATE '45000' SET MESSAGE_TEXT = 'Prerequisite demo records, APS dictionaries or legacy order DEMO-MO-BOM are missing';
    END IF;

    -- 5. 校验专用保留号段无残留主键或同名冲突
    IF EXISTS (SELECT 1 FROM aps_node WHERE id BETWEEN base_id + 1 AND base_id + 999)
       OR EXISTS (SELECT 1 FROM aps_node_ref WHERE id BETWEEN base_id + 1 AND base_id + 999)
       OR EXISTS (SELECT 1 FROM partner_factory_node WHERE id BETWEEN base_id + 1 AND base_id + 999)
       OR EXISTS (SELECT 1 FROM aps_workflow WHERE id BETWEEN base_id + 1 AND base_id + 999)
       OR EXISTS (SELECT 1 FROM aps_workflow_row WHERE id BETWEEN base_id + 1 AND base_id + 999)
       OR EXISTS (SELECT 1 FROM aps_workflow_row_ref WHERE id BETWEEN base_id + 1 AND base_id + 999)
       OR EXISTS (SELECT 1 FROM aps_workflow_child WHERE id BETWEEN base_id + 1 AND base_id + 999)
       OR EXISTS (SELECT 1 FROM aps_workflow_calc WHERE id BETWEEN base_id + 1 AND base_id + 999)
       OR EXISTS (SELECT 1 FROM aps_workflow_term WHERE id BETWEEN base_id + 1 AND base_id + 999)
       OR EXISTS (SELECT 1 FROM aps_period WHERE id BETWEEN base_id + 1 AND base_id + 999)
       OR EXISTS (SELECT 1 FROM aps_period_category WHERE id BETWEEN base_id + 1 AND base_id + 999)
       OR EXISTS (SELECT 1 FROM aps_period_row WHERE id BETWEEN base_id + 1 AND base_id + 999)
       OR EXISTS (SELECT 1 FROM aps_period_child WHERE id BETWEEN base_id + 1 AND base_id + 999)
       OR EXISTS (SELECT 1 FROM trade_order WHERE id = base_id + 301 OR order_no = 'DEMO-MO-APS')
       OR EXISTS (SELECT 1 FROM trade_order_line WHERE id BETWEEN base_id + 1 AND base_id + 999)
       OR EXISTS (SELECT 1 FROM trade_order_milestone WHERE id BETWEEN base_id + 1 AND base_id + 999)
       OR EXISTS (SELECT 1 FROM config WHERE id = base_id + 999) THEN
        SIGNAL SQLSTATE '45000' SET MESSAGE_TEXT = 'Reserved ID range 860728000007001..999 or DEMO-MO-APS is already occupied';
    END IF;

    -- ============================================================
    -- 6. 生产节点（11 条）及多选取数条件（aps_node / aps_node_ref）
    -- ============================================================
    INSERT INTO aps_node (
        id, name, short_name, external_id, node_type, order_type, sort_order, remark,
        source_type, date_type, date_source, term_type, material_source, main_material_flag, close_need_qty_flag,
        process_group_type, process_group_id, send_type, external_process_id, process_id, process_match_type,
        online_flag, report_node_code, reach_rate, full_capacity_rate, previous_day_rate,
        finish_percent_type, qty_source, actual_rate_type, handover_qty_type,
        manual_finish_flag, order_closed_flag, merge_flag, by_finish_qty_flag, precise_time_flag, release_stock_type,
        department_id, version, deleted, create_by, create_time, update_by, update_time
    ) VALUES
        -- 1：通用节点（面料入库，关联面料分类 + 主料/前期物料；close_need_qty_flag 仅限 11/12 须为 NULL）
        (base_id + 1, 'DEMO · 面料齐料', '面齐', 1001, 3, NULL, 10, '通用面料齐料节点，大货与面料生产流程共用',
         13, 2, NULL, 1, 1, 1, NULL,
         NULL, NULL, NULL, NULL, NULL, NULL,
         0, NULL, 100.00, NULL, NULL,
         NULL, NULL, NULL, NULL,
         0, 0, 0, 0, 0, 1,
         dev_dept, 0, 0, dev_user, stamp, dev_user, stamp),
        -- 2：大货节点（裁单，带达成率；actual_rate_type 仅限 5/17 须为 NULL）
        (base_id + 2, 'DEMO · 裁剪上线', '裁剪', 1002, 1, 0, 20, '大货裁剪节点，按裁单最早日期取数',
         2, 1, NULL, NULL, NULL, NULL, NULL,
         NULL, NULL, NULL, NULL, NULL, NULL,
         0, NULL, 95.00, NULL, NULL,
         NULL, NULL, NULL, NULL,
         0, 0, 0, 0, 0, NULL,
         dev_dept, 0, 0, dev_user, stamp, dev_user, stamp),
        -- 3：大货主节点（产量录入单 3，关联工序组/生产工序/归属厂；与 online_flag 互斥置 0，qty_source/actual_rate_type 置 NULL）
        (base_id + 3, 'DEMO · 车缝生产', '车缝', 1003, 1, 0, 30, '大货核心车缝节点，按产量录入单取数',
         3, 2, NULL, NULL, NULL, NULL, NULL,
         2, group_sew, NULL, NULL, op_sew, 0,
         0, NULL, 98.00, 0.8000, 0.2000,
         0, NULL, NULL, NULL,
         0, 0, 1, 1, 0, NULL,
         dev_dept, 0, 0, dev_user, stamp, dev_user, stamp),
        -- 4：大货子流程父节点（node_type=7，不可作为子项）
        (base_id + 4, 'DEMO · 后整子流程', '后整', 1004, 7, 0, 40, '大货后整并行子流程容器节点',
         NULL, NULL, NULL, NULL, NULL, NULL, NULL,
         NULL, NULL, NULL, NULL, NULL, NULL,
         0, NULL, NULL, NULL, NULL,
         NULL, NULL, NULL, NULL,
         0, 0, 0, 0, 0, NULL,
         dev_dept, 0, 0, dev_user, stamp, dev_user, stamp),
        -- 5：大货节点（车间交接，关联发出厂/接收厂与交接点 2 外发工序）
        (base_id + 5, 'DEMO · 尾查整烫', '尾查', 1005, 1, 0, 50, '子流程子项一：车间交接取数样例',
         4, 2, NULL, NULL, NULL, NULL, NULL,
         NULL, NULL, 2, os_cut, NULL, NULL,
         0, NULL, 95.00, NULL, NULL,
         NULL, NULL, NULL, 1,
         0, 0, 0, 0, 0, NULL,
         dev_dept, 0, 0, dev_user, stamp, dev_user, stamp),
        -- 6：大货节点（订单进度上报，保留前导零编码 '004'）
        (base_id + 6, 'DEMO · 成品包装', '包装', 1006, 2, 0, 60, '子流程子项二：验证 order_report_node 前导零编码 004',
         19, 2, NULL, NULL, NULL, NULL, NULL,
         NULL, NULL, NULL, NULL, NULL, NULL,
         0, '004', NULL, NULL, NULL,
         NULL, NULL, NULL, NULL,
         1, 0, 0, 0, 0, NULL,
         dev_dept, 0, 0, dev_user, stamp, dev_user, stamp),
        -- 7：通用最末节点（生产订单交货日期）
        (base_id + 7, 'DEMO · 交货', '交货', 1007, 2, NULL, 70, '通用交货节点，生产订单日期来源=交货',
         23, 2, 2, NULL, NULL, NULL, NULL,
         NULL, NULL, NULL, NULL, NULL, NULL,
         0, NULL, NULL, NULL, NULL,
         NULL, NULL, NULL, NULL,
         0, 1, 0, 0, 0, NULL,
         dev_dept, 0, 0, dev_user, stamp, dev_user, stamp),
        -- 8：样板节点（样板上报，关联 sample_node='1' 打版）
        (base_id + 8, 'DEMO · 样板打版', '打版', 1008, 1, 1, 80, '样板流程主节点，复用 sample_node 字典项 1',
         20, 2, NULL, NULL, NULL, NULL, NULL,
         NULL, NULL, NULL, NULL, NULL, NULL,
         0, '1', NULL, NULL, NULL,
         NULL, NULL, NULL, NULL,
         0, 0, 0, 0, 0, NULL,
         dev_dept, 0, 0, dev_user, stamp, dev_user, stamp),
        -- 9：通用节点（可空 node_type=NULL 且带负值 external_id 边界）
        (base_id + 9, 'DEMO · 样板核对', '核对', -101, NULL, NULL, 90, '验证 node_type 可空与 external_id 负值整数语义',
         23, 2, 5, NULL, NULL, NULL, NULL,
         NULL, NULL, NULL, NULL, NULL, NULL,
         0, NULL, NULL, NULL, NULL,
         NULL, NULL, NULL, NULL,
         0, 0, 0, 0, 1, NULL,
         buy_dept, 0, 0, buy_user, stamp, buy_user, stamp),
        -- 10：大货辅料节点（辅料入库 14，关联辅料分类；close_need_qty_flag 仅限 11/12 须为 NULL）
        (base_id + 10, 'DEMO · 辅料齐料', '辅齐', 1010, 5, 0, 100, '采购部建档，验证多部门数据范围与辅料分类关联',
         14, 2, NULL, 2, 1, 0, NULL,
         NULL, NULL, NULL, NULL, NULL, NULL,
         0, NULL, 100.00, NULL, NULL,
         NULL, NULL, NULL, NULL,
         0, 0, 0, 0, 0, 2,
         buy_dept, 0, 0, buy_user, stamp, buy_user, stamp),
        -- 11：大货工艺路线节点（工艺路线 40，多选加工工序 + 合法数量来源 qty_source=0）
        (base_id + 11, 'DEMO · 外协锁眼', '锁眼', 1011, 1, 0, 110, '工艺路线取数样例，关联多选外发加工工序',
         40, 2, NULL, NULL, NULL, NULL, NULL,
         NULL, NULL, NULL, NULL, NULL, NULL,
         0, NULL, NULL, NULL, NULL,
         NULL, 0, NULL, NULL,
         0, 0, 0, 0, 0, NULL,
         buy_dept, 0, 0, buy_user, stamp, buy_user, stamp);

    INSERT INTO aps_node_ref (id, node_id, ref_type, ref_id, deleted, create_by, create_time, update_by, update_time) VALUES
        -- 面料齐料 -> 面料分类 DEMO-F1
        (base_id + 21, base_id + 1, 4, mat_fabric_cat, 0, dev_user, stamp, dev_user, stamp),
        -- 车缝生产 -> 归属厂 DEMO-PF-01
        (base_id + 22, base_id + 3, 3, factory_a, 0, dev_user, stamp, dev_user, stamp),
        -- 尾查整烫 -> 发出厂 DEMO-PF-01、接收厂 DEMO-PF-02
        (base_id + 23, base_id + 5, 1, factory_a, 0, dev_user, stamp, dev_user, stamp),
        (base_id + 24, base_id + 5, 2, factory_b, 0, dev_user, stamp, dev_user, stamp),
        -- 辅料齐料 -> 辅料分类 DEMO-A1
        (base_id + 25, base_id + 10, 5, mat_acc_cat, 0, buy_user, stamp, buy_user, stamp),
        -- 外协锁眼 -> 工艺路线多选外发工序 DEMO-OS-01 / DEMO-OS-02
        (base_id + 26, base_id + 11, 6, os_outsource, 0, buy_user, stamp, buy_user, stamp),
        (base_id + 27, base_id + 11, 6, os_cut, 0, buy_user, stamp, buy_user, stamp);

    -- ============================================================
    -- 7. 加工厂可承接生产节点多对多关联（partner_factory_node）
    -- ============================================================
    INSERT INTO partner_factory_node (id, factory_id, node_id, deleted, create_by, create_time, update_by, update_time) VALUES
        (base_id + 251, factory_a, base_id + 2, 0, dev_user, stamp, dev_user, stamp),
        (base_id + 252, factory_a, base_id + 3, 0, dev_user, stamp, dev_user, stamp),
        (base_id + 253, factory_b, base_id + 3, 0, dev_user, stamp, dev_user, stamp),
        (base_id + 254, factory_b, base_id + 5, 0, dev_user, stamp, dev_user, stamp);

    -- ============================================================
    -- 8. 三类生产流程（大货=0、样板=1、面料生产=2）及行链、子流程、推算项
    --    reverse_date_type：0 出厂日，1 交货日；report_type：1 按节点顺序，2 不限顺序；
    --    forward_date_type：1 开单日，2 预计上线日，3 审核时间；delay_day_type：1 最新日期，2 最早日期。
    -- ============================================================
    INSERT INTO aps_workflow (
        id, name, order_type, reverse_date_type, start_date_calc, order_class, bill_tag,
        report_type, forward_date_type, delay_day_type,
        department_id, version, deleted, create_by, create_time, update_by, update_time
    ) VALUES
        (base_id + 101, 'DEMO · 大货标准流程', 0, 1, 0, '服装', 0, 1, 1, 1,
         dev_dept, 0, 0, dev_user, stamp, dev_user, stamp),
        (base_id + 102, 'DEMO · 样板开发流程', 1, 1, 0, '服装', 0, 2, 3, 1,
         dev_dept, 0, 0, dev_user, stamp, dev_user, stamp),
        (base_id + 103, 'DEMO · 面料生产流程', 2, 0, 0, '服装', 1, 1, 1, 2,
         buy_dept, 0, 0, buy_user, stamp, buy_user, stamp);

    -- 8a. 大货标准流程 5 行（schedule_type：1 主排产，2 次要排产，3 不排产）
    --     严格遵守：主行 previous_row_id/next_row_id 均空；非主行前后互斥（主行前只设 next，主行后只设 previous）；
    --     control_row_id 不与自身及前后节点重复且全局无环（114 以 112 裁剪上线为前置控制节点）。
    INSERT INTO aps_workflow_row (
        id, workflow_id, node_id, schedule_type, previous_row_id, next_row_id, sort_order, control_row_id, end_flag,
        deleted, create_by, create_time, update_by, update_time
    ) VALUES
        (base_id + 111, base_id + 101, base_id + 1, 2, NULL,          base_id + 112, 1, NULL,          0, 0, dev_user, stamp, dev_user, stamp),
        (base_id + 112, base_id + 101, base_id + 2, 2, NULL,          base_id + 113, 2, NULL,          0, 0, dev_user, stamp, dev_user, stamp),
        (base_id + 113, base_id + 101, base_id + 3, 1, NULL,          NULL,          3, NULL,          0, 0, dev_user, stamp, dev_user, stamp),
        (base_id + 114, base_id + 101, base_id + 4, 2, base_id + 113, NULL,          4, base_id + 112, 0, 0, dev_user, stamp, dev_user, stamp),
        (base_id + 115, base_id + 101, base_id + 7, 3, base_id + 114, NULL,          5, NULL,          1, 0, dev_user, stamp, dev_user, stamp),
        -- 8b. 样板开发流程 3 行（样板打版[主] -> 样板核对 -> 交货[最末]）
        (base_id + 116, base_id + 102, base_id + 8, 1, NULL,          NULL,          1, NULL,          0, 0, dev_user, stamp, dev_user, stamp),
        (base_id + 117, base_id + 102, base_id + 9, 2, base_id + 116, NULL,          2, NULL,          0, 0, dev_user, stamp, dev_user, stamp),
        (base_id + 118, base_id + 102, base_id + 7, 3, base_id + 117, NULL,          3, NULL,          1, 0, dev_user, stamp, dev_user, stamp),
        -- 8c. 面料生产流程 2 行（严格仅选用 order_type IS NULL 的通用节点：面料齐料[主] -> 交货[最末]）
        (base_id + 119, base_id + 103, base_id + 1, 1, NULL,          NULL,          1, NULL,          0, 0, buy_user, stamp, buy_user, stamp),
        (base_id + 120, base_id + 103, base_id + 7, 3, base_id + 119, NULL,          2, NULL,          1, 0, buy_user, stamp, buy_user, stamp);

    -- 流程行多选条件：车缝行关联工序组 DEMO-PG-01 及部门开发部，后整行关联尾查工序组 DEMO-PG-02
    INSERT INTO aps_workflow_row_ref (id, workflow_row_id, ref_type, ref_id, deleted, create_by, create_time, update_by, update_time) VALUES
        (base_id + 125, base_id + 113, 1, group_sew,    0, dev_user, stamp, dev_user, stamp),
        (base_id + 126, base_id + 113, 2, dev_dept,     0, dev_user, stamp, dev_user, stamp),
        (base_id + 127, base_id + 114, 1, group_finish, 0, dev_user, stamp, dev_user, stamp);

    -- 子流程节点子项（schedule_type：2 次要排产，3 不排产；后整子流程包含尾查整烫、成品包装）
    INSERT INTO aps_workflow_child (id, workflow_row_id, node_id, schedule_type, sort_order, deleted, create_by, create_time, update_by, update_time) VALUES
        (base_id + 121, base_id + 114, base_id + 5, 2, 1, 0, dev_user, stamp, dev_user, stamp),
        (base_id + 122, base_id + 114, base_id + 6, 3, 2, 0, dev_user, stamp, dev_user, stamp);

    -- 大货流程推算目标及参与项（同时覆盖 start_type=1 向后累加与 start_type=3 倒排基准向前扣减）
    INSERT INTO aps_workflow_calc (id, workflow_id, start_type, start_row_id, target_row_id, deleted, create_by, create_time, update_by, update_time) VALUES
        (base_id + 131, base_id + 101, 1, base_id + 113, base_id + 115, 0, dev_user, stamp, dev_user, stamp),
        (base_id + 132, base_id + 101, 3, NULL,          base_id + 113, 0, dev_user, stamp, dev_user, stamp);

    INSERT INTO aps_workflow_term (id, calc_id, workflow_row_id, `mode`, deleted, create_by, create_time, update_by, update_time) VALUES
        -- 从车缝主行起向后累加后整与交货（mode=1 加周期）
        (base_id + 141, base_id + 131, base_id + 114, 1, 0, dev_user, stamp, dev_user, stamp),
        (base_id + 142, base_id + 131, base_id + 115, 1, 0, dev_user, stamp, dev_user, stamp),
        -- 从倒排基准逆序推算车缝主行：减去目标之后的后整与交货（mode=2 减周期）
        (base_id + 143, base_id + 132, base_id + 114, 2, 0, dev_user, stamp, dev_user, stamp),
        (base_id + 144, base_id + 132, base_id + 115, 2, 0, dev_user, stamp, dev_user, stamp);

    -- ============================================================
    -- 9. 启用与禁用生产周期（aps_period / category / row / child）
    -- ============================================================
    INSERT INTO aps_period (
        id, name, workflow_id, flexible_days, fabric_warning_days, accessory_warning_days,
        expiry_lead_days, disabled_flag, department_id, version, deleted, create_by, create_time, update_by, update_time
    ) VALUES
        -- 启用周期：开发部维护，关联外套/长裤款号分类，供生产订单选方案与预览
        (base_id + 201, 'DEMO · 大货标准周期', base_id + 101, 2, 5, 3, 1, 0, dev_dept, 0, 0, dev_user, stamp, dev_user, stamp),
        -- 禁用周期：采购部维护，验证停用方案不出现在生产订单候选列表
        (base_id + 202, 'DEMO · 大货停用周期', base_id + 101, 0, 3, 2, 1, 1, buy_dept, 0, 0, buy_user, stamp, buy_user, stamp);

    INSERT INTO aps_period_category (id, period_id, category_id, deleted, create_by, create_time, update_by, update_time) VALUES
        (base_id + 205, base_id + 201, prod_cat_coat, 0, dev_user, stamp, dev_user, stamp),
        (base_id + 206, base_id + 201, prod_cat_pant, 0, dev_user, stamp, dev_user, stamp),
        (base_id + 207, base_id + 202, prod_cat_coat, 0, buy_user, stamp, buy_user, stamp);

    -- 启用周期 5 行参数（对齐业务规则算例）：
    --   113(主)=0；紧邻主行前驱 112(裁剪:准备1+生产3=4)=0；111(面料齐料)=0-(1+3)=-4；
    --   114(后整并行最大3)=0+3=+3；115(交货:生产2)=+3+2=+5；相差天数依次为 -4、0、0、+3、+5。
    INSERT INTO aps_period_row (
        id, period_id, workflow_row_id, ready_days, production_days, warning_days, target_capacity, parallel_flag,
        deleted, create_by, create_time, update_by, update_time
    ) VALUES
        (base_id + 211, base_id + 201, base_id + 111, 1,    1,    2, NULL,     1, 0, dev_user, stamp, dev_user, stamp),
        (base_id + 212, base_id + 201, base_id + 112, 1,    3,    1, NULL,     1, 0, dev_user, stamp, dev_user, stamp),
        (base_id + 213, base_id + 201, base_id + 113, 2,    5,    2, 120.0000, 1, 0, dev_user, stamp, dev_user, stamp),
        -- 子流程行（node_type=7）：ready_days/production_days 为 NULL，按 parallel_flag=1 取选中子项最大值 3 天
        (base_id + 214, base_id + 201, base_id + 114, NULL, NULL, 1, NULL,     1, 0, dev_user, stamp, dev_user, stamp),
        (base_id + 215, base_id + 201, base_id + 115, 0,    2,    1, NULL,     1, 0, dev_user, stamp, dev_user, stamp),
        -- 禁用周期 5 行参数（串行子流程对比：parallel_flag=0 取选中子项之和 5；相差天数依次为 -3、0、0、+5、+7）
        (base_id + 231, base_id + 202, base_id + 111, 2,    2,    2, NULL,     1, 0, buy_user, stamp, buy_user, stamp),
        (base_id + 232, base_id + 202, base_id + 112, 1,    2,    1, NULL,     1, 0, buy_user, stamp, buy_user, stamp),
        (base_id + 233, base_id + 202, base_id + 113, 2,    6,    2, 100.0000, 1, 0, buy_user, stamp, buy_user, stamp),
        (base_id + 234, base_id + 202, base_id + 114, NULL, NULL, 1, NULL,     0, 0, buy_user, stamp, buy_user, stamp),
        (base_id + 235, base_id + 202, base_id + 115, 0,    2,    1, NULL,     1, 0, buy_user, stamp, buy_user, stamp);

    INSERT INTO aps_period_child (
        id, period_row_id, workflow_child_id, selected_flag, ready_days, production_days, warning_days,
        deleted, create_by, create_time, update_by, update_time
    ) VALUES
        -- 启用周期并行子项：尾查整烫 1+2=3 天，成品包装 1+1=2 天，并行汇总 3 天
        (base_id + 221, base_id + 214, base_id + 121, 1, 1, 2, 1, 0, dev_user, stamp, dev_user, stamp),
        (base_id + 222, base_id + 214, base_id + 122, 1, 1, 1, 1, 0, dev_user, stamp, dev_user, stamp),
        -- 禁用周期串行子项：尾查整烫 1+2=3 天，成品包装 1+1=2 天，串行汇总 5 天
        (base_id + 241, base_id + 234, base_id + 121, 1, 1, 2, 1, 0, buy_user, stamp, buy_user, stamp),
        (base_id + 242, base_id + 234, base_id + 122, 1, 1, 1, 1, 0, buy_user, stamp, buy_user, stamp);

    -- ============================================================
    -- 10. 绑定启用周期的演示生产订单 DEMO-MO-APS（历史 DEMO-MO-BOM 保持原样不改写）
    -- ============================================================
    INSERT INTO trade_order (
        id, kind, department_id, order_date, delivery_date, party_id, party_name, order_no, status,
        total_qty, total_amount, local_amount, external_no, create_by, create_time, update_by, update_time,
        remark, season, year_name, order_class, order_type, size_unit,
        period_id, period_name, cycle_days, planned_offline_date, ex_factory_date
    ) VALUES (
        base_id + 301, 'PRODUCTION_ORDER', dev_dept, CURRENT_DATE, CURRENT_DATE + INTERVAL 25 DAY,
        demo_customer, 'DEMO · 春山服饰', 'DEMO-MO-APS', 'DRAFT',
        100, 12500, 12500, 'DEMO-APS-01', dev_user, stamp, dev_user, stamp,
        '绑定排产周期方案与三态里程碑样例（自动、手调保护、纯手工）', '秋', '2026', '服装', '订单', 'cm',
        base_id + 201, 'DEMO · 大货标准周期', 18, CURRENT_DATE + INTERVAL 20 DAY, CURRENT_DATE + INTERVAL 23 DAY
    );

    INSERT INTO trade_order_line (
        id, order_id, position_no, item_id, item_code, item_name, po, color, color_code, size_name,
        quantity, price, amount, unit_name, due_date, create_by, create_time, update_by, update_time
    ) VALUES (
        base_id + 311, base_id + 301, 1, demo_style, 'DEMO-KH-04', '短款猎装夹克', '淘宝', '焦糖', '01', 'M',
        100, 125, 12500, '件', CURRENT_DATE + INTERVAL 25 DAY, dev_user, stamp, dev_user, stamp
    );

    INSERT INTO trade_order_milestone (
        id, order_id, position_no, node_name, node_id, workflow_row_id, manual_adjusted_flag,
        planned_date, actual_date, remark, create_by, create_time, update_by, update_time
    ) VALUES
        -- 自动排入、未手工调整（重排时可自动刷新）
        (base_id + 321, base_id + 301, 1, 'DEMO · 面料齐料', base_id + 1, base_id + 111, 0,
         CURRENT_DATE + INTERVAL 5 DAY, NULL, '自动排入未手调', dev_user, stamp, dev_user, stamp),
        -- 自动排入、已手工调整（重排时按保护策略提示并保留手调日期）
        (base_id + 322, base_id + 301, 2, 'DEMO · 车缝生产', base_id + 3, base_id + 113, 1,
         CURRENT_DATE + INTERVAL 14 DAY, NULL, '已手工调整计划日', dev_user, stamp, dev_user, stamp),
        -- 纯手工补录（node_id/workflow_row_id 为空，重排时不丢失）
        (base_id + 323, base_id + 301, 3, 'DEMO · 客户验货（手工）', NULL, NULL, 0,
         CURRENT_DATE + INTERVAL 22 DAY, NULL, '纯手工里程碑样例', dev_user, stamp, dev_user, stamp);

    -- 11. 写入排产演示幂等标记
    INSERT INTO config (id, config_name, config_key, config_value, remark, create_by, create_time, update_by, update_time)
    VALUES (base_id + 999, 'DEMO · 排产档案样本版本', 'demo.aps.1228', '20261228.20', '仅识别测试环境排产演示样本', dev_user, stamp, dev_user, stamp);

    COMMIT;

    SELECT 'applied' AS status,
           (SELECT COUNT(*) FROM aps_node WHERE deleted = 0 AND id BETWEEN base_id + 1 AND base_id + 999) AS demo_nodes,
           (SELECT COUNT(*) FROM partner_factory_node WHERE deleted = 0 AND id BETWEEN base_id + 1 AND base_id + 999) AS demo_factory_nodes,
           (SELECT COUNT(*) FROM aps_workflow WHERE deleted = 0 AND id BETWEEN base_id + 1 AND base_id + 999) AS demo_workflows,
           (SELECT COUNT(*) FROM aps_period WHERE deleted = 0 AND id BETWEEN base_id + 1 AND base_id + 999) AS demo_periods,
           (SELECT COUNT(*) FROM trade_order WHERE deleted = 0 AND id = base_id + 301 AND period_id = base_id + 201) AS demo_bound_orders,
           (SELECT COUNT(*) FROM trade_order WHERE deleted = 0 AND id = legacy_order AND period_id IS NULL) AS legacy_order_preserved;
END$$
DELIMITER ;

CALL demo_aps_1228(DATABASE());
DROP PROCEDURE demo_aps_1228;
