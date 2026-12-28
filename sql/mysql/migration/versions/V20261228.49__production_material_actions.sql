-- V20261228.49 在 .48 后，按 .42 的目录结构新增 2 个目录、7 个页面及 114 个操作点。
-- 停写备份后先运行 checks/生产制单与物料协同_菜单核对.sql。同一连接严格模式，遇错立即停止并回滚，不重复执行。
-- 不改动旧菜单或授权。生产订单转单权限沿用 .26，不再新增。
START TRANSACTION;
SET @supply_bom_root = (SELECT id FROM menu WHERE menu_no='SUPPLY_BOM_ROOT' AND menu_type=1 AND deleted=0 AND disabled_flag=0 AND visible_flag=1);
SET @material_fabric_root = (SELECT id FROM menu WHERE menu_no='MATERIAL_FABRIC_ROOT' AND menu_type=1 AND deleted=0 AND disabled_flag=0 AND visible_flag=1);
SET @material_accessory_root = (SELECT id FROM menu WHERE menu_no='MATERIAL_ACCESSORY_ROOT' AND menu_type=1 AND deleted=0 AND disabled_flag=0 AND visible_flag=1);
SET @finance_payable_root = (SELECT id FROM menu WHERE menu_no='FINANCE_PAYABLE_ROOT' AND menu_type=1 AND deleted=0 AND disabled_flag=0 AND visible_flag=1);
SET @material_stock_root = (SELECT id FROM menu WHERE menu_no='MATERIAL_STOCK_ROOT' AND menu_type=1 AND deleted=0 AND disabled_flag=0 AND visible_flag=1);
SET @basic_root = (SELECT id FROM menu WHERE menu_no='BASIC_ROOT' AND menu_type=1 AND deleted=0 AND disabled_flag=0 AND visible_flag=1);

-- 主键区间不得关联遗留授权或孤立子菜单。功能键、位置或上级冲突时不分配主键，首条插入即失败。
SET @menu_id = (
    SELECT m.last_id FROM (
        SELECT COALESCE(MAX(id), 0) AS last_id,
               COUNT(CASE WHEN menu_no IN ('DATA_CENTER_ROOT','DATA_MATERIAL_REPORT_ROOT','MPS_ORDER','NOTICE_FABRIC','NOTICE_ACCESSORY','FINANCE_PREPAYMENT','PURCHASE_PROGRESS','STOCK_MATERIAL_MONTH','BASIC_WORKDAY')
               OR path REGEXP '^/business/(mps/order|notice/(fabric|accessory)|finance/prepayment|progress|stock/material-month|workday)(/|$)'
               OR component REGEXP '^/business/(mps/order|notice/(fabric|accessory)|finance/prepayment|progress|stock/material-month|workday)(/|$)'
               OR CONCAT_WS(',',web_perms,api_perms) REGEXP CONCAT(
                   '(^|,)[[:space:]]*(mps:order|notice:(fabric|accessory)|finance:prepayment|order:purchaseprogress|',
                   'stock:materialMonth|basic:workday|design:(mpsOrder|noticeFabric|noticeAccessory|financePrepayment|workday)):')
               THEN 1 END) AS conflicts
        FROM menu
    ) m
    WHERE m.conflicts=0
      AND @supply_bom_root IS NOT NULL
      AND @material_fabric_root IS NOT NULL
      AND @material_accessory_root IS NOT NULL
      AND @finance_payable_root IS NOT NULL
      AND @material_stock_root IS NOT NULL
      AND @basic_root IS NOT NULL
      AND (SELECT COUNT(*) FROM menu WHERE deleted=0 AND menu_type IN (1,2) AND (
             (parent_id=0 AND (sort=55 OR menu_name='数据中心'))
          OR (parent_id=@supply_bom_root AND (sort=5 OR menu_name='生产制单'))
          OR (parent_id=@material_fabric_root AND (sort=50 OR menu_name='面料领料通知单'))
          OR (parent_id=@material_accessory_root AND (sort=40 OR menu_name='辅料领料通知单'))
          OR (parent_id=@finance_payable_root AND (sort=55 OR menu_name='预付款单'))
          OR (parent_id=@material_stock_root AND (sort=35 OR menu_name='物料月结报表'))
          OR (parent_id=@basic_root AND (sort=170 OR menu_name='年月周工作日历'))))=0
      AND (SELECT COUNT(*) FROM menu WHERE parent_id BETWEEN m.last_id+1 AND m.last_id+123 OR context_menu_id BETWEEN m.last_id+1 AND m.last_id+123)=0
      AND (SELECT COUNT(*) FROM role_menu WHERE menu_id BETWEEN m.last_id+1 AND m.last_id+123)=0
      AND (SELECT COUNT(*) FROM role_data_scope WHERE deleted=0 AND data_scope_type IN (768,769,770,771))=0
      AND (SELECT COUNT(*) FROM role_field_permission WHERE deleted=0 AND resource_code REGEXP '^(mpsOrder|noticeFabric|noticeAccessory|financePrepayment|workday|purchaseProgress|purchaseTrace|stockMaterialMonth)')=0
      AND (SELECT COUNT(*) FROM user_direct_permission WHERE menu_id BETWEEN m.last_id+1 AND m.last_id+123 OR (deleted=0 AND (data_scope_type IN (768,769,770,771) OR resource_code REGEXP '^(mpsOrder|noticeFabric|noticeAccessory|financePrepayment|workday|purchaseProgress|purchaseTrace|stockMaterialMonth)')))=0
      AND (SELECT COUNT(*) FROM open_endpoint WHERE route REGEXP '/(openapi|admin)/(mps/order|notice/(fabric|accessory)|finance/prepayment|order/purchase-progress|stock/material-month|workday|pageFields/(mpsOrder|noticeFabric|noticeAccessory|financePrepayment|workday))(/|$)')=0
      AND (SELECT COUNT(*) FROM support_page_design WHERE resource_code IN ('mpsOrder','noticeFabric','noticeAccessory','financePrepayment','workday'))=0
);

SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,icon,perms_type,create_by,update_by)
VALUES (@menu_id,'DATA_CENTER_ROOT','数据中心',1,0,55,'BarChartOutlined',1,1,1);
SET @data_center_root = @menu_id;

SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,icon,perms_type,create_by,update_by)
VALUES (@menu_id,'DATA_MATERIAL_REPORT_ROOT','物料报表',1,@data_center_root,10,'FileSearchOutlined',1,1,1);
SET @data_material_report_root = @menu_id;

-- 生产制单
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,path,component,icon,perms_type,create_by,update_by)
VALUES (@menu_id,'MPS_ORDER','生产制单',2,@supply_bom_root,5,'/business/mps/order/list','/business/mps/order/list.vue','FileTextOutlined',1,1,1);
SET @business_page = @menu_id;
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','查询',3,@business_page,1,'mps:order:query','mps:order:query',@business_page,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','新建',3,@business_page,2,'mps:order:add','mps:order:add',@business_page,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','编辑',3,@business_page,3,'mps:order:update','mps:order:update',@business_page,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','审核',3,@business_page,4,'mps:order:approve','mps:order:approve',@business_page,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','反审核',3,@business_page,5,'mps:order:unapprove','mps:order:unapprove',@business_page,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','作废',3,@business_page,6,'mps:order:void','mps:order:void',@business_page,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','删除',3,@business_page,7,'mps:order:delete','mps:order:delete',@business_page,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','承接生产订单',3,@business_page,8,'mps:order:transfer','mps:order:transfer',@business_page,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','导入动态字段',3,@business_page,9,'mps:order:import','mps:order:import',@business_page,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','导出',3,@business_page,10,'mps:order:export','mps:order:export',@business_page,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','变更记录',3,@business_page,11,'mps:order:history','mps:order:history',@business_page,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','编辑页面',3,@business_page,200,'design:mpsOrder:edit','design:mpsOrder:edit',@business_page,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','字段管理',3,@business_page,201,'design:mpsOrder:fields','design:mpsOrder:fields',@business_page,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','布局管理',3,@business_page,202,'design:mpsOrder:layout','design:mpsOrder:layout',@business_page,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','必填管理',3,@business_page,203,'design:mpsOrder:required','design:mpsOrder:required',@business_page,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','按钮管理',3,@business_page,204,'design:mpsOrder:buttons','design:mpsOrder:buttons',@business_page,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','明细列管理',3,@business_page,205,'design:mpsOrder:rows','design:mpsOrder:rows',@business_page,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','删除动态字段',3,@business_page,206,'design:mpsOrder:remove','design:mpsOrder:remove',@business_page,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','发布页面',3,@business_page,207,'design:mpsOrder:publish','design:mpsOrder:publish',@business_page,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','调用 Webhook',3,@business_page,208,'design:mpsOrder:webhook','design:mpsOrder:webhook',@business_page,1,1,1);

