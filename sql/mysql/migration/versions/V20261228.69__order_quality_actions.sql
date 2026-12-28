-- V20261228.69 依赖 .68。新增 4 个页面、81 个操作点，其中 11 个挂在原页面。
-- 停写备份后先执行 checks/订单任务与品质协同_菜单核对.sql。严格模式，同一连接执行，遇错立即停止并回滚。
-- 不重排原菜单，不授予角色、个人、应用任何权限。新资源布局由 .70 初始化。
START TRANSACTION;
SET @order_production_root = (SELECT id FROM menu WHERE menu_no='ORDER_PRODUCTION_ROOT' AND menu_type=1 AND disabled_flag=0 AND visible_flag=1 AND deleted=0);
SET @quality_inspection_root = (SELECT id FROM menu WHERE menu_no='QUALITY_INSPECTION_ROOT' AND menu_type=1 AND disabled_flag=0 AND visible_flag=1 AND deleted=0);
SET @material_root = (SELECT id FROM menu WHERE menu_no='MATERIAL_ROOT' AND menu_type=1 AND disabled_flag=0 AND visible_flag=1 AND deleted=0);
SET @quality_root = (SELECT id FROM menu WHERE menu_no='QUALITY_ROOT' AND menu_type=1 AND disabled_flag=0 AND visible_flag=1 AND deleted=0);
SET @cooperation_process = (SELECT p.id FROM menu p JOIN menu a ON a.parent_id=p.id AND a.context_menu_id=p.id
    WHERE p.menu_no='COOPERATION_PROCESS' AND p.menu_type=2 AND p.disabled_flag=0 AND p.visible_flag=1 AND p.deleted=0
      AND p.path='/business/cooperation/process/list' AND p.component='/business/cooperation/process/list.vue'
      AND a.menu_type=3 AND a.deleted=0 AND a.disabled_flag=0 AND a.perms_type=1
      AND a.api_perms='cooperation:process:query' AND a.web_perms=a.api_perms);
SET @cooperation_material = (SELECT p.id FROM menu p JOIN menu a ON a.parent_id=p.id AND a.context_menu_id=p.id
    WHERE p.menu_no='COOPERATION_MATERIAL' AND p.menu_type=2 AND p.disabled_flag=0 AND p.visible_flag=1 AND p.deleted=0
      AND p.path='/business/cooperation/material/list' AND p.component='/business/cooperation/material/list.vue'
      AND a.menu_type=3 AND a.deleted=0 AND a.disabled_flag=0 AND a.perms_type=1
      AND a.api_perms='cooperation:material:query' AND a.web_perms=a.api_perms);
SET @stock_warning = (SELECT p.id FROM menu p JOIN menu a ON a.parent_id=p.id AND a.context_menu_id=p.id
    WHERE p.menu_no='STOCK_WARNING' AND p.menu_type=2 AND p.disabled_flag=0 AND p.visible_flag=1 AND p.deleted=0
      AND p.path='/business/stock/warning/list' AND p.component='/business/stock/warning/list.vue'
      AND a.menu_type=3 AND a.deleted=0 AND a.disabled_flag=0 AND a.perms_type=1
      AND a.api_perms='stock:warning:query' AND a.web_perms=a.api_perms);
SET @supply_fabric_quality = (SELECT p.id FROM menu p JOIN menu a ON a.parent_id=p.id AND a.context_menu_id=p.id
    WHERE p.menu_no='SUPPLY_FABRIC_QUALITY' AND p.menu_type=2 AND p.disabled_flag=0 AND p.visible_flag=1 AND p.deleted=0
      AND p.path='/business/supply/fabric-quality/list' AND p.component='/business/supply/fabric-quality/list.vue'
      AND a.menu_type=3 AND a.deleted=0 AND a.disabled_flag=0 AND a.perms_type=1
      AND a.api_perms='supply:fabricquality:query' AND a.web_perms=a.api_perms);
SET @supply_accessory_quality = (SELECT p.id FROM menu p JOIN menu a ON a.parent_id=p.id AND a.context_menu_id=p.id
    WHERE p.menu_no='SUPPLY_ACCESSORY_QUALITY' AND p.menu_type=2 AND p.disabled_flag=0 AND p.visible_flag=1 AND p.deleted=0
      AND p.path='/business/supply/accessory-quality/list' AND p.component='/business/supply/accessory-quality/list.vue'
      AND a.menu_type=3 AND a.deleted=0 AND a.disabled_flag=0 AND a.perms_type=1
      AND a.api_perms='supply:accessoryquality:query' AND a.web_perms=a.api_perms);

