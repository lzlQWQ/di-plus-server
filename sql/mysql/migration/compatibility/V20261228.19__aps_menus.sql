-- 排产档案菜单、操作点与初始页面布局增量（MySQL 8）。作者：lzl
-- 前置版本：V20261228.18（并依赖 ARCHIVE_ROOT、PARTNER_FACTORY、PRODUCTION_ORDER 菜单及 support_page_design 表）。
-- 说明：
--   1. 在现有「档案管理（ARCHIVE_ROOT）」下新增「排产档案（ARCHIVE_APS_ROOT）」分组及 3 个页面：
--      APS_NODE（生产节点，6 业务 + 8 设计/Webhook）、APS_WORKFLOW（生产流程，17 业务 + 9 设计/Webhook）、
--      APS_PERIOD（生产周期，10 业务 + 9 设计/Webhook）。
--   2. 在现有「生产订单（PRODUCTION_ORDER）」下补齐 2 项联动操作点：
--      order:productionorder:apsSelect（选择排产方案）、order:productionorder:milestonePreview（按交期排节点）。
--      「加工厂档案（PARTNER_FACTORY）」已有 query/detail/create/update/export，本脚本只核验存在性，不重复登记。
--   3. 为 apsNode、apsWorkflow、apsPeriod 初始化空布局到 support_page_design，本脚本不写入任何角色或个人授权表。
--   4. 停写菜单与布局并备份后在同一数据库连接中完整执行，遇错即停并回滚，禁止重放。

START TRANSACTION;

SET @archive_root = (
    SELECT id FROM menu
    WHERE menu_no = 'ARCHIVE_ROOT' AND menu_type = 1 AND deleted = 0 AND disabled_flag = 0
);
SET @partner_factory_page = (
    SELECT id FROM menu
    WHERE menu_no = 'PARTNER_FACTORY' AND menu_type = 2 AND deleted = 0
);
SET @production_order_page = (
    SELECT id FROM menu
    WHERE menu_no = 'PRODUCTION_ORDER' AND menu_type = 2 AND deleted = 0
);

-- menu 表无业务键唯一索引。上级缺失/重复或新菜单、路由、组件、权限键任一冲突时不分配主键，首条插入即报错回滚。
SET @menu_id = (
    SELECT COALESCE(MAX(id), 0) FROM menu
    HAVING @archive_root IS NOT NULL
       AND @partner_factory_page IS NOT NULL
       AND @production_order_page IS NOT NULL
       AND COUNT(CASE WHEN menu_no = 'ARCHIVE_ROOT' AND menu_type = 1 AND deleted = 0 AND disabled_flag = 0 THEN 1 END) = 1
       AND COUNT(CASE WHEN menu_no = 'PARTNER_FACTORY' AND menu_type = 2 AND deleted = 0 THEN 1 END) = 1
       AND COUNT(CASE WHEN menu_no = 'PRODUCTION_ORDER' AND menu_type = 2 AND deleted = 0 THEN 1 END) = 1
       AND COUNT(CASE
           WHEN menu_no IN ('ARCHIVE_APS_ROOT', 'APS_NODE', 'APS_WORKFLOW', 'APS_PERIOD')
             OR path IN ('/business/archive/aps', '/business/aps/node/list', '/business/aps/workflow/list', '/business/aps/period/list')
             OR component IN ('/business/aps/node/list.vue', '/business/aps/workflow/list.vue', '/business/aps/period/list.vue')
             OR api_perms IN ('order:productionorder:apsSelect', 'order:productionorder:milestonePreview')
             OR web_perms IN ('order:productionorder:apsSelect', 'order:productionorder:milestonePreview')
             OR api_perms REGEXP '^(aps:(node|workflow|period)|design:(apsNode|apsWorkflow|apsPeriod)):'
             OR web_perms REGEXP '^(aps:(node|workflow|period)|design:(apsNode|apsWorkflow|apsPeriod)):'
           THEN 1 END) = 0
);

