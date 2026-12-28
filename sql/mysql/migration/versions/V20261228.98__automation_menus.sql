-- V20261228.98 公司自动化配置及关联操作。依赖 .86 和同批业务迁移，新增 1 个页面和 28 个操作。
-- 停写备份，先执行 checks/公司自动化配置_菜单核对.sql。严格模式，同一连接执行，遇错立即停止并回滚。
-- 不重排既有菜单，不创建布局，不授予角色、个人或应用权限。新主键从当前最大值顺延。
START TRANSACTION;
SET @basic_root = (SELECT p.id FROM menu p JOIN menu r ON r.id=p.parent_id
    WHERE p.menu_no='BASIC_ROOT' AND p.menu_type=1 AND p.visible_flag=1 AND p.disabled_flag=0 AND p.deleted=0
      AND r.menu_no='ARCHIVE_ROOT' AND r.menu_type=1 AND r.visible_flag=1 AND r.disabled_flag=0 AND r.deleted=0);
SET @sales_order = (SELECT p.id FROM menu p JOIN menu a ON a.parent_id=p.id AND a.context_menu_id=p.id
    WHERE p.menu_no='SALES_ORDER' AND p.menu_type=2 AND p.disabled_flag=0 AND p.visible_flag=1 AND p.deleted=0
      AND p.path='/business/sales/order/list' AND p.component='/business/sales/order/list.vue'
      AND a.menu_type=3 AND a.deleted=0 AND a.disabled_flag=0 AND a.perms_type=1
      AND a.api_perms='sales:order:query' AND a.web_perms=a.api_perms);
SET @material_plan = (SELECT p.id FROM menu p JOIN menu a ON a.parent_id=p.id AND a.context_menu_id=p.id
    WHERE p.menu_no='MATERIAL_PLAN' AND p.menu_type=2 AND p.disabled_flag=0 AND p.visible_flag=1 AND p.deleted=0
      AND p.path='/business/order/material-plan/list' AND p.component='/business/order/material-plan/list.vue'
      AND a.menu_type=3 AND a.deleted=0 AND a.disabled_flag=0 AND a.perms_type=1
      AND a.api_perms='order:materialplan:query' AND a.web_perms=a.api_perms);
SET @mps_order = (SELECT p.id FROM menu p JOIN menu a ON a.parent_id=p.id AND a.context_menu_id=p.id
    WHERE p.menu_no='MPS_ORDER' AND p.menu_type=2 AND p.disabled_flag=0 AND p.visible_flag=1 AND p.deleted=0
      AND p.path='/business/mps/order/list' AND p.component='/business/mps/order/list.vue'
      AND a.menu_type=3 AND a.deleted=0 AND a.disabled_flag=0 AND a.perms_type=1
      AND a.api_perms='mps:order:query' AND a.web_perms=a.api_perms);
SET @mps_cost = (SELECT p.id FROM menu p JOIN menu a ON a.parent_id=p.id AND a.context_menu_id=p.id
    WHERE p.menu_no='MPS_COST' AND p.menu_type=2 AND p.disabled_flag=0 AND p.visible_flag=1 AND p.deleted=0
      AND p.path='/business/cost/list' AND p.component='/business/cost/list.vue'
      AND a.menu_type=3 AND a.deleted=0 AND a.disabled_flag=0 AND a.perms_type=1
      AND a.api_perms='mps:cost:query' AND a.web_perms=a.api_perms);
SET @cooperation_material = (SELECT p.id FROM menu p JOIN menu a ON a.parent_id=p.id AND a.context_menu_id=p.id
    WHERE p.menu_no='COOPERATION_MATERIAL' AND p.menu_type=2 AND p.disabled_flag=0 AND p.visible_flag=1 AND p.deleted=0
      AND p.path='/business/cooperation/material/list' AND p.component='/business/cooperation/material/list.vue'
      AND a.menu_type=3 AND a.deleted=0 AND a.disabled_flag=0 AND a.perms_type=1
      AND a.api_perms='cooperation:material:query' AND a.web_perms=a.api_perms);
