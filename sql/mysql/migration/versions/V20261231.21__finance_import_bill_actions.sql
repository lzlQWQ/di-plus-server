-- 主线 V20261231.21。依赖 V20261231.20，导航结构已升级至 V20261229.194。
-- 暂停授权、页面发布与业务写入，按 checks/进口单_升级核对.sql 核对后在严格模式同一连接运行一次。
-- 支持存量和空库逐版安装。新增页面 1、操作 16。不分配角色、人员、字段、范围或开放接口授权。
START TRANSACTION;
SET @import_root = (
    SELECT r.id FROM menu r JOIN menu p ON p.parent_id=r.id
    JOIN menu a ON a.parent_id=p.id AND a.context_menu_id=p.id
    WHERE r.menu_no='SUPPLY_SETTLEMENT_ROOT' AND r.menu_type=1 AND r.deleted=0 AND r.disabled_flag=0 AND r.visible_flag=1
      AND p.menu_no='FINANCE_TRADE_FEE' AND p.menu_type=2 AND p.deleted=0 AND p.disabled_flag=0 AND p.visible_flag=1
      AND p.path='/business/finance/tradefee/list' AND p.component='/business/finance/tradefee/list.vue'
      AND a.menu_type=3 AND a.deleted=0 AND a.disabled_flag=0 AND a.visible_flag=1 AND a.perms_type=1
      AND a.api_perms='finance:tradefee:query' AND a.web_perms=a.api_perms
    FOR UPDATE
);
SET @menu_id = (SELECT COALESCE(MAX(id), 0) FROM menu);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,path,component,icon,perms_type,create_by,update_by)
VALUES (@menu_id,'FINANCE_IMPORT_BILL','进口单',2,@import_root,35,'/business/finance/importbill/list','/business/finance/importbill/list.vue','FileTextOutlined',1,1,1);
SET @import_bill = @menu_id;
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','查询',3,@import_bill,1,'finance:importbill:query','finance:importbill:query',@import_bill,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','新增',3,@import_bill,2,'finance:importbill:add','finance:importbill:add',@import_bill,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','修改',3,@import_bill,3,'finance:importbill:update','finance:importbill:update',@import_bill,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','选择入库来源',3,@import_bill,4,'finance:importbill:source','finance:importbill:source',@import_bill,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','审核',3,@import_bill,5,'finance:importbill:approve','finance:importbill:approve',@import_bill,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','反审',3,@import_bill,6,'finance:importbill:unapprove','finance:importbill:unapprove',@import_bill,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','作废',3,@import_bill,7,'finance:importbill:void','finance:importbill:void',@import_bill,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','转进口费用',3,@import_bill,8,'finance:importbill:charge','finance:importbill:charge',@import_bill,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','操作历史',3,@import_bill,9,'finance:importbill:history','finance:importbill:history',@import_bill,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','编辑页面',3,@import_bill,200,'design:financeImportBill:edit','design:financeImportBill:edit',@import_bill,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','字段管理',3,@import_bill,201,'design:financeImportBill:fields','design:financeImportBill:fields',@import_bill,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','布局管理',3,@import_bill,202,'design:financeImportBill:layout','design:financeImportBill:layout',@import_bill,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','必填管理',3,@import_bill,203,'design:financeImportBill:required','design:financeImportBill:required',@import_bill,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','按钮管理',3,@import_bill,204,'design:financeImportBill:buttons','design:financeImportBill:buttons',@import_bill,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','删除动态字段',3,@import_bill,206,'design:financeImportBill:remove','design:financeImportBill:remove',@import_bill,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','发布页面',3,@import_bill,207,'design:financeImportBill:publish','design:financeImportBill:publish',@import_bill,1,1,1);
COMMIT;
