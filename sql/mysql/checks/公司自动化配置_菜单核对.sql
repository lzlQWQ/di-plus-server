-- V20261228.98 停写备份后及升级完成恢复服务前各核对一次。有差异则停止并比对备份。
-- 1. occupied_keys 与 block_size 由 0 变为 29。首尾主键与预检一致，其余冲突、授权及相关布局均为 0。
-- 预检依赖本批之前的菜单迁移均已完成。若同批还有更早的菜单迁移，须在 .98 前重做预检。
WITH start_menu AS (
    SELECT COALESCE(MIN(CASE WHEN menu_no='BUSINESS_AUTOMATION' THEN id END)-1,COALESCE(MAX(id),0)) AS last_id
    FROM menu
)
SELECT m.last_id+1 AS first_id,m.last_id+29 AS last_id,
       (SELECT COUNT(*) FROM menu WHERE menu_no='BUSINESS_AUTOMATION'
          OR path REGEXP '^/?business/automation(/|$)' OR component REGEXP '^/?business/automation(/|$)'
          OR CONCAT_WS(',',web_perms,api_perms) REGEXP CONCAT(
              '(^|,)[[:space:]]*((design:)?automation:|(',
              'sales:order:(production|adjust|reprice)|',
              'order:materialplan:(approve|unapprove)|',
              'mps:order:(close|reopen)|',
              'mps:cost:(collect)|',
              'cooperation:material:(generate)|',
              'notice:fabric:(autoAllot)|',
              'cooperation:fabricin:(generate)|',
              'order:fabricpurchase:(autoClose|autoinstallment|autoprepayment)|',
              'supply:fabricquality:(submit|unsubmit)|',
              'notice:accessory:(autoAllot)|',
              'cooperation:accessoryin:(generate)|',
              'order:accessorypurchase:(autoClose|autoinstallment|autoprepayment)|',
              'supply:accessoryquality:(submit|unsubmit)|',
              'design:partnerFactory:(rows)|',
              'design:partnerSupplier:(rows)',
              ')[[:space:]]*(,|$))')) AS occupied_keys,
       (SELECT COUNT(*) FROM menu WHERE id BETWEEN m.last_id+1 AND m.last_id+29) AS block_size,
       (SELECT COUNT(*) FROM menu WHERE (parent_id BETWEEN m.last_id+1 AND m.last_id+29
           OR context_menu_id BETWEEN m.last_id+1 AND m.last_id+29)
           AND id NOT BETWEEN m.last_id+1 AND m.last_id+29) AS stray_links,
       (SELECT COUNT(*) FROM role_menu WHERE menu_id BETWEEN m.last_id+1 AND m.last_id+29) AS role_grants,
       (SELECT COUNT(*) FROM role_field_permission WHERE deleted=0 AND (resource_code REGEXP '^automation'
          OR (resource_code REGEXP '^supply(Fabric|Accessory)Quality(Create)?$' AND field_code='submitted')
          OR (resource_code REGEXP '^supplyFabricQuality(Create)?$' AND field_code='scoreResult')
          OR (resource_code REGEXP '^(fabric|accessory)Purchase(Create)?$' AND field_code='autoCloseOddments')
          OR (resource_code IN ('fabricRequisitionLine','accessoryRequisitionLine') AND field_code='requisitionClosed')
          OR (resource_code='materialPlanLine' AND field_code='purchaseClosed')
          OR (resource_code='materialPlan' AND field_code IN ('approvalRequired','approved')))) AS role_fields,
       (SELECT COUNT(*) FROM user_direct_permission WHERE menu_id BETWEEN m.last_id+1 AND m.last_id+29
          OR (deleted=0 AND (resource_code REGEXP '^automation'
          OR (resource_code REGEXP '^supply(Fabric|Accessory)Quality(Create)?$' AND field_code='submitted')
          OR (resource_code REGEXP '^supplyFabricQuality(Create)?$' AND field_code='scoreResult')
          OR (resource_code REGEXP '^(fabric|accessory)Purchase(Create)?$' AND field_code='autoCloseOddments')
          OR (resource_code IN ('fabricRequisitionLine','accessoryRequisitionLine') AND field_code='requisitionClosed')
          OR (resource_code='materialPlanLine' AND field_code='purchaseClosed')
          OR (resource_code='materialPlan' AND field_code IN ('approvalRequired','approved'))))) AS direct_grants,
       (SELECT COUNT(*) FROM open_endpoint WHERE route REGEXP CONCAT(
              '/(openapi|admin)/(',
              '(pageFields/)?automation|',
              'mps/order/(suit|transitions/(close|reopen))|',
              'sales/order/(adjust|[^/]+/production)|',
              'cooperation/(material|fabricin|accessoryin)/[^/]+/approval-plan|',
              'notice/(fabric|accessory)/transitions/autoAllot|',
              'supply/([fF]abric|[aA]ccessory)[qQ]uality/transitions/(submit|unsubmit)|',
              'order/material-plan/(approve|unapprove)|',
              '(sales/order|partner/(supplier|factory)|sample/(capacity|loan|order|progress|quote|review|schedule|wage))/[^/]+/row-fields/(import|export)',
              ')(/|$)')) AS endpoint_conflicts,
       (SELECT COUNT(*) FROM support_page_design WHERE resource_code='automation') AS unexpected_layout