SET @notice_fabric = (SELECT p.id FROM menu p JOIN menu a ON a.parent_id=p.id AND a.context_menu_id=p.id
    WHERE p.menu_no='NOTICE_FABRIC' AND p.menu_type=2 AND p.disabled_flag=0 AND p.visible_flag=1 AND p.deleted=0
      AND p.path='/business/notice/fabric/list' AND p.component='/business/notice/fabric/list.vue'
      AND a.menu_type=3 AND a.deleted=0 AND a.disabled_flag=0 AND a.perms_type=1
      AND a.api_perms='notice:fabric:query' AND a.web_perms=a.api_perms);
SET @cooperation_fabricin = (SELECT p.id FROM menu p JOIN menu a ON a.parent_id=p.id AND a.context_menu_id=p.id
    WHERE p.menu_no='COOPERATION_FABRICIN' AND p.menu_type=2 AND p.disabled_flag=0 AND p.visible_flag=1 AND p.deleted=0
      AND p.path='/business/cooperation/fabricin/list' AND p.component='/business/cooperation/fabricin/list.vue'
      AND a.menu_type=3 AND a.deleted=0 AND a.disabled_flag=0 AND a.perms_type=1
      AND a.api_perms='cooperation:fabricin:query' AND a.web_perms=a.api_perms);
SET @fabric_purchase = (SELECT p.id FROM menu p JOIN menu a ON a.parent_id=p.id AND a.context_menu_id=p.id
    WHERE p.menu_no='FABRIC_PURCHASE' AND p.menu_type=2 AND p.disabled_flag=0 AND p.visible_flag=1 AND p.deleted=0
      AND p.path='/business/order/fabric-purchase/list' AND p.component='/business/order/fabric-purchase/list.vue'
      AND a.menu_type=3 AND a.deleted=0 AND a.disabled_flag=0 AND a.perms_type=1
      AND a.api_perms='order:fabricpurchase:query' AND a.web_perms=a.api_perms);
SET @supply_fabric_quality = (SELECT p.id FROM menu p JOIN menu a ON a.parent_id=p.id AND a.context_menu_id=p.id
    WHERE p.menu_no='SUPPLY_FABRIC_QUALITY' AND p.menu_type=2 AND p.disabled_flag=0 AND p.visible_flag=1 AND p.deleted=0
      AND p.path='/business/supply/fabric-quality/list' AND p.component='/business/supply/fabric-quality/list.vue'
      AND a.menu_type=3 AND a.deleted=0 AND a.disabled_flag=0 AND a.perms_type=1
      AND a.api_perms='supply:fabricquality:query' AND a.web_perms=a.api_perms);
SET @notice_accessory = (SELECT p.id FROM menu p JOIN menu a ON a.parent_id=p.id AND a.context_menu_id=p.id
    WHERE p.menu_no='NOTICE_ACCESSORY' AND p.menu_type=2 AND p.disabled_flag=0 AND p.visible_flag=1 AND p.deleted=0
      AND p.path='/business/notice/accessory/list' AND p.component='/business/notice/accessory/list.vue'
      AND a.menu_type=3 AND a.deleted=0 AND a.disabled_flag=0 AND a.perms_type=1
      AND a.api_perms='notice:accessory:query' AND a.web_perms=a.api_perms);
SET @cooperation_accessoryin = (SELECT p.id FROM menu p JOIN menu a ON a.parent_id=p.id AND a.context_menu_id=p.id
    WHERE p.menu_no='COOPERATION_ACCESSORYIN' AND p.menu_type=2 AND p.disabled_flag=0 AND p.visible_flag=1 AND p.deleted=0
      AND p.path='/business/cooperation/accessoryin/list' AND p.component='/business/cooperation/accessoryin/list.vue'
      AND a.menu_type=3 AND a.deleted=0 AND a.disabled_flag=0 AND a.perms_type=1
      AND a.api_perms='cooperation:accessoryin:query' AND a.web_perms=a.api_perms);
SET @accessory_purchase = (SELECT p.id FROM menu p JOIN menu a ON a.parent_id=p.id AND a.context_menu_id=p.id
    WHERE p.menu_no='ACCESSORY_PURCHASE' AND p.menu_type=2 AND p.disabled_flag=0 AND p.visible_flag=1 AND p.deleted=0
      AND p.path='/business/order/accessory-purchase/list' AND p.component='/business/order/accessory-purchase/list.vue'
      AND a.menu_type=3 AND a.deleted=0 AND a.disabled_flag=0 AND a.perms_type=1
      AND a.api_perms='order:accessorypurchase:query' AND a.web_perms=a.api_perms);