-- 面料领料通知单
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,path,component,icon,perms_type,create_by,update_by)
VALUES (@menu_id,'NOTICE_FABRIC','面料领料通知单',2,@material_fabric_root,50,'/business/notice/fabric/list','/business/notice/fabric/list.vue','FileTextOutlined',1,1,1);
SET @business_page = @menu_id;
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','查询',3,@business_page,1,'notice:fabric:query','notice:fabric:query',@business_page,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','新建',3,@business_page,2,'notice:fabric:add','notice:fabric:add',@business_page,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','编辑',3,@business_page,3,'notice:fabric:update','notice:fabric:update',@business_page,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','审核',3,@business_page,4,'notice:fabric:approve','notice:fabric:approve',@business_page,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','反审核',3,@business_page,5,'notice:fabric:unapprove','notice:fabric:unapprove',@business_page,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','作废',3,@business_page,6,'notice:fabric:void','notice:fabric:void',@business_page,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','删除',3,@business_page,7,'notice:fabric:delete','notice:fabric:delete',@business_page,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','配库',3,@business_page,8,'notice:fabric:allocate','notice:fabric:allocate',@business_page,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','取消配库',3,@business_page,9,'notice:fabric:release','notice:fabric:release',@business_page,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','转领料',3,@business_page,10,'notice:fabric:transfer','notice:fabric:transfer',@business_page,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','导入',3,@business_page,11,'notice:fabric:import','notice:fabric:import',@business_page,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','导出',3,@business_page,12,'notice:fabric:export','notice:fabric:export',@business_page,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','变更记录',3,@business_page,13,'notice:fabric:history','notice:fabric:history',@business_page,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','编辑页面',3,@business_page,200,'design:noticeFabric:edit','design:noticeFabric:edit',@business_page,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','字段管理',3,@business_page,201,'design:noticeFabric:fields','design:noticeFabric:fields',@business_page,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','布局管理',3,@business_page,202,'design:noticeFabric:layout','design:noticeFabric:layout',@business_page,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','必填管理',3,@business_page,203,'design:noticeFabric:required','design:noticeFabric:required',@business_page,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','按钮管理',3,@business_page,204,'design:noticeFabric:buttons','design:noticeFabric:buttons',@business_page,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','明细列管理',3,@business_page,205,'design:noticeFabric:rows','design:noticeFabric:rows',@business_page,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','删除动态字段',3,@business_page,206,'design:noticeFabric:remove','design:noticeFabric:remove',@business_page,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','发布页面',3,@business_page,207,'design:noticeFabric:publish','design:noticeFabric:publish',@business_page,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','调用 Webhook',3,@business_page,208,'design:noticeFabric:webhook','design:noticeFabric:webhook',@business_page,1,1,1);

