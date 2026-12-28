-- V20261228.101 依赖 .100。在 10 个原页面下追加 15 个执行权限，不修改原菜单、布局和授权。
-- 停写备份，先执行 checks/自动执行权限_菜单核对.sql。严格模式，同一连接执行，遇错立即停止并回滚。
START TRANSACTION;
SET @mps_order = (SELECT p.id FROM menu p JOIN menu a ON a.parent_id=p.id AND a.context_menu_id=p.id
    WHERE p.menu_no='MPS_ORDER' AND p.menu_type=2 AND p.disabled_flag=0 AND p.visible_flag=1 AND p.deleted=0
      AND p.path='/business/mps/order/list' AND p.component='/business/mps/order/list.vue'
      AND a.menu_type=3 AND a.deleted=0 AND a.disabled_flag=0 AND a.perms_type=1
      AND a.api_perms='mps:order:query' AND a.web_perms=a.api_perms);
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
SET @fabric_requisition = (SELECT p.id FROM menu p JOIN menu a ON a.parent_id=p.id AND a.context_menu_id=p.id
    WHERE p.menu_no='FABRIC_REQUISITION' AND p.menu_type=2 AND p.disabled_flag=0 AND p.visible_flag=1 AND p.deleted=0
      AND p.path='/business/order/fabric-requisition/list' AND p.component='/business/order/fabric-requisition/list.vue'
      AND a.menu_type=3 AND a.deleted=0 AND a.disabled_flag=0 AND a.perms_type=1
      AND a.api_perms='order:fabricrequisition:query' AND a.web_perms=a.api_perms);
SET @supply_fabric_delivery = (SELECT p.id FROM menu p JOIN menu a ON a.parent_id=p.id AND a.context_menu_id=p.id
    WHERE p.menu_no='SUPPLY_FABRIC_DELIVERY' AND p.menu_type=2 AND p.disabled_flag=0 AND p.visible_flag=1 AND p.deleted=0
      AND p.path='/business/supply/fabric-delivery/list' AND p.component='/business/supply/fabric-delivery/list.vue'
      AND a.menu_type=3 AND a.deleted=0 AND a.disabled_flag=0 AND a.perms_type=1
      AND a.api_perms='supply:fabricdelivery:query' AND a.web_perms=a.api_perms);
SET @supply_fabric_quality = (SELECT p.id FROM menu p JOIN menu a ON a.parent_id=p.id AND a.context_menu_id=p.id
    WHERE p.menu_no='SUPPLY_FABRIC_QUALITY' AND p.menu_type=2 AND p.disabled_flag=0 AND p.visible_flag=1 AND p.deleted=0
      AND p.path='/business/supply/fabric-quality/list' AND p.component='/business/supply/fabric-quality/list.vue'
      AND a.menu_type=3 AND a.deleted=0 AND a.disabled_flag=0 AND a.perms_type=1
      AND a.api_perms='supply:fabricquality:query' AND a.web_perms=a.api_perms);
SET @accessory_requisition = (SELECT p.id FROM menu p JOIN menu a ON a.parent_id=p.id AND a.context_menu_id=p.id
    WHERE p.menu_no='ACCESSORY_REQUISITION' AND p.menu_type=2 AND p.disabled_flag=0 AND p.visible_flag=1 AND p.deleted=0
      AND p.path='/business/order/accessory-requisition/list' AND p.component='/business/order/accessory-requisition/list.vue'
      AND a.menu_type=3 AND a.deleted=0 AND a.disabled_flag=0 AND a.perms_type=1
      AND a.api_perms='order:accessoryrequisition:query' AND a.web_perms=a.api_perms);
SET @supply_accessory_delivery = (SELECT p.id FROM menu p JOIN menu a ON a.parent_id=p.id AND a.context_menu_id=p.id
    WHERE p.menu_no='SUPPLY_ACCESSORY_DELIVERY' AND p.menu_type=2 AND p.disabled_flag=0 AND p.visible_flag=1 AND p.deleted=0
      AND p.path='/business/supply/accessory-delivery/list' AND p.component='/business/supply/accessory-delivery/list.vue'
      AND a.menu_type=3 AND a.deleted=0 AND a.disabled_flag=0 AND a.perms_type=1
      AND a.api_perms='supply:accessorydelivery:query' AND a.web_perms=a.api_perms);