-- 前置不完整或有冲突时不发放主键，首条插入因空主键失败，禁止跳过。
SET @menu_id = (
    SELECT m.last_id FROM (
        SELECT COALESCE(MAX(id),0) AS last_id,
            COUNT(CASE WHEN menu_no IN ('ORDER_TASK','FINISHED_INSPECTION','MATERIAL_PRICING','QUALITY_PLAN')
          OR path REGEXP '^/business/(tasks|quality/(finished|plan)|material/pricing)(/|$)'
          OR component REGEXP '^/business/(tasks|quality/(finished|plan)|material/pricing)(/|$)'
          OR CONCAT_WS(',',web_perms,api_perms) REGEXP CONCAT(
              '(^|,)[[:space:]]*((order:task|quality:(finished|plan)|material:pricing|',
              'design:(orderTask|finishedInspection|materialPricing|qualityPlan)):|',
              '(cooperation:(process|material):(adjust|price|approveAdjustment)|cooperation:material:(progress|purchase)|',
              'stock:warning:purchase|supply:(fabricquality|accessoryquality):statistics)[[:space:]]*(,|$))') THEN 1 END) AS conflicts
        FROM menu
    ) m
    WHERE m.conflicts=0
      AND @order_production_root IS NOT NULL
      AND @quality_inspection_root IS NOT NULL
      AND @material_root IS NOT NULL
      AND @quality_root IS NOT NULL
      AND @cooperation_process IS NOT NULL
      AND @cooperation_material IS NOT NULL
      AND @stock_warning IS NOT NULL
      AND @supply_fabric_quality IS NOT NULL
      AND @supply_accessory_quality IS NOT NULL
      AND (SELECT COUNT(*) FROM menu WHERE menu_type IN (1,2) AND deleted=0 AND (
             (parent_id=@order_production_root AND (sort=15 OR menu_name='订单任务与审批待办'))
          OR (parent_id=@quality_inspection_root AND (sort=40 OR menu_name='成品检验单'))
          OR (parent_id=@material_root AND (sort=50 OR menu_name='阶梯损耗与采购价'))
          OR (parent_id=@quality_root AND (sort=20 OR menu_name='品质参数与抽检方案'))))=0
      AND (SELECT COUNT(*) FROM menu WHERE deleted=0 AND (
             (parent_id=@cooperation_process AND (sort IN (20,21,22) OR menu_name IN ('提交调整','工序调价及费用','审核及驳回调整')))
          OR (parent_id=@cooperation_material AND (sort IN (20,21,22,23,24) OR menu_name IN ('提交调整','工序调价及费用','审核及驳回调整','加工进度','转采购')))
          OR (parent_id=@stock_warning AND (sort IN (20) OR menu_name IN ('预警转采购')))
          OR (parent_id=@supply_fabric_quality AND (sort IN (20) OR menu_name IN ('检验统计')))
          OR (parent_id=@supply_accessory_quality AND (sort IN (20) OR menu_name IN ('检验统计')))))=0
      AND (SELECT COUNT(*) FROM menu WHERE parent_id BETWEEN m.last_id+1 AND m.last_id+85 OR context_menu_id BETWEEN m.last_id+1 AND m.last_id+85)=0
      AND (SELECT COUNT(*) FROM role_menu WHERE menu_id BETWEEN m.last_id+1 AND m.last_id+85)=0
      AND (SELECT COUNT(*) FROM role_data_scope WHERE deleted=0 AND data_scope_type IN (772,773))=0
      AND (SELECT COUNT(*) FROM role_field_permission WHERE deleted=0 AND (resource_code REGEXP '^(orderTask|finishedInspection|materialPricing|qualityPlan)'
          OR (resource_code IN ('cooperationProcess','cooperationMaterial') AND field_code IN (
              'adjustmentReason','contractText','craftName','craftPrice','installmentDate','installmentAmount',
              'installmentNote','adjustmentStatus','adjustmentTime'))
          OR (resource_code='cooperationMaterial' AND field_code IN (
              'issuedQty','returnedQty','receivedQty','purchasedQty','availablePurchaseQty'))
          OR (resource_code REGEXP '^(fabric|accessory)PurchaseLine(Create)?$' AND field_code='processingLineId')
          OR (resource_code='stockWarning' AND field_code IN (
              'transitQuantity','draftQuantity','suggestedQuantity','purchaseHistory'))
          OR (resource_code REGEXP '^supply(Fabric|Accessory)Quality(Create)?$' AND field_code IN (
              'qualityCustomerId','tests','testName','testUnit','testMin','testMax','testValue','testResult',
              'qualityPlanId','qualityPlanName','qualityRequirement','qualityTolerance','qualityDate'))
          OR (resource_code REGEXP '^supplyFabricQuality(Create)?$' AND field_code IN ('dyeLot','shade','deltaE'))))=0
      AND (SELECT COUNT(*) FROM user_direct_permission WHERE menu_id BETWEEN m.last_id+1 AND m.last_id+85
          OR (deleted=0 AND (data_scope_type IN (772,773) OR resource_code REGEXP '^(orderTask|finishedInspection|materialPricing|qualityPlan)'
          OR (resource_code IN ('cooperationProcess','cooperationMaterial') AND field_code IN (
              'adjustmentReason','contractText','craftName','craftPrice','installmentDate','installmentAmount',
              'installmentNote','adjustmentStatus','adjustmentTime'))
          OR (resource_code='cooperationMaterial' AND field_code IN (
              'issuedQty','returnedQty','receivedQty','purchasedQty','availablePurchaseQty'))
          OR (resource_code REGEXP '^(fabric|accessory)PurchaseLine(Create)?$' AND field_code='processingLineId')
          OR (resource_code='stockWarning' AND field_code IN (
              'transitQuantity','draftQuantity','suggestedQuantity','purchaseHistory'))
          OR (resource_code REGEXP '^supply(Fabric|Accessory)Quality(Create)?$' AND field_code IN (
              'qualityCustomerId','tests','testName','testUnit','testMin','testMax','testValue','testResult',
              'qualityPlanId','qualityPlanName','qualityRequirement','qualityTolerance','qualityDate'))
          OR (resource_code REGEXP '^supplyFabricQuality(Create)?$' AND field_code IN ('dyeLot','shade','deltaE')))))=0
      AND (SELECT COUNT(*) FROM open_endpoint WHERE route REGEXP CONCAT(
              '/(openapi|admin)/(order/task|quality/(finished|plan)|material/pricing|',
              'pageFields/(orderTask|finishedInspection|materialPricing|qualityPlan)|',
              'cooperation/(process|material)/([^/]+/)?adjustments|cooperation/material/[^/]+/progress|',
              'order/(fabric|accessory)-purchase/warnings|supply/(Fabric|Accessory)Quality/statistics)(/|$)'))=0
      AND (SELECT COUNT(*) FROM support_page_design WHERE resource_code IN ('orderTask','finishedInspection','materialPricing','qualityPlan'))=0
);