SET @supply_accessory_quality = (SELECT p.id FROM menu p JOIN menu a ON a.parent_id=p.id AND a.context_menu_id=p.id
    WHERE p.menu_no='SUPPLY_ACCESSORY_QUALITY' AND p.menu_type=2 AND p.disabled_flag=0 AND p.visible_flag=1 AND p.deleted=0
      AND p.path='/business/supply/accessory-quality/list' AND p.component='/business/supply/accessory-quality/list.vue'
      AND a.menu_type=3 AND a.deleted=0 AND a.disabled_flag=0 AND a.perms_type=1
      AND a.api_perms='supply:accessoryquality:query' AND a.web_perms=a.api_perms);
SET @partner_factory = (SELECT p.id FROM menu p JOIN menu a ON a.parent_id=p.id AND a.context_menu_id=p.id
    JOIN support_page_design d ON d.resource_code='partnerFactory'
    WHERE p.menu_no='PARTNER_FACTORY' AND p.menu_type=2 AND p.disabled_flag=0 AND p.visible_flag=1 AND p.deleted=0
      AND p.path='/business/partner/factory/list' AND p.component='/business/partner/factory/list.vue'
      AND a.menu_type=3 AND a.deleted=0 AND a.disabled_flag=0 AND a.perms_type=1
      AND a.api_perms='design:partnerFactory:edit' AND a.web_perms=a.api_perms);
SET @partner_supplier = (SELECT p.id FROM menu p JOIN menu a ON a.parent_id=p.id AND a.context_menu_id=p.id
    JOIN support_page_design d ON d.resource_code='partnerSupplier'
    WHERE p.menu_no='PARTNER_SUPPLIER' AND p.menu_type=2 AND p.disabled_flag=0 AND p.visible_flag=1 AND p.deleted=0
      AND p.path='/business/partner/supplier/list' AND p.component='/business/partner/supplier/list.vue'
      AND a.menu_type=3 AND a.deleted=0 AND a.disabled_flag=0 AND a.perms_type=1
      AND a.api_perms='design:partnerSupplier:edit' AND a.web_perms=a.api_perms);