-- 辅料领料通知单
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,path,component,icon,perms_type,create_by,update_by)
VALUES (@menu_id,'NOTICE_ACCESSORY','辅料领料通知单',2,@material_accessory_root,40,'/business/notice/accessory/list','/business/notice/accessory/list.vue','FileTextOutlined',1,1,1);
SET @business_page = @menu_id;
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','查询',3,@business_page,1,'notice:accessory:query','notice:accessory:query',@business_page,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','新建',3,@business_page,2,'notice:accessory:add','notice:accessory:add',@business_page,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','编辑',3,@business_page,3,'notice:accessory:update','notice:accessory:update',@business_page,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','审核',3,@business_page,4,'notice:accessory:approve','notice:accessory:approve',@business_page,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','反审核',3,@business_page,5,'notice:accessory:unapprove','notice:accessory:unapprove',@business_page,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','作废',3,@business_page,6,'notice:accessory:void','notice:accessory:void',@business_page,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','删除',3,@business_page,7,'notice:accessory:delete','notice:accessory:delete',@business_page,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','配库',3,@business_page,8,'notice:accessory:allocate','notice:accessory:allocate',@business_page,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','取消配库',3,@business_page,9,'notice:accessory:release','notice:accessory:release',@business_page,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','转领料',3,@business_page,10,'notice:accessory:transfer','notice:accessory:transfer',@business_page,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','导入',3,@business_page,11,'notice:accessory:import','notice:accessory:import',@business_page,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','导出',3,@business_page,12,'notice:accessory:export','notice:accessory:export',@business_page,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','变更记录',3,@business_page,13,'notice:accessory:history','notice:accessory:history',@business_page,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','编辑页面',3,@business_page,200,'design:noticeAccessory:edit','design:noticeAccessory:edit',@business_page,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','字段管理',3,@business_page,201,'design:noticeAccessory:fields','design:noticeAccessory:fields',@business_page,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','布局管理',3,@business_page,202,'design:noticeAccessory:layout','design:noticeAccessory:layout',@business_page,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','必填管理',3,@business_page,203,'design:noticeAccessory:required','design:noticeAccessory:required',@business_page,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','按钮管理',3,@business_page,204,'design:noticeAccessory:buttons','design:noticeAccessory:buttons',@business_page,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','明细列管理',3,@business_page,205,'design:noticeAccessory:rows','design:noticeAccessory:rows',@business_page,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','删除动态字段',3,@business_page,206,'design:noticeAccessory:remove','design:noticeAccessory:remove',@business_page,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','发布页面',3,@business_page,207,'design:noticeAccessory:publish','design:noticeAccessory:publish',@business_page,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','调用 Webhook',3,@business_page,208,'design:noticeAccessory:webhook','design:noticeAccessory:webhook',@business_page,1,1,1);

-- 预付款单
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,path,component,icon,perms_type,create_by,update_by)
VALUES (@menu_id,'FINANCE_PREPAYMENT','预付款单',2,@finance_payable_root,55,'/business/finance/prepayment/list','/business/finance/prepayment/list.vue','AccountBookOutlined',1,1,1);
SET @business_page = @menu_id;
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','查询',3,@business_page,1,'finance:prepayment:query','finance:prepayment:query',@business_page,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','新建',3,@business_page,2,'finance:prepayment:add','finance:prepayment:add',@business_page,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','编辑',3,@business_page,3,'finance:prepayment:update','finance:prepayment:update',@business_page,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','审核',3,@business_page,4,'finance:prepayment:approve','finance:prepayment:approve',@business_page,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','反审核',3,@business_page,5,'finance:prepayment:unapprove','finance:prepayment:unapprove',@business_page,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','过账',3,@business_page,6,'finance:prepayment:post','finance:prepayment:post',@business_page,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','冲销',3,@business_page,7,'finance:prepayment:reverse','finance:prepayment:reverse',@business_page,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','作废',3,@business_page,8,'finance:prepayment:void','finance:prepayment:void',@business_page,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','导入',3,@business_page,9,'finance:prepayment:import','finance:prepayment:import',@business_page,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','导出',3,@business_page,10,'finance:prepayment:export','finance:prepayment:export',@business_page,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','选择来源',3,@business_page,11,'finance:prepayment:source','finance:prepayment:source',@business_page,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','查询核销',3,@business_page,12,'finance:prepayment:matchQuery','finance:prepayment:matchQuery',@business_page,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','新增核销',3,@business_page,13,'finance:prepayment:matchAdd','finance:prepayment:matchAdd',@business_page,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','修改核销',3,@business_page,14,'finance:prepayment:matchUpdate','finance:prepayment:matchUpdate',@business_page,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','确认核销',3,@business_page,15,'finance:prepayment:matchConfirm','finance:prepayment:matchConfirm',@business_page,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','撤回核销',3,@business_page,16,'finance:prepayment:matchWithdraw','finance:prepayment:matchWithdraw',@business_page,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','作废核销',3,@business_page,17,'finance:prepayment:matchVoid','finance:prepayment:matchVoid',@business_page,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','编辑页面',3,@business_page,200,'design:financePrepayment:edit','design:financePrepayment:edit',@business_page,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','字段管理',3,@business_page,201,'design:financePrepayment:fields','design:financePrepayment:fields',@business_page,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','布局管理',3,@business_page,202,'design:financePrepayment:layout','design:financePrepayment:layout',@business_page,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','必填管理',3,@business_page,203,'design:financePrepayment:required','design:financePrepayment:required',@business_page,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','按钮管理',3,@business_page,204,'design:financePrepayment:buttons','design:financePrepayment:buttons',@business_page,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','明细列管理',3,@business_page,205,'design:financePrepayment:rows','design:financePrepayment:rows',@business_page,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','删除动态字段',3,@business_page,206,'design:financePrepayment:remove','design:financePrepayment:remove',@business_page,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','发布页面',3,@business_page,207,'design:financePrepayment:publish','design:financePrepayment:publish',@business_page,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','调用 Webhook',3,@business_page,208,'design:financePrepayment:webhook','design:financePrepayment:webhook',@business_page,1,1,1);