FROM start_menu m;

-- 2. 目录链始终 1 条。occupied_slots 和 valid_count 由 0 变为 1。
WITH base_directory AS (
    SELECT p.id FROM menu p JOIN menu r ON r.id=p.parent_id
    WHERE p.menu_no='BASIC_ROOT' AND p.menu_type=1 AND p.visible_flag=1 AND p.disabled_flag=0 AND p.deleted=0
      AND r.menu_no='ARCHIVE_ROOT' AND r.menu_type=1 AND r.visible_flag=1 AND r.disabled_flag=0 AND r.deleted=0
)
SELECT COUNT(DISTINCT d.id) AS prerequisites,COUNT(p.id) AS occupied_slots,
       COUNT(CASE WHEN p.menu_no='BUSINESS_AUTOMATION' AND p.menu_type=2 AND p.sort=105
           AND p.menu_name='公司自动化配置' AND p.perms_type=1 AND p.frame_flag=0
           AND p.path='/business/automation/list' AND p.component='/business/automation/list.vue'
           AND p.context_menu_id IS NULL AND p.api_perms IS NULL AND p.web_perms IS NULL
           AND p.visible_flag=1 AND p.disabled_flag=0 AND p.icon='SettingOutlined' THEN 1 END) AS valid_count
FROM base_directory d LEFT JOIN menu p ON p.parent_id=d.id AND p.deleted=0
    AND (p.sort=105 OR p.menu_name='公司自动化配置');