-- 二级目录：排产档案（挂于 ARCHIVE_ROOT 下，位于工序档案 60 与往来单位 70 之间）
SET @menu_id = @menu_id + 1;
SET @aps_root = @menu_id;
INSERT INTO menu (id, menu_no, menu_name, menu_type, parent_id, sort, path, component, icon, perms_type, create_by, update_by)
VALUES (@aps_root, 'ARCHIVE_APS_ROOT', '排产档案', 1, @archive_root, 65, '/business/archive/aps', NULL, 'ScheduleOutlined', 1, 1, 1);

-- ============================================================
-- 页面 1：生产节点（APS_NODE，6 项业务操作 + 8 项设计与 Webhook，无明细动态列）
-- ============================================================
SET @menu_id = @menu_id + 1;
SET @aps_page = @menu_id;
INSERT INTO menu (id, menu_no, menu_name, menu_type, parent_id, sort, path, component, icon, perms_type, create_by, update_by)
VALUES (@aps_page, 'APS_NODE', '生产节点', 2, @aps_root, 10, '/business/aps/node/list', '/business/aps/node/list.vue', 'NodeIndexOutlined', 1, 1, 1);

SET @menu_id = @menu_id + 1;
INSERT INTO menu (id, menu_no, menu_name, menu_type, parent_id, sort, api_perms, web_perms, context_menu_id, perms_type, create_by, update_by)
VALUES (@menu_id, '', '查询', 3, @aps_page, 1, 'aps:node:query', 'aps:node:query', @aps_page, 1, 1, 1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu (id, menu_no, menu_name, menu_type, parent_id, sort, api_perms, web_perms, context_menu_id, perms_type, create_by, update_by)
VALUES (@menu_id, '', '新建', 3, @aps_page, 2, 'aps:node:add', 'aps:node:add', @aps_page, 1, 1, 1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu (id, menu_no, menu_name, menu_type, parent_id, sort, api_perms, web_perms, context_menu_id, perms_type, create_by, update_by)
VALUES (@menu_id, '', '编辑', 3, @aps_page, 3, 'aps:node:update', 'aps:node:update', @aps_page, 1, 1, 1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu (id, menu_no, menu_name, menu_type, parent_id, sort, api_perms, web_perms, context_menu_id, perms_type, create_by, update_by)
VALUES (@menu_id, '', '删除', 3, @aps_page, 4, 'aps:node:delete', 'aps:node:delete', @aps_page, 1, 1, 1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu (id, menu_no, menu_name, menu_type, parent_id, sort, api_perms, web_perms, context_menu_id, perms_type, create_by, update_by)
VALUES (@menu_id, '', '排序', 3, @aps_page, 5, 'aps:node:sort', 'aps:node:sort', @aps_page, 1, 1, 1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu (id, menu_no, menu_name, menu_type, parent_id, sort, api_perms, web_perms, context_menu_id, perms_type, create_by, update_by)
VALUES (@menu_id, '', '导出', 3, @aps_page, 6, 'aps:node:export', 'aps:node:export', @aps_page, 1, 1, 1);

SET @menu_id = @menu_id + 1;
INSERT INTO menu (id, menu_no, menu_name, menu_type, parent_id, sort, api_perms, web_perms, context_menu_id, perms_type, create_by, update_by)
VALUES (@menu_id, '', '编辑页面', 3, @aps_page, 200, 'design:apsNode:edit', 'design:apsNode:edit', @aps_page, 1, 1, 1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu (id, menu_no, menu_name, menu_type, parent_id, sort, api_perms, web_perms, context_menu_id, perms_type, create_by, update_by)
VALUES (@menu_id, '', '字段管理', 3, @aps_page, 201, 'design:apsNode:fields', 'design:apsNode:fields', @aps_page, 1, 1, 1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu (id, menu_no, menu_name, menu_type, parent_id, sort, api_perms, web_perms, context_menu_id, perms_type, create_by, update_by)
VALUES (@menu_id, '', '布局管理', 3, @aps_page, 202, 'design:apsNode:layout', 'design:apsNode:layout', @aps_page, 1, 1, 1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu (id, menu_no, menu_name, menu_type, parent_id, sort, api_perms, web_perms, context_menu_id, perms_type, create_by, update_by)
VALUES (@menu_id, '', '必填管理', 3, @aps_page, 203, 'design:apsNode:required', 'design:apsNode:required', @aps_page, 1, 1, 1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu (id, menu_no, menu_name, menu_type, parent_id, sort, api_perms, web_perms, context_menu_id, perms_type, create_by, update_by)
VALUES (@menu_id, '', '按钮管理', 3, @aps_page, 204, 'design:apsNode:buttons', 'design:apsNode:buttons', @aps_page, 1, 1, 1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu (id, menu_no, menu_name, menu_type, parent_id, sort, api_perms, web_perms, context_menu_id, perms_type, create_by, update_by)
VALUES (@menu_id, '', '删除动态字段', 3, @aps_page, 206, 'design:apsNode:remove', 'design:apsNode:remove', @aps_page, 1, 1, 1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu (id, menu_no, menu_name, menu_type, parent_id, sort, api_perms, web_perms, context_menu_id, perms_type, create_by, update_by)
VALUES (@menu_id, '', '发布页面', 3, @aps_page, 207, 'design:apsNode:publish', 'design:apsNode:publish', @aps_page, 1, 1, 1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu (id, menu_no, menu_name, menu_type, parent_id, sort, api_perms, web_perms, context_menu_id, perms_type, create_by, update_by)
VALUES (@menu_id, '', '调用 Webhook', 3, @aps_page, 208, 'design:apsNode:webhook', 'design:apsNode:webhook', @aps_page, 1, 1, 1);

-- ============================================================
-- 页面 2：生产流程（APS_WORKFLOW，17 项业务操作 + 9 项设计与 Webhook，含明细列管理与明细工作簿导入）
-- ============================================================
SET @menu_id = @menu_id + 1;
SET @aps_page = @menu_id;
INSERT INTO menu (id, menu_no, menu_name, menu_type, parent_id, sort, path, component, icon, perms_type, create_by, update_by)
VALUES (@aps_page, 'APS_WORKFLOW', '生产流程', 2, @aps_root, 20, '/business/aps/workflow/list', '/business/aps/workflow/list.vue', 'ApartmentOutlined', 1, 1, 1);

SET @menu_id = @menu_id + 1;
INSERT INTO menu (id, menu_no, menu_name, menu_type, parent_id, sort, api_perms, web_perms, context_menu_id, perms_type, create_by, update_by)
VALUES (@menu_id, '', '查询', 3, @aps_page, 1, 'aps:workflow:query', 'aps:workflow:query', @aps_page, 1, 1, 1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu (id, menu_no, menu_name, menu_type, parent_id, sort, api_perms, web_perms, context_menu_id, perms_type, create_by, update_by)
VALUES (@menu_id, '', '新建', 3, @aps_page, 2, 'aps:workflow:add', 'aps:workflow:add', @aps_page, 1, 1, 1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu (id, menu_no, menu_name, menu_type, parent_id, sort, api_perms, web_perms, context_menu_id, perms_type, create_by, update_by)
VALUES (@menu_id, '', '编辑', 3, @aps_page, 3, 'aps:workflow:update', 'aps:workflow:update', @aps_page, 1, 1, 1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu (id, menu_no, menu_name, menu_type, parent_id, sort, api_perms, web_perms, context_menu_id, perms_type, create_by, update_by)
VALUES (@menu_id, '', '删除', 3, @aps_page, 4, 'aps:workflow:delete', 'aps:workflow:delete', @aps_page, 1, 1, 1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu (id, menu_no, menu_name, menu_type, parent_id, sort, api_perms, web_perms, context_menu_id, perms_type, create_by, update_by)
VALUES (@menu_id, '', '导出', 3, @aps_page, 5, 'aps:workflow:export', 'aps:workflow:export', @aps_page, 1, 1, 1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu (id, menu_no, menu_name, menu_type, parent_id, sort, api_perms, web_perms, context_menu_id, perms_type, create_by, update_by)
VALUES (@menu_id, '', '流程节点新增', 3, @aps_page, 6, 'aps:workflow:rowAdd', 'aps:workflow:rowAdd', @aps_page, 1, 1, 1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu (id, menu_no, menu_name, menu_type, parent_id, sort, api_perms, web_perms, context_menu_id, perms_type, create_by, update_by)
VALUES (@menu_id, '', '流程节点编辑', 3, @aps_page, 7, 'aps:workflow:rowUpdate', 'aps:workflow:rowUpdate', @aps_page, 1, 1, 1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu (id, menu_no, menu_name, menu_type, parent_id, sort, api_perms, web_perms, context_menu_id, perms_type, create_by, update_by)
VALUES (@menu_id, '', '流程节点删除', 3, @aps_page, 8, 'aps:workflow:rowDelete', 'aps:workflow:rowDelete', @aps_page, 1, 1, 1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu (id, menu_no, menu_name, menu_type, parent_id, sort, api_perms, web_perms, context_menu_id, perms_type, create_by, update_by)
VALUES (@menu_id, '', '流程节点排序', 3, @aps_page, 9, 'aps:workflow:rowSort', 'aps:workflow:rowSort', @aps_page, 1, 1, 1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu (id, menu_no, menu_name, menu_type, parent_id, sort, api_perms, web_perms, context_menu_id, perms_type, create_by, update_by)
VALUES (@menu_id, '', '子流程节点新增', 3, @aps_page, 10, 'aps:workflow:childAdd', 'aps:workflow:childAdd', @aps_page, 1, 1, 1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu (id, menu_no, menu_name, menu_type, parent_id, sort, api_perms, web_perms, context_menu_id, perms_type, create_by, update_by)
VALUES (@menu_id, '', '子流程节点编辑', 3, @aps_page, 11, 'aps:workflow:childUpdate', 'aps:workflow:childUpdate', @aps_page, 1, 1, 1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu (id, menu_no, menu_name, menu_type, parent_id, sort, api_perms, web_perms, context_menu_id, perms_type, create_by, update_by)
VALUES (@menu_id, '', '子流程节点删除', 3, @aps_page, 12, 'aps:workflow:childDelete', 'aps:workflow:childDelete', @aps_page, 1, 1, 1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu (id, menu_no, menu_name, menu_type, parent_id, sort, api_perms, web_perms, context_menu_id, perms_type, create_by, update_by)
VALUES (@menu_id, '', '推算新增', 3, @aps_page, 13, 'aps:workflow:calcAdd', 'aps:workflow:calcAdd', @aps_page, 1, 1, 1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu (id, menu_no, menu_name, menu_type, parent_id, sort, api_perms, web_perms, context_menu_id, perms_type, create_by, update_by)
VALUES (@menu_id, '', '推算编辑', 3, @aps_page, 14, 'aps:workflow:calcUpdate', 'aps:workflow:calcUpdate', @aps_page, 1, 1, 1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu (id, menu_no, menu_name, menu_type, parent_id, sort, api_perms, web_perms, context_menu_id, perms_type, create_by, update_by)
VALUES (@menu_id, '', '推算删除', 3, @aps_page, 15, 'aps:workflow:calcDelete', 'aps:workflow:calcDelete', @aps_page, 1, 1, 1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu (id, menu_no, menu_name, menu_type, parent_id, sort, api_perms, web_perms, context_menu_id, perms_type, create_by, update_by)
VALUES (@menu_id, '', '生成默认推算', 3, @aps_page, 16, 'aps:workflow:calcDefault', 'aps:workflow:calcDefault', @aps_page, 1, 1, 1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu (id, menu_no, menu_name, menu_type, parent_id, sort, api_perms, web_perms, context_menu_id, perms_type, create_by, update_by)
VALUES (@menu_id, '', '明细工作簿导入', 3, @aps_page, 17, 'aps:workflow:import', 'aps:workflow:import', @aps_page, 1, 1, 1);

SET @menu_id = @menu_id + 1;
INSERT INTO menu (id, menu_no, menu_name, menu_type, parent_id, sort, api_perms, web_perms, context_menu_id, perms_type, create_by, update_by)
VALUES (@menu_id, '', '编辑页面', 3, @aps_page, 200, 'design:apsWorkflow:edit', 'design:apsWorkflow:edit', @aps_page, 1, 1, 1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu (id, menu_no, menu_name, menu_type, parent_id, sort, api_perms, web_perms, context_menu_id, perms_type, create_by, update_by)
VALUES (@menu_id, '', '字段管理', 3, @aps_page, 201, 'design:apsWorkflow:fields', 'design:apsWorkflow:fields', @aps_page, 1, 1, 1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu (id, menu_no, menu_name, menu_type, parent_id, sort, api_perms, web_perms, context_menu_id, perms_type, create_by, update_by)
VALUES (@menu_id, '', '布局管理', 3, @aps_page, 202, 'design:apsWorkflow:layout', 'design:apsWorkflow:layout', @aps_page, 1, 1, 1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu (id, menu_no, menu_name, menu_type, parent_id, sort, api_perms, web_perms, context_menu_id, perms_type, create_by, update_by)
VALUES (@menu_id, '', '必填管理', 3, @aps_page, 203, 'design:apsWorkflow:required', 'design:apsWorkflow:required', @aps_page, 1, 1, 1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu (id, menu_no, menu_name, menu_type, parent_id, sort, api_perms, web_perms, context_menu_id, perms_type, create_by, update_by)
VALUES (@menu_id, '', '按钮管理', 3, @aps_page, 204, 'design:apsWorkflow:buttons', 'design:apsWorkflow:buttons', @aps_page, 1, 1, 1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu (id, menu_no, menu_name, menu_type, parent_id, sort, api_perms, web_perms, context_menu_id, perms_type, create_by, update_by)
VALUES (@menu_id, '', '明细列管理', 3, @aps_page, 205, 'design:apsWorkflow:rows', 'design:apsWorkflow:rows', @aps_page, 1, 1, 1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu (id, menu_no, menu_name, menu_type, parent_id, sort, api_perms, web_perms, context_menu_id, perms_type, create_by, update_by)
VALUES (@menu_id, '', '删除动态字段', 3, @aps_page, 206, 'design:apsWorkflow:remove', 'design:apsWorkflow:remove', @aps_page, 1, 1, 1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu (id, menu_no, menu_name, menu_type, parent_id, sort, api_perms, web_perms, context_menu_id, perms_type, create_by, update_by)
VALUES (@menu_id, '', '发布页面', 3, @aps_page, 207, 'design:apsWorkflow:publish', 'design:apsWorkflow:publish', @aps_page, 1, 1, 1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu (id, menu_no, menu_name, menu_type, parent_id, sort, api_perms, web_perms, context_menu_id, perms_type, create_by, update_by)
VALUES (@menu_id, '', '调用 Webhook', 3, @aps_page, 208, 'design:apsWorkflow:webhook', 'design:apsWorkflow:webhook', @aps_page, 1, 1, 1);

-- ============================================================
-- 页面 3：生产周期（APS_PERIOD，10 项业务操作 + 9 项设计与 Webhook，含明细列管理与明细工作簿导入）
-- ============================================================
SET @menu_id = @menu_id + 1;
SET @aps_page = @menu_id;
INSERT INTO menu (id, menu_no, menu_name, menu_type, parent_id, sort, path, component, icon, perms_type, create_by, update_by)
VALUES (@aps_page, 'APS_PERIOD', '生产周期', 2, @aps_root, 30, '/business/aps/period/list', '/business/aps/period/list.vue', 'ClockCircleOutlined', 1, 1, 1);

SET @menu_id = @menu_id + 1;
INSERT INTO menu (id, menu_no, menu_name, menu_type, parent_id, sort, api_perms, web_perms, context_menu_id, perms_type, create_by, update_by)
VALUES (@menu_id, '', '查询', 3, @aps_page, 1, 'aps:period:query', 'aps:period:query', @aps_page, 1, 1, 1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu (id, menu_no, menu_name, menu_type, parent_id, sort, api_perms, web_perms, context_menu_id, perms_type, create_by, update_by)
VALUES (@menu_id, '', '新建', 3, @aps_page, 2, 'aps:period:add', 'aps:period:add', @aps_page, 1, 1, 1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu (id, menu_no, menu_name, menu_type, parent_id, sort, api_perms, web_perms, context_menu_id, perms_type, create_by, update_by)
VALUES (@menu_id, '', '编辑', 3, @aps_page, 3, 'aps:period:update', 'aps:period:update', @aps_page, 1, 1, 1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu (id, menu_no, menu_name, menu_type, parent_id, sort, api_perms, web_perms, context_menu_id, perms_type, create_by, update_by)
VALUES (@menu_id, '', '删除', 3, @aps_page, 4, 'aps:period:delete', 'aps:period:delete', @aps_page, 1, 1, 1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu (id, menu_no, menu_name, menu_type, parent_id, sort, api_perms, web_perms, context_menu_id, perms_type, create_by, update_by)
VALUES (@menu_id, '', '启用', 3, @aps_page, 5, 'aps:period:enable', 'aps:period:enable', @aps_page, 1, 1, 1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu (id, menu_no, menu_name, menu_type, parent_id, sort, api_perms, web_perms, context_menu_id, perms_type, create_by, update_by)
VALUES (@menu_id, '', '停用', 3, @aps_page, 6, 'aps:period:disable', 'aps:period:disable', @aps_page, 1, 1, 1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu (id, menu_no, menu_name, menu_type, parent_id, sort, api_perms, web_perms, context_menu_id, perms_type, create_by, update_by)
VALUES (@menu_id, '', '周期参数编辑', 3, @aps_page, 7, 'aps:period:rowUpdate', 'aps:period:rowUpdate', @aps_page, 1, 1, 1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu (id, menu_no, menu_name, menu_type, parent_id, sort, api_perms, web_perms, context_menu_id, perms_type, create_by, update_by)
VALUES (@menu_id, '', '子流程节点保存', 3, @aps_page, 8, 'aps:period:childUpdate', 'aps:period:childUpdate', @aps_page, 1, 1, 1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu (id, menu_no, menu_name, menu_type, parent_id, sort, api_perms, web_perms, context_menu_id, perms_type, create_by, update_by)
VALUES (@menu_id, '', '导出', 3, @aps_page, 9, 'aps:period:export', 'aps:period:export', @aps_page, 1, 1, 1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu (id, menu_no, menu_name, menu_type, parent_id, sort, api_perms, web_perms, context_menu_id, perms_type, create_by, update_by)
VALUES (@menu_id, '', '明细工作簿导入', 3, @aps_page, 10, 'aps:period:import', 'aps:period:import', @aps_page, 1, 1, 1);

SET @menu_id = @menu_id + 1;
INSERT INTO menu (id, menu_no, menu_name, menu_type, parent_id, sort, api_perms, web_perms, context_menu_id, perms_type, create_by, update_by)
VALUES (@menu_id, '', '编辑页面', 3, @aps_page, 200, 'design:apsPeriod:edit', 'design:apsPeriod:edit', @aps_page, 1, 1, 1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu (id, menu_no, menu_name, menu_type, parent_id, sort, api_perms, web_perms, context_menu_id, perms_type, create_by, update_by)
VALUES (@menu_id, '', '字段管理', 3, @aps_page, 201, 'design:apsPeriod:fields', 'design:apsPeriod:fields', @aps_page, 1, 1, 1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu (id, menu_no, menu_name, menu_type, parent_id, sort, api_perms, web_perms, context_menu_id, perms_type, create_by, update_by)
VALUES (@menu_id, '', '布局管理', 3, @aps_page, 202, 'design:apsPeriod:layout', 'design:apsPeriod:layout', @aps_page, 1, 1, 1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu (id, menu_no, menu_name, menu_type, parent_id, sort, api_perms, web_perms, context_menu_id, perms_type, create_by, update_by)
VALUES (@menu_id, '', '必填管理', 3, @aps_page, 203, 'design:apsPeriod:required', 'design:apsPeriod:required', @aps_page, 1, 1, 1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu (id, menu_no, menu_name, menu_type, parent_id, sort, api_perms, web_perms, context_menu_id, perms_type, create_by, update_by)
VALUES (@menu_id, '', '按钮管理', 3, @aps_page, 204, 'design:apsPeriod:buttons', 'design:apsPeriod:buttons', @aps_page, 1, 1, 1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu (id, menu_no, menu_name, menu_type, parent_id, sort, api_perms, web_perms, context_menu_id, perms_type, create_by, update_by)
VALUES (@menu_id, '', '明细列管理', 3, @aps_page, 205, 'design:apsPeriod:rows', 'design:apsPeriod:rows', @aps_page, 1, 1, 1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu (id, menu_no, menu_name, menu_type, parent_id, sort, api_perms, web_perms, context_menu_id, perms_type, create_by, update_by)
VALUES (@menu_id, '', '删除动态字段', 3, @aps_page, 206, 'design:apsPeriod:remove', 'design:apsPeriod:remove', @aps_page, 1, 1, 1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu (id, menu_no, menu_name, menu_type, parent_id, sort, api_perms, web_perms, context_menu_id, perms_type, create_by, update_by)
VALUES (@menu_id, '', '发布页面', 3, @aps_page, 207, 'design:apsPeriod:publish', 'design:apsPeriod:publish', @aps_page, 1, 1, 1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu (id, menu_no, menu_name, menu_type, parent_id, sort, api_perms, web_perms, context_menu_id, perms_type, create_by, update_by)
VALUES (@menu_id, '', '调用 Webhook', 3, @aps_page, 208, 'design:apsPeriod:webhook', 'design:apsPeriod:webhook', @aps_page, 1, 1, 1);

-- ============================================================
-- 既有页面补齐：生产订单排产方案选择与按交期排节点预览（PRODUCTION_ORDER，2 项）
-- ============================================================
SET @menu_id = @menu_id + 1;
INSERT INTO menu (id, menu_no, menu_name, menu_type, parent_id, sort, api_perms, web_perms, context_menu_id, perms_type, create_by, update_by)
VALUES (@menu_id, '', '选择排产方案', 3, @production_order_page, 19, 'order:productionorder:apsSelect', 'order:productionorder:apsSelect', @production_order_page, 1, 1, 1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu (id, menu_no, menu_name, menu_type, parent_id, sort, api_perms, web_perms, context_menu_id, perms_type, create_by, update_by)
VALUES (@menu_id, '', '按交期排节点', 3, @production_order_page, 20, 'order:productionorder:milestonePreview', 'order:productionorder:milestonePreview', @production_order_page, 1, 1, 1);

-- ============================================================
-- 页面初始空布局（support_page_design，3 份；资源码冲突则整体回滚）
-- ============================================================
SET @support_page_design_id = (
    SELECT COALESCE(MAX(id), 0) FROM support_page_design
    HAVING COUNT(CASE WHEN resource_code IN ('apsNode', 'apsWorkflow', 'apsPeriod') THEN 1 END) = 0
);

SET @support_page_design_id = @support_page_design_id + 1;
INSERT INTO support_page_design (id, resource_code, layout_text)
VALUES (@support_page_design_id, 'apsNode', '{"fields":[],"actions":[]}');

SET @support_page_design_id = @support_page_design_id + 1;
INSERT INTO support_page_design (id, resource_code, layout_text)
VALUES (@support_page_design_id, 'apsWorkflow', '{"fields":[],"actions":[]}');

SET @support_page_design_id = @support_page_design_id + 1;
INSERT INTO support_page_design (id, resource_code, layout_text)
VALUES (@support_page_design_id, 'apsPeriod', '{"fields":[],"actions":[]}');

COMMIT;