-- 采购明细进度报表
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,path,component,icon,perms_type,create_by,update_by)
VALUES (@menu_id,'PURCHASE_PROGRESS','采购明细进度报表',2,@data_material_report_root,10,'/business/progress/list','/business/progress/list.vue','FileSearchOutlined',1,1,1);
SET @business_page = @menu_id;
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','查询',3,@business_page,1,'order:purchaseprogress:query','order:purchaseprogress:query',@business_page,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','导出',3,@business_page,2,'order:purchaseprogress:export','order:purchaseprogress:export',@business_page,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','修改备注',3,@business_page,3,'order:purchaseprogress:remark','order:purchaseprogress:remark',@business_page,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','复核',3,@business_page,4,'order:purchaseprogress:review','order:purchaseprogress:review',@business_page,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','撤销复核',3,@business_page,5,'order:purchaseprogress:unreview','order:purchaseprogress:unreview',@business_page,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','变更记录',3,@business_page,6,'order:purchaseprogress:history','order:purchaseprogress:history',@business_page,1,1,1);

-- 物料月结报表
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,path,component,icon,perms_type,create_by,update_by)
VALUES (@menu_id,'STOCK_MATERIAL_MONTH','物料月结报表',2,@material_stock_root,35,'/business/stock/material-month/list','/business/stock/material-month/list.vue','BarChartOutlined',1,1,1);
SET @business_page = @menu_id;
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','查询与试算',3,@business_page,1,'stock:materialMonth:query','stock:materialMonth:query',@business_page,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','导出',3,@business_page,2,'stock:materialMonth:export','stock:materialMonth:export',@business_page,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','月结',3,@business_page,3,'stock:materialMonth:close','stock:materialMonth:close',@business_page,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','反月结',3,@business_page,4,'stock:materialMonth:reopen','stock:materialMonth:reopen',@business_page,1,1,1);

-- 年月周工作日历
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,path,component,icon,perms_type,create_by,update_by)
VALUES (@menu_id,'BASIC_WORKDAY','年月周工作日历',2,@basic_root,170,'/business/workday/list','/business/workday/list.vue','CalendarOutlined',1,1,1);
SET @business_page = @menu_id;
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','查询',3,@business_page,1,'basic:workday:query','basic:workday:query',@business_page,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','生成日历',3,@business_page,2,'basic:workday:generate','basic:workday:generate',@business_page,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','编辑',3,@business_page,3,'basic:workday:update','basic:workday:update',@business_page,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','导入动态字段',3,@business_page,4,'basic:workday:import','basic:workday:import',@business_page,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','导出',3,@business_page,5,'basic:workday:export','basic:workday:export',@business_page,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','变更记录',3,@business_page,6,'basic:workday:changeLog','basic:workday:changeLog',@business_page,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','编辑页面',3,@business_page,200,'design:workday:edit','design:workday:edit',@business_page,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','字段管理',3,@business_page,201,'design:workday:fields','design:workday:fields',@business_page,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','布局管理',3,@business_page,202,'design:workday:layout','design:workday:layout',@business_page,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','必填管理',3,@business_page,203,'design:workday:required','design:workday:required',@business_page,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','按钮管理',3,@business_page,204,'design:workday:buttons','design:workday:buttons',@business_page,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','删除动态字段',3,@business_page,206,'design:workday:remove','design:workday:remove',@business_page,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','发布页面',3,@business_page,207,'design:workday:publish','design:workday:publish',@business_page,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','调用 Webhook',3,@business_page,208,'design:workday:webhook','design:workday:webhook',@business_page,1,1,1);
COMMIT;