-- 订单任务与审批待办
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,path,component,icon,perms_type,create_by,update_by)
VALUES (@menu_id,'ORDER_TASK','订单任务与审批待办',2,@order_production_root,15,'/business/tasks/list','/business/tasks/list.vue','ProfileOutlined',1,1,1);
SET @business_page = @menu_id;
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','查询',3,@business_page,1,'order:task:query','order:task:query',@business_page,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','新增',3,@business_page,2,'order:task:add','order:task:add',@business_page,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','修改',3,@business_page,3,'order:task:update','order:task:update',@business_page,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','指派与改派',3,@business_page,4,'order:task:assign','order:task:assign',@business_page,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','接收',3,@business_page,5,'order:task:receive','order:task:receive',@business_page,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','完成',3,@business_page,6,'order:task:complete','order:task:complete',@business_page,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','撤销',3,@business_page,7,'order:task:cancel','order:task:cancel',@business_page,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','催办',3,@business_page,8,'order:task:remind','order:task:remind',@business_page,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','导入动态字段',3,@business_page,9,'order:task:import','order:task:import',@business_page,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','导出',3,@business_page,10,'order:task:export','order:task:export',@business_page,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','变更记录',3,@business_page,11,'order:task:history','order:task:history',@business_page,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','编辑页面',3,@business_page,200,'design:orderTask:edit','design:orderTask:edit',@business_page,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','字段管理',3,@business_page,201,'design:orderTask:fields','design:orderTask:fields',@business_page,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','布局管理',3,@business_page,202,'design:orderTask:layout','design:orderTask:layout',@business_page,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','必填管理',3,@business_page,203,'design:orderTask:required','design:orderTask:required',@business_page,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','按钮管理',3,@business_page,204,'design:orderTask:buttons','design:orderTask:buttons',@business_page,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','删除动态字段',3,@business_page,206,'design:orderTask:remove','design:orderTask:remove',@business_page,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','发布页面',3,@business_page,207,'design:orderTask:publish','design:orderTask:publish',@business_page,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','调用 Webhook',3,@business_page,208,'design:orderTask:webhook','design:orderTask:webhook',@business_page,1,1,1);