-- 3. 共 28 行。原页面 prerequisites 始终为 1，新页面由 0 变为 1。所有 occupied_slots 和 valid_count 由 0 变为 1。
-- 明细列管理验证原编辑权限及布局，其他操作验证页面查询权限。
-- 另与备份逐行核对既有菜单、设计和授权，本批不应改变任何原记录。
WITH expected AS (
    SELECT CONVERT(page_no USING utf8mb4) COLLATE utf8mb4_0900_as_cs AS page_no,
           CONVERT(permission_code USING utf8mb4) COLLATE utf8mb4_0900_as_cs AS permission_code,
           CONVERT(title USING utf8mb4) COLLATE utf8mb4_0900_as_cs AS title,seq,offset_id
    FROM (VALUES
        ROW('BUSINESS_AUTOMATION','automation:query','查看',1,1),
        ROW('BUSINESS_AUTOMATION','automation:update','修改参数',2,2),
        ROW('BUSINESS_AUTOMATION','automation:toggle','启停',3,3),
        ROW('SALES_ORDER','sales:order:production','审核转生产订单',30,4),
        ROW('SALES_ORDER','sales:order:adjust','审核后调量',31,5),
        ROW('SALES_ORDER','sales:order:reprice','审核后调价',32,6),
        ROW('MATERIAL_PLAN','order:materialplan:approve','审核',30,7),
        ROW('MATERIAL_PLAN','order:materialplan:unapprove','撤审',31,8),
        ROW('MPS_ORDER','mps:order:close','结案',20,9),
        ROW('MPS_ORDER','mps:order:reopen','撤销结案',21,10),
        ROW('MPS_COST','mps:cost:collect','结案归集',20,11),
        ROW('COOPERATION_MATERIAL','cooperation:material:generate','加工审核自动生成出入库单',30,12),
        ROW('NOTICE_FABRIC','notice:fabric:autoAllot','智能调拨',30,13),
        ROW('COOPERATION_FABRICIN','cooperation:fabricin:generate','加工面料入库自动领料',30,14),
        ROW('FABRIC_PURCHASE','order:fabricpurchase:autoClose','结案采购余料',30,15),
        ROW('FABRIC_PURCHASE','order:fabricpurchase:autoinstallment','自动生成及撤销分期',31,16),
        ROW('FABRIC_PURCHASE','order:fabricpurchase:autoprepayment','自动生成及撤销预付',32,17),
        ROW('SUPPLY_FABRIC_QUALITY','supply:fabricquality:submit','提交',30,18),
        ROW('SUPPLY_FABRIC_QUALITY','supply:fabricquality:unsubmit','撤回',31,19),
        ROW('NOTICE_ACCESSORY','notice:accessory:autoAllot','智能调拨',30,20),
        ROW('COOPERATION_ACCESSORYIN','cooperation:accessoryin:generate','加工辅料入库自动领料',30,21),
        ROW('ACCESSORY_PURCHASE','order:accessorypurchase:autoClose','结案采购余料',30,22),
        ROW('ACCESSORY_PURCHASE','order:accessorypurchase:autoinstallment','自动生成及撤销分期',31,23),
        ROW('ACCESSORY_PURCHASE','order:accessorypurchase:autoprepayment','自动生成及撤销预付',32,24),
        ROW('SUPPLY_ACCESSORY_QUALITY','supply:accessoryquality:submit','提交',30,25),
        ROW('SUPPLY_ACCESSORY_QUALITY','supply:accessoryquality:unsubmit','撤回',31,26),
        ROW('PARTNER_FACTORY','design:partnerFactory:rows','明细列管理',345,27),
        ROW('PARTNER_SUPPLIER','design:partnerSupplier:rows','明细列管理',355,28)
    ) AS items(page_no,permission_code,title,seq,offset_id)
), pages AS (
    SELECT CONVERT(page_no USING utf8mb4) COLLATE utf8mb4_0900_as_cs AS page_no,
           CONVERT(route USING utf8mb4) COLLATE utf8mb4_0900_as_cs AS route,
           CONVERT(required_code USING utf8mb4) COLLATE utf8mb4_0900_as_cs AS required_code,
           CONVERT(design_resource USING utf8mb4) COLLATE utf8mb4_0900_as_cs AS design_resource
    FROM (VALUES
        ROW('BUSINESS_AUTOMATION','/business/automation/list','automation:query',''),
        ROW('SALES_ORDER','/business/sales/order/list','sales:order:query',''),
        ROW('MATERIAL_PLAN','/business/order/material-plan/list','order:materialplan:query',''),
        ROW('MPS_ORDER','/business/mps/order/list','mps:order:query',''),
        ROW('MPS_COST','/business/cost/list','mps:cost:query',''),
        ROW('COOPERATION_MATERIAL','/business/cooperation/material/list','cooperation:material:query',''),
        ROW('NOTICE_FABRIC','/business/notice/fabric/list','notice:fabric:query',''),
        ROW('COOPERATION_FABRICIN','/business/cooperation/fabricin/list','cooperation:fabricin:query',''),
        ROW('FABRIC_PURCHASE','/business/order/fabric-purchase/list','order:fabricpurchase:query',''),
        ROW('SUPPLY_FABRIC_QUALITY','/business/supply/fabric-quality/list','supply:fabricquality:query',''),
        ROW('NOTICE_ACCESSORY','/business/notice/accessory/list','notice:accessory:query',''),
        ROW('COOPERATION_ACCESSORYIN','/business/cooperation/accessoryin/list','cooperation:accessoryin:query',''),
        ROW('ACCESSORY_PURCHASE','/business/order/accessory-purchase/list','order:accessorypurchase:query',''),
        ROW('SUPPLY_ACCESSORY_QUALITY','/business/supply/accessory-quality/list','supply:accessoryquality:query',''),
        ROW('PARTNER_FACTORY','/business/partner/factory/list','design:partnerFactory:edit','partnerFactory'),
        ROW('PARTNER_SUPPLIER','/business/partner/supplier/list','design:partnerSupplier:edit','partnerSupplier')
    ) AS items(page_no,route,required_code,design_resource)
)
SELECT e.permission_code,COUNT(DISTINCT p.id,b.id,IF(v.design_resource='',0,d.id)) AS prerequisites,COUNT(a.id) AS occupied_slots,
       COUNT(CASE WHEN a.id=h.id+e.offset_id AND a.context_menu_id=p.id AND a.menu_type=3 AND a.perms_type=1
           AND a.visible_flag=1 AND a.disabled_flag=0 AND a.menu_name=e.title AND a.sort=e.seq
           AND a.api_perms=e.permission_code AND a.web_perms=e.permission_code THEN 1 END) AS valid_count
FROM expected e JOIN pages v ON v.page_no=e.page_no
LEFT JOIN menu h ON h.menu_no='BUSINESS_AUTOMATION' AND h.deleted=0
LEFT JOIN menu p ON p.menu_no=e.page_no AND p.menu_type=2 AND p.disabled_flag=0 AND p.visible_flag=1 AND p.deleted=0
    AND p.path=v.route AND p.component=CONCAT(v.route,'.vue')
LEFT JOIN menu b ON b.parent_id=p.id AND b.context_menu_id=p.id AND b.menu_type=3 AND b.deleted=0
    AND b.disabled_flag=0 AND b.perms_type=1 AND b.api_perms=v.required_code AND b.web_perms=b.api_perms
LEFT JOIN support_page_design d ON v.design_resource<>'' AND d.resource_code=v.design_resource
LEFT JOIN menu a ON a.parent_id=p.id AND a.deleted=0 AND (a.sort=e.seq OR a.menu_name=e.title)
GROUP BY e.permission_code ORDER BY MIN(e.offset_id);