SET @supply_accessory_quality = (SELECT p.id FROM menu p JOIN menu a ON a.parent_id=p.id AND a.context_menu_id=p.id
    WHERE p.menu_no='SUPPLY_ACCESSORY_QUALITY' AND p.menu_type=2 AND p.disabled_flag=0 AND p.visible_flag=1 AND p.deleted=0
      AND p.path='/business/supply/accessory-quality/list' AND p.component='/business/supply/accessory-quality/list.vue'
      AND a.menu_type=3 AND a.deleted=0 AND a.disabled_flag=0 AND a.perms_type=1
      AND a.api_perms='supply:accessoryquality:query' AND a.web_perms=a.api_perms);
SET @supply_quality = (SELECT p.id FROM menu p JOIN menu a ON a.parent_id=p.id AND a.context_menu_id=p.id
    WHERE p.menu_no='SUPPLY_QUALITY' AND p.menu_type=2 AND p.disabled_flag=0 AND p.visible_flag=1 AND p.deleted=0
      AND p.path='/business/supply/quality/list' AND p.component='/business/supply/quality/list.vue'
      AND a.menu_type=3 AND a.deleted=0 AND a.disabled_flag=0 AND a.perms_type=1
      AND a.api_perms='supply:quality:query' AND a.web_perms=a.api_perms);

-- 前序菜单缺失、位置或操作键重复、主键存在旧引用或销售接口已授权时，首条插入因空主键失败。
SET @menu_id = (
    SELECT m.last_id FROM (
        SELECT COALESCE(MAX(id),0) AS last_id,
            COUNT(CASE WHEN CONCAT_WS(',',web_perms,api_perms) REGEXP CONCAT(
              '(^|,)[[:space:]]*(',
              'mps:order:suit|mps:order:autoGenerate|',
              'sales:order:autoAllocate|',
              'order:materialplan:autoHold|order:materialplan:autoTransit|order:materialplan:autoPurchase|',
              'order:fabricrequisition:autoPurchase|',
              'supply:fabricdelivery:autoReceipt|',
              'supply:fabricquality:autoInbound|supply:fabricquality:autoReturn|',
              'order:accessoryrequisition:autoPurchase|',
              'supply:accessorydelivery:autoReceipt|',
              'supply:accessoryquality:autoInbound|supply:accessoryquality:autoReturn|',
              'supply:quality:autoInbound',
              ')[[:space:]]*(,|$)') THEN 1 END) AS conflicts
        FROM menu
    ) m
    WHERE m.conflicts=0
      AND (SELECT COUNT(*) FROM menu WHERE menu_no='BUSINESS_AUTOMATION' AND menu_type=2 AND deleted=0
           AND visible_flag=1 AND disabled_flag=0 AND path='/business/automation/list'
           AND component='/business/automation/list.vue')=1
      AND @mps_order IS NOT NULL
      AND @sales_order IS NOT NULL
      AND @material_plan IS NOT NULL
      AND @fabric_requisition IS NOT NULL
      AND @supply_fabric_delivery IS NOT NULL
      AND @supply_fabric_quality IS NOT NULL
      AND @accessory_requisition IS NOT NULL
      AND @supply_accessory_delivery IS NOT NULL
      AND @supply_accessory_quality IS NOT NULL
      AND @supply_quality IS NOT NULL
      AND (SELECT COUNT(*) FROM menu WHERE deleted=0 AND (
             (parent_id=@mps_order AND (sort IN (22,23) OR menu_name IN ('按子款下达','审核联动下达')))
          OR (parent_id=@sales_order AND (sort IN (33) OR menu_name IN ('审核自动配货')))
          OR (parent_id=@material_plan AND (sort IN (32,33,34) OR menu_name IN ('自动抵扣库存','自动抵扣在途','审核自动转采购')))
          OR (parent_id=@fabric_requisition AND (sort IN (30) OR menu_name IN ('审核自动转采购')))
          OR (parent_id=@supply_fabric_delivery AND (sort IN (30) OR menu_name IN ('审核自动生成收货单')))
          OR (parent_id=@supply_fabric_quality AND (sort IN (32,33) OR menu_name IN ('质检合格自动入库','审核自动生成退货单')))
          OR (parent_id=@accessory_requisition AND (sort IN (30) OR menu_name IN ('审核自动转采购')))
          OR (parent_id=@supply_accessory_delivery AND (sort IN (30) OR menu_name IN ('审核自动生成收货单')))
          OR (parent_id=@supply_accessory_quality AND (sort IN (32,33) OR menu_name IN ('质检合格自动入库','审核自动生成退货单')))
          OR (parent_id=@supply_quality AND (sort IN (30) OR menu_name IN ('质检合格自动入库')))))=0
      AND (SELECT COUNT(*) FROM menu WHERE parent_id BETWEEN m.last_id+1 AND m.last_id+15
           OR context_menu_id BETWEEN m.last_id+1 AND m.last_id+15)=0
      AND (SELECT COUNT(*) FROM role_menu WHERE menu_id BETWEEN m.last_id+1 AND m.last_id+15)=0
      AND (SELECT COUNT(*) FROM user_direct_permission WHERE menu_id BETWEEN m.last_id+1 AND m.last_id+15)=0
      AND (SELECT COUNT(*) FROM open_endpoint WHERE route REGEXP '/(openapi|admin)/sales/order/(adjust|[^/]+/production)(/|$)')=0
);

SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','按子款下达',3,@mps_order,22,'mps:order:suit','mps:order:suit',@mps_order,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','审核联动下达',3,@mps_order,23,'mps:order:autoGenerate','mps:order:autoGenerate',@mps_order,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','审核自动配货',3,@sales_order,33,'sales:order:autoAllocate','sales:order:autoAllocate',@sales_order,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','自动抵扣库存',3,@material_plan,32,'order:materialplan:autoHold','order:materialplan:autoHold',@material_plan,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','自动抵扣在途',3,@material_plan,33,'order:materialplan:autoTransit','order:materialplan:autoTransit',@material_plan,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','审核自动转采购',3,@material_plan,34,'order:materialplan:autoPurchase','order:materialplan:autoPurchase',@material_plan,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','审核自动转采购',3,@fabric_requisition,30,'order:fabricrequisition:autoPurchase','order:fabricrequisition:autoPurchase',@fabric_requisition,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','审核自动生成收货单',3,@supply_fabric_delivery,30,'supply:fabricdelivery:autoReceipt','supply:fabricdelivery:autoReceipt',@supply_fabric_delivery,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','质检合格自动入库',3,@supply_fabric_quality,32,'supply:fabricquality:autoInbound','supply:fabricquality:autoInbound',@supply_fabric_quality,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','审核自动生成退货单',3,@supply_fabric_quality,33,'supply:fabricquality:autoReturn','supply:fabricquality:autoReturn',@supply_fabric_quality,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','审核自动转采购',3,@accessory_requisition,30,'order:accessoryrequisition:autoPurchase','order:accessoryrequisition:autoPurchase',@accessory_requisition,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','审核自动生成收货单',3,@supply_accessory_delivery,30,'supply:accessorydelivery:autoReceipt','supply:accessorydelivery:autoReceipt',@supply_accessory_delivery,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','质检合格自动入库',3,@supply_accessory_quality,32,'supply:accessoryquality:autoInbound','supply:accessoryquality:autoInbound',@supply_accessory_quality,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','审核自动生成退货单',3,@supply_accessory_quality,33,'supply:accessoryquality:autoReturn','supply:accessoryquality:autoReturn',@supply_accessory_quality,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','质检合格自动入库',3,@supply_quality,30,'supply:quality:autoInbound','supply:quality:autoInbound',@supply_quality,1,1,1);
COMMIT;