-- 成品检验单
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,path,component,icon,perms_type,create_by,update_by)
VALUES (@menu_id,'FINISHED_INSPECTION','成品检验单',2,@quality_inspection_root,40,'/business/quality/finished/list','/business/quality/finished/list.vue','FileSearchOutlined',1,1,1);
SET @business_page = @menu_id;
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','查询',3,@business_page,1,'quality:finished:query','quality:finished:query',@business_page,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','新增',3,@business_page,2,'quality:finished:add','quality:finished:add',@business_page,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','修改',3,@business_page,3,'quality:finished:update','quality:finished:update',@business_page,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','审核',3,@business_page,4,'quality:finished:approve','quality:finished:approve',@business_page,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','反审核',3,@business_page,5,'quality:finished:unapprove','quality:finished:unapprove',@business_page,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','作废',3,@business_page,6,'quality:finished:void','quality:finished:void',@business_page,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','复检',3,@business_page,7,'quality:finished:recheck','quality:finished:recheck',@business_page,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','导入动态字段',3,@business_page,8,'quality:finished:import','quality:finished:import',@business_page,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','导出',3,@business_page,9,'quality:finished:export','quality:finished:export',@business_page,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','变更记录',3,@business_page,10,'quality:finished:history','quality:finished:history',@business_page,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','编辑页面',3,@business_page,200,'design:finishedInspection:edit','design:finishedInspection:edit',@business_page,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','字段管理',3,@business_page,201,'design:finishedInspection:fields','design:finishedInspection:fields',@business_page,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','布局管理',3,@business_page,202,'design:finishedInspection:layout','design:finishedInspection:layout',@business_page,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','必填管理',3,@business_page,203,'design:finishedInspection:required','design:finishedInspection:required',@business_page,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','按钮管理',3,@business_page,204,'design:finishedInspection:buttons','design:finishedInspection:buttons',@business_page,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','明细列管理',3,@business_page,205,'design:finishedInspection:rows','design:finishedInspection:rows',@business_page,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','删除动态字段',3,@business_page,206,'design:finishedInspection:remove','design:finishedInspection:remove',@business_page,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','发布页面',3,@business_page,207,'design:finishedInspection:publish','design:finishedInspection:publish',@business_page,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','调用 Webhook',3,@business_page,208,'design:finishedInspection:webhook','design:finishedInspection:webhook',@business_page,1,1,1);

-- 阶梯损耗与采购价
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,path,component,icon,perms_type,create_by,update_by)
VALUES (@menu_id,'MATERIAL_PRICING','阶梯损耗与采购价',2,@material_root,50,'/business/material/pricing/list','/business/material/pricing/list.vue','CalculatorOutlined',1,1,1);
SET @business_page = @menu_id;
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','查询',3,@business_page,1,'material:pricing:query','material:pricing:query',@business_page,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','新增',3,@business_page,2,'material:pricing:add','material:pricing:add',@business_page,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','修改',3,@business_page,3,'material:pricing:update','material:pricing:update',@business_page,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','审核',3,@business_page,4,'material:pricing:approve','material:pricing:approve',@business_page,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','停用',3,@business_page,5,'material:pricing:disable','material:pricing:disable',@business_page,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','调价',3,@business_page,6,'material:pricing:adjust','material:pricing:adjust',@business_page,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','导入动态字段',3,@business_page,7,'material:pricing:import','material:pricing:import',@business_page,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','导出',3,@business_page,8,'material:pricing:export','material:pricing:export',@business_page,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','历史采购价',3,@business_page,9,'material:pricing:history','material:pricing:history',@business_page,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','编辑页面',3,@business_page,200,'design:materialPricing:edit','design:materialPricing:edit',@business_page,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','字段管理',3,@business_page,201,'design:materialPricing:fields','design:materialPricing:fields',@business_page,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','布局管理',3,@business_page,202,'design:materialPricing:layout','design:materialPricing:layout',@business_page,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','必填管理',3,@business_page,203,'design:materialPricing:required','design:materialPricing:required',@business_page,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','按钮管理',3,@business_page,204,'design:materialPricing:buttons','design:materialPricing:buttons',@business_page,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','删除动态字段',3,@business_page,206,'design:materialPricing:remove','design:materialPricing:remove',@business_page,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','发布页面',3,@business_page,207,'design:materialPricing:publish','design:materialPricing:publish',@business_page,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','调用 Webhook',3,@business_page,208,'design:materialPricing:webhook','design:materialPricing:webhook',@business_page,1,1,1);

