-- 只读。依赖主线 V20261231.17，适用于空库逐版安装和存量库升级核对。
-- 标准主线安装前后布局数及资源数分别为 206、207，mpsOrder 为 1，mpsSample 及同名大小写变体合计由 0 变为 1。
-- 新旧分支并存或值与预期不同先停止比对，既有布局禁止覆盖。记录升级前 next_id 并与升级后新增主键核对。
SELECT COUNT(*) AS layouts, COUNT(DISTINCT resource_code) AS resources,
       COUNT(CASE WHEN resource_code='mpsOrder' THEN 1 END) AS order_layout_expect_1,
       COUNT(CASE WHEN LOWER(resource_code)='mpssample' THEN 1 END) AS sample_layouts,
       COALESCE(MAX(id),0)+1 AS next_id
FROM support_page_design;

-- 升级前无结果，升级后应恰有一行，revision 和 update_by 均为 0，exact_resource 与 empty_layout 均为 1。
SELECT id,revision,update_by,(resource_code='mpsSample') AS exact_resource,
       (layout_text='{"fields":[],"actions":[]}') AS empty_layout
FROM support_page_design WHERE LOWER(resource_code)='mpssample';

-- 核对独立布局资源唯一索引、样衣账和制单开裁的前置结构。样衣单字段 30 个，页面 1 个，操作 14 个，开裁操作 2 个。
SELECT
    (SELECT COUNT(*) FROM information_schema.statistics WHERE table_schema=DATABASE() AND table_name='support_page_design'
        AND index_name='uk_page_resource' AND column_name='resource_code' AND non_unique=0 AND seq_in_index=1) AS unique_key_expect_1,
    (SELECT COUNT(*) FROM information_schema.columns WHERE table_schema=DATABASE() AND table_name='mps_sample') AS columns_expect_30,
    (SELECT COUNT(*) FROM information_schema.columns WHERE table_schema=DATABASE() AND table_name='mps_order'
        AND column_name='cut_allowed_flag') AS cut_column_expect_1,
    (SELECT COUNT(*) FROM menu WHERE menu_no='MPS_SAMPLE' AND menu_type=2 AND disabled_flag=0 AND deleted=0
        AND path='/business/mps/sample/list' AND component='/business/mps/sample/list.vue') AS page_expect_1,
    (SELECT COUNT(*) FROM menu a JOIN menu p ON p.id=a.parent_id AND p.id=a.context_menu_id
        WHERE p.menu_no='MPS_SAMPLE' AND p.deleted=0 AND a.menu_type=3 AND a.api_perms=a.web_perms
        AND a.deleted=0 AND a.disabled_flag=0 AND (a.web_perms LIKE 'mps:sample:%' OR a.web_perms LIKE 'design:mpsSample:%')) AS actions_expect_14,
    (SELECT COUNT(*) FROM menu WHERE api_perms IN ('mps:order:allowCut','mps:order:cancelCut')
        AND api_perms=web_perms AND menu_type=3 AND deleted=0 AND disabled_flag=0) AS cut_actions_expect_2;

-- 首次发布前不应存在历史动态值、按钮事件或同名动态字段授权，不能按相近资源名迁移或清理。
SELECT
    (SELECT COUNT(*) FROM support_page_value WHERE LOWER(resource_code)='mpssample') AS stored_values_expect_0,
    (SELECT COUNT(*) FROM support_page_event WHERE LOWER(resource_code)='mpssample') AS events_expect_0,
    (SELECT COUNT(*) FROM role_field_permission WHERE LOWER(resource_code) IN ('mpssample','mpssamplerelated')
        AND LEFT(field_code,4)='ext_') AS role_dynamic_expect_0,
    (SELECT COUNT(*) FROM user_direct_permission WHERE LOWER(resource_code) IN ('mpssample','mpssamplerelated')
        AND LEFT(field_code,4)='ext_') AS direct_dynamic_expect_0;