-- 父级、编号、位置、历史授权或接口冲突时不发放主键。首条插入因空主键失败，禁止跳过。
SET @menu_id = (
    SELECT m.last_id FROM (
        SELECT COALESCE(MAX(id),0) AS last_id,
            COUNT(CASE WHEN menu_no='BUSINESS_AUTOMATION'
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
              ')[[:space:]]*(,|$))') THEN 1 END) AS conflicts
        FROM menu
    ) m
    WHERE m.conflicts=0 AND @basic_root IS NOT NULL
      AND @sales_order IS NOT NULL
      AND @material_plan IS NOT NULL
      AND @mps_order IS NOT NULL
      AND @mps_cost IS NOT NULL
      AND @cooperation_material IS NOT NULL
      AND @notice_fabric IS NOT NULL
      AND @cooperation_fabricin IS NOT NULL
      AND @fabric_purchase IS NOT NULL
      AND @supply_fabric_quality IS NOT NULL
      AND @notice_accessory IS NOT NULL
      AND @cooperation_accessoryin IS NOT NULL
      AND @accessory_purchase IS NOT NULL
      AND @supply_accessory_quality IS NOT NULL
      AND @partner_factory IS NOT NULL
      AND @partner_supplier IS NOT NULL
      AND (SELECT COUNT(*) FROM menu WHERE deleted=0 AND (
             (parent_id=@basic_root AND (sort=105 OR menu_name='公司自动化配置'))
          OR (parent_id=@sales_order AND (sort IN (30,31,32) OR menu_name IN ('审核转生产订单','审核后调量','审核后调价')))
          OR (parent_id=@material_plan AND (sort IN (30,31) OR menu_name IN ('审核','撤审')))
          OR (parent_id=@mps_order AND (sort IN (20,21) OR menu_name IN ('结案','撤销结案')))
          OR (parent_id=@mps_cost AND (sort IN (20) OR menu_name IN ('结案归集')))
          OR (parent_id=@cooperation_material AND (sort IN (30) OR menu_name IN ('加工审核自动生成出入库单')))
          OR (parent_id=@notice_fabric AND (sort IN (30) OR menu_name IN ('智能调拨')))
          OR (parent_id=@cooperation_fabricin AND (sort IN (30) OR menu_name IN ('加工面料入库自动领料')))
          OR (parent_id=@fabric_purchase AND (sort IN (30,31,32) OR menu_name IN ('结案采购余料','自动生成及撤销分期','自动生成及撤销预付')))
          OR (parent_id=@supply_fabric_quality AND (sort IN (30,31) OR menu_name IN ('提交','撤回')))
          OR (parent_id=@notice_accessory AND (sort IN (30) OR menu_name IN ('智能调拨')))
          OR (parent_id=@cooperation_accessoryin AND (sort IN (30) OR menu_name IN ('加工辅料入库自动领料')))
          OR (parent_id=@accessory_purchase AND (sort IN (30,31,32) OR menu_name IN ('结案采购余料','自动生成及撤销分期','自动生成及撤销预付')))
          OR (parent_id=@supply_accessory_quality AND (sort IN (30,31) OR menu_name IN ('提交','撤回')))
          OR (parent_id=@partner_factory AND (sort IN (345) OR menu_name IN ('明细列管理')))
          OR (parent_id=@partner_supplier AND (sort IN (355) OR menu_name IN ('明细列管理')))))=0
      AND (SELECT COUNT(*) FROM menu WHERE parent_id BETWEEN m.last_id+1 AND m.last_id+29
           OR context_menu_id BETWEEN m.last_id+1 AND m.last_id+29)=0
      AND (SELECT COUNT(*) FROM role_menu WHERE menu_id BETWEEN m.last_id+1 AND m.last_id+29)=0
      AND (SELECT COUNT(*) FROM role_field_permission WHERE deleted=0 AND (resource_code REGEXP '^automation'
          OR (resource_code REGEXP '^supply(Fabric|Accessory)Quality(Create)?$' AND field_code='submitted')
          OR (resource_code REGEXP '^supplyFabricQuality(Create)?$' AND field_code='scoreResult')
          OR (resource_code REGEXP '^(fabric|accessory)Purchase(Create)?$' AND field_code='autoCloseOddments')
          OR (resource_code IN ('fabricRequisitionLine','accessoryRequisitionLine') AND field_code='requisitionClosed')
          OR (resource_code='materialPlanLine' AND field_code='purchaseClosed')
          OR (resource_code='materialPlan' AND field_code IN ('approvalRequired','approved'))))=0
      AND (SELECT COUNT(*) FROM user_direct_permission WHERE menu_id BETWEEN m.last_id+1 AND m.last_id+29
          OR (deleted=0 AND (resource_code REGEXP '^automation'
          OR (resource_code REGEXP '^supply(Fabric|Accessory)Quality(Create)?$' AND field_code='submitted')
          OR (resource_code REGEXP '^supplyFabricQuality(Create)?$' AND field_code='scoreResult')
          OR (resource_code REGEXP '^(fabric|accessory)Purchase(Create)?$' AND field_code='autoCloseOddments')
          OR (resource_code IN ('fabricRequisitionLine','accessoryRequisitionLine') AND field_code='requisitionClosed')
          OR (resource_code='materialPlanLine' AND field_code='purchaseClosed')
          OR (resource_code='materialPlan' AND field_code IN ('approvalRequired','approved')))))=0
      AND (SELECT COUNT(*) FROM open_endpoint WHERE route REGEXP CONCAT(
              '/(openapi|admin)/(',
              '(pageFields/)?automation|',
              'mps/order/(suit|transitions/(close|reopen))|',
              'sales/order/(adjust|[^/]+/production)|',
              'cooperation/(material|fabricin|accessoryin)/[^/]+/approval-plan|',
              'notice/(fabric|accessory)/transitions/autoAllot|',
              'supply/([fF]abric|[aA]ccessory)[qQ]uality/transitions/(submit|unsubmit)|',
              'order/material-plan/(approve|unapprove)|',
              '(sales/order|partner/(supplier|factory)|sample/(capacity|loan|order|progress|quote|review|schedule|wage))/[^/]+/row-fields/(import|export)',
              ')(/|$)'))=0
      AND (SELECT COUNT(*) FROM support_page_design WHERE resource_code='automation')=0
);

SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,path,component,icon,perms_type,create_by,update_by)
VALUES (@menu_id,'BUSINESS_AUTOMATION','公司自动化配置',2,@basic_root,105,'/business/automation/list','/business/automation/list.vue','SettingOutlined',1,1,1);
SET @business_automation = @menu_id;
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','查看',3,@business_automation,1,'automation:query','automation:query',@business_automation,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','修改参数',3,@business_automation,2,'automation:update','automation:update',@business_automation,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','启停',3,@business_automation,3,'automation:toggle','automation:toggle',@business_automation,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','审核转生产订单',3,@sales_order,30,'sales:order:production','sales:order:production',@sales_order,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','审核后调量',3,@sales_order,31,'sales:order:adjust','sales:order:adjust',@sales_order,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','审核后调价',3,@sales_order,32,'sales:order:reprice','sales:order:reprice',@sales_order,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','审核',3,@material_plan,30,'order:materialplan:approve','order:materialplan:approve',@material_plan,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','撤审',3,@material_plan,31,'order:materialplan:unapprove','order:materialplan:unapprove',@material_plan,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','结案',3,@mps_order,20,'mps:order:close','mps:order:close',@mps_order,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','撤销结案',3,@mps_order,21,'mps:order:reopen','mps:order:reopen',@mps_order,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','结案归集',3,@mps_cost,20,'mps:cost:collect','mps:cost:collect',@mps_cost,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','加工审核自动生成出入库单',3,@cooperation_material,30,'cooperation:material:generate','cooperation:material:generate',@cooperation_material,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','智能调拨',3,@notice_fabric,30,'notice:fabric:autoAllot','notice:fabric:autoAllot',@notice_fabric,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','加工面料入库自动领料',3,@cooperation_fabricin,30,'cooperation:fabricin:generate','cooperation:fabricin:generate',@cooperation_fabricin,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','结案采购余料',3,@fabric_purchase,30,'order:fabricpurchase:autoClose','order:fabricpurchase:autoClose',@fabric_purchase,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','自动生成及撤销分期',3,@fabric_purchase,31,'order:fabricpurchase:autoinstallment','order:fabricpurchase:autoinstallment',@fabric_purchase,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','自动生成及撤销预付',3,@fabric_purchase,32,'order:fabricpurchase:autoprepayment','order:fabricpurchase:autoprepayment',@fabric_purchase,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','提交',3,@supply_fabric_quality,30,'supply:fabricquality:submit','supply:fabricquality:submit',@supply_fabric_quality,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','撤回',3,@supply_fabric_quality,31,'supply:fabricquality:unsubmit','supply:fabricquality:unsubmit',@supply_fabric_quality,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','智能调拨',3,@notice_accessory,30,'notice:accessory:autoAllot','notice:accessory:autoAllot',@notice_accessory,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','加工辅料入库自动领料',3,@cooperation_accessoryin,30,'cooperation:accessoryin:generate','cooperation:accessoryin:generate',@cooperation_accessoryin,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','结案采购余料',3,@accessory_purchase,30,'order:accessorypurchase:autoClose','order:accessorypurchase:autoClose',@accessory_purchase,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','自动生成及撤销分期',3,@accessory_purchase,31,'order:accessorypurchase:autoinstallment','order:accessorypurchase:autoinstallment',@accessory_purchase,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','自动生成及撤销预付',3,@accessory_purchase,32,'order:accessorypurchase:autoprepayment','order:accessorypurchase:autoprepayment',@accessory_purchase,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','提交',3,@supply_accessory_quality,30,'supply:accessoryquality:submit','supply:accessoryquality:submit',@supply_accessory_quality,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','撤回',3,@supply_accessory_quality,31,'supply:accessoryquality:unsubmit','supply:accessoryquality:unsubmit',@supply_accessory_quality,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','明细列管理',3,@partner_factory,345,'design:partnerFactory:rows','design:partnerFactory:rows',@partner_factory,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','明细列管理',3,@partner_supplier,355,'design:partnerSupplier:rows','design:partnerSupplier:rows',@partner_supplier,1,1,1);
COMMIT;