-- 品质参数与抽检方案
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,path,component,icon,perms_type,create_by,update_by)
VALUES (@menu_id,'QUALITY_PLAN','品质参数与抽检方案',2,@quality_root,20,'/business/quality/plan/list','/business/quality/plan/list.vue','SafetyCertificateOutlined',1,1,1);
SET @business_page = @menu_id;
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','查询',3,@business_page,1,'quality:plan:query','quality:plan:query',@business_page,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','新增',3,@business_page,2,'quality:plan:add','quality:plan:add',@business_page,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','修改',3,@business_page,3,'quality:plan:update','quality:plan:update',@business_page,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','发布方案',3,@business_page,4,'quality:plan:publish','quality:plan:publish',@business_page,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','导入动态字段',3,@business_page,5,'quality:plan:import','quality:plan:import',@business_page,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','导出',3,@business_page,6,'quality:plan:export','quality:plan:export',@business_page,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','变更记录',3,@business_page,7,'quality:plan:history','quality:plan:history',@business_page,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','编辑页面',3,@business_page,200,'design:qualityPlan:edit','design:qualityPlan:edit',@business_page,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','字段管理',3,@business_page,201,'design:qualityPlan:fields','design:qualityPlan:fields',@business_page,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','布局管理',3,@business_page,202,'design:qualityPlan:layout','design:qualityPlan:layout',@business_page,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','必填管理',3,@business_page,203,'design:qualityPlan:required','design:qualityPlan:required',@business_page,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','按钮管理',3,@business_page,204,'design:qualityPlan:buttons','design:qualityPlan:buttons',@business_page,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','删除动态字段',3,@business_page,206,'design:qualityPlan:remove','design:qualityPlan:remove',@business_page,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','发布页面',3,@business_page,207,'design:qualityPlan:publish','design:qualityPlan:publish',@business_page,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','调用 Webhook',3,@business_page,208,'design:qualityPlan:webhook','design:qualityPlan:webhook',@business_page,1,1,1);

-- 外协加工单
SET @business_page = @cooperation_process;
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','提交调整',3,@business_page,20,'cooperation:process:adjust','cooperation:process:adjust',@business_page,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','工序调价及费用',3,@business_page,21,'cooperation:process:price','cooperation:process:price',@business_page,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','审核及驳回调整',3,@business_page,22,'cooperation:process:approveAdjustment','cooperation:process:approveAdjustment',@business_page,1,1,1);

-- 物料加工单
SET @business_page = @cooperation_material;
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','提交调整',3,@business_page,20,'cooperation:material:adjust','cooperation:material:adjust',@business_page,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','工序调价及费用',3,@business_page,21,'cooperation:material:price','cooperation:material:price',@business_page,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','审核及驳回调整',3,@business_page,22,'cooperation:material:approveAdjustment','cooperation:material:approveAdjustment',@business_page,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','加工进度',3,@business_page,23,'cooperation:material:progress','cooperation:material:progress',@business_page,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','转采购',3,@business_page,24,'cooperation:material:purchase','cooperation:material:purchase',@business_page,1,1,1);

-- 库存预警
SET @business_page = @stock_warning;
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','预警转采购',3,@business_page,20,'stock:warning:purchase','stock:warning:purchase',@business_page,1,1,1);

-- 面料检验单
SET @business_page = @supply_fabric_quality;
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','检验统计',3,@business_page,20,'supply:fabricquality:statistics','supply:fabricquality:statistics',@business_page,1,1,1);

-- 辅料检验单
SET @business_page = @supply_accessory_quality;
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','检验统计',3,@business_page,20,'supply:accessoryquality:statistics','supply:accessoryquality:statistics',@business_page,1,1,1);
COMMIT;
