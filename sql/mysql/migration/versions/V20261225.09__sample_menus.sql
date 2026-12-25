-- 仅新增菜单与操作点，不授予角色。样品及报价归订单管理，工资归财务管理。
START TRANSACTION;
SET @sample_menu=(SELECT COALESCE(MAX(id),0) FROM menu);
SET @sample_orders=(SELECT id FROM menu WHERE menu_no='ORDER_ROOT' AND deleted=0);
SET @sample_finance=(SELECT id FROM menu WHERE menu_no='SUPPLY_SETTLEMENT_ROOT' AND deleted=0);
SET @sample_menu=@sample_menu+1;
SET @sample_page=@sample_menu;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,path,component,icon,perms_type,create_by,update_by)
VALUES (@sample_menu,'SAMPLE_QUOTE','报价单',2,@sample_orders,50,'/business/sample/quote/list','/business/sample/quote/list.vue','FileTextOutlined',1,1,1);
SET @sample_menu=@sample_menu+1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@sample_menu,'','查询',3,@sample_page,1,'sample:quote:query','sample:quote:query',@sample_page,1,1,1);
SET @sample_menu=@sample_menu+1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@sample_menu,'','新建',3,@sample_page,2,'sample:quote:add','sample:quote:add',@sample_page,1,1,1);
SET @sample_menu=@sample_menu+1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@sample_menu,'','编辑',3,@sample_page,3,'sample:quote:update','sample:quote:update',@sample_page,1,1,1);
SET @sample_menu=@sample_menu+1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@sample_menu,'','审核',3,@sample_page,4,'sample:quote:approve','sample:quote:approve',@sample_page,1,1,1);
SET @sample_menu=@sample_menu+1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@sample_menu,'','作废',3,@sample_page,5,'sample:quote:void','sample:quote:void',@sample_page,1,1,1);
SET @sample_menu=@sample_menu+1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@sample_menu,'','动态字段导入',3,@sample_page,6,'sample:quote:import','sample:quote:import',@sample_page,1,1,1);
SET @sample_menu=@sample_menu+1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@sample_menu,'','动态字段导出',3,@sample_page,7,'sample:quote:export','sample:quote:export',@sample_page,1,1,1);
SET @sample_menu=@sample_menu+1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@sample_menu,'','编辑页面',3,@sample_page,200,'design:sampleQuote:edit','design:sampleQuote:edit',@sample_page,1,1,1);
SET @sample_menu=@sample_menu+1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@sample_menu,'','字段管理',3,@sample_page,201,'design:sampleQuote:fields','design:sampleQuote:fields',@sample_page,1,1,1);
SET @sample_menu=@sample_menu+1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@sample_menu,'','布局管理',3,@sample_page,202,'design:sampleQuote:layout','design:sampleQuote:layout',@sample_page,1,1,1);
SET @sample_menu=@sample_menu+1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@sample_menu,'','必填管理',3,@sample_page,203,'design:sampleQuote:required','design:sampleQuote:required',@sample_page,1,1,1);
SET @sample_menu=@sample_menu+1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@sample_menu,'','按钮管理',3,@sample_page,204,'design:sampleQuote:buttons','design:sampleQuote:buttons',@sample_page,1,1,1);
SET @sample_menu=@sample_menu+1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@sample_menu,'','明细列管理',3,@sample_page,205,'design:sampleQuote:rows','design:sampleQuote:rows',@sample_page,1,1,1);
SET @sample_menu=@sample_menu+1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@sample_menu,'','删除动态字段',3,@sample_page,206,'design:sampleQuote:remove','design:sampleQuote:remove',@sample_page,1,1,1);
SET @sample_menu=@sample_menu+1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@sample_menu,'','发布页面',3,@sample_page,207,'design:sampleQuote:publish','design:sampleQuote:publish',@sample_page,1,1,1);
SET @sample_menu=@sample_menu+1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@sample_menu,'','调用 Webhook',3,@sample_page,208,'design:sampleQuote:webhook','design:sampleQuote:webhook',@sample_page,1,1,1);
SET @sample_menu=@sample_menu+1;
SET @sample_page=@sample_menu;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,path,component,icon,perms_type,create_by,update_by)
VALUES (@sample_menu,'SAMPLE_ORDER','样品订单',2,@sample_orders,60,'/business/sample/order/list','/business/sample/order/list.vue','FileTextOutlined',1,1,1);
SET @sample_menu=@sample_menu+1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@sample_menu,'','查询',3,@sample_page,1,'sample:order:query','sample:order:query',@sample_page,1,1,1);
SET @sample_menu=@sample_menu+1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@sample_menu,'','新建',3,@sample_page,2,'sample:order:add','sample:order:add',@sample_page,1,1,1);
SET @sample_menu=@sample_menu+1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@sample_menu,'','编辑',3,@sample_page,3,'sample:order:update','sample:order:update',@sample_page,1,1,1);
SET @sample_menu=@sample_menu+1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@sample_menu,'','审核',3,@sample_page,4,'sample:order:approve','sample:order:approve',@sample_page,1,1,1);
SET @sample_menu=@sample_menu+1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@sample_menu,'','作废',3,@sample_page,5,'sample:order:void','sample:order:void',@sample_page,1,1,1);
SET @sample_menu=@sample_menu+1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@sample_menu,'','动态字段导入',3,@sample_page,6,'sample:order:import','sample:order:import',@sample_page,1,1,1);
SET @sample_menu=@sample_menu+1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@sample_menu,'','动态字段导出',3,@sample_page,7,'sample:order:export','sample:order:export',@sample_page,1,1,1);
SET @sample_menu=@sample_menu+1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@sample_menu,'','编辑页面',3,@sample_page,200,'design:sampleOrder:edit','design:sampleOrder:edit',@sample_page,1,1,1);
SET @sample_menu=@sample_menu+1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@sample_menu,'','字段管理',3,@sample_page,201,'design:sampleOrder:fields','design:sampleOrder:fields',@sample_page,1,1,1);
SET @sample_menu=@sample_menu+1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@sample_menu,'','布局管理',3,@sample_page,202,'design:sampleOrder:layout','design:sampleOrder:layout',@sample_page,1,1,1);
SET @sample_menu=@sample_menu+1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@sample_menu,'','必填管理',3,@sample_page,203,'design:sampleOrder:required','design:sampleOrder:required',@sample_page,1,1,1);
SET @sample_menu=@sample_menu+1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@sample_menu,'','按钮管理',3,@sample_page,204,'design:sampleOrder:buttons','design:sampleOrder:buttons',@sample_page,1,1,1);
SET @sample_menu=@sample_menu+1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@sample_menu,'','明细列管理',3,@sample_page,205,'design:sampleOrder:rows','design:sampleOrder:rows',@sample_page,1,1,1);
SET @sample_menu=@sample_menu+1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@sample_menu,'','删除动态字段',3,@sample_page,206,'design:sampleOrder:remove','design:sampleOrder:remove',@sample_page,1,1,1);
SET @sample_menu=@sample_menu+1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@sample_menu,'','发布页面',3,@sample_page,207,'design:sampleOrder:publish','design:sampleOrder:publish',@sample_page,1,1,1);
SET @sample_menu=@sample_menu+1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@sample_menu,'','调用 Webhook',3,@sample_page,208,'design:sampleOrder:webhook','design:sampleOrder:webhook',@sample_page,1,1,1);
SET @sample_menu=@sample_menu+1;
SET @sample_page=@sample_menu;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,path,component,icon,perms_type,create_by,update_by)
VALUES (@sample_menu,'SAMPLE_SCHEDULE','样板排期',2,@sample_orders,70,'/business/sample/schedule/list','/business/sample/schedule/list.vue','FileTextOutlined',1,1,1);
SET @sample_menu=@sample_menu+1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@sample_menu,'','查询',3,@sample_page,1,'sample:schedule:query','sample:schedule:query',@sample_page,1,1,1);
SET @sample_menu=@sample_menu+1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@sample_menu,'','新建',3,@sample_page,2,'sample:schedule:add','sample:schedule:add',@sample_page,1,1,1);
SET @sample_menu=@sample_menu+1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@sample_menu,'','编辑',3,@sample_page,3,'sample:schedule:update','sample:schedule:update',@sample_page,1,1,1);
SET @sample_menu=@sample_menu+1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@sample_menu,'','审核',3,@sample_page,4,'sample:schedule:approve','sample:schedule:approve',@sample_page,1,1,1);
SET @sample_menu=@sample_menu+1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@sample_menu,'','作废',3,@sample_page,5,'sample:schedule:void','sample:schedule:void',@sample_page,1,1,1);
SET @sample_menu=@sample_menu+1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@sample_menu,'','动态字段导入',3,@sample_page,6,'sample:schedule:import','sample:schedule:import',@sample_page,1,1,1);
SET @sample_menu=@sample_menu+1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@sample_menu,'','动态字段导出',3,@sample_page,7,'sample:schedule:export','sample:schedule:export',@sample_page,1,1,1);
SET @sample_menu=@sample_menu+1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@sample_menu,'','编辑页面',3,@sample_page,200,'design:sampleSchedule:edit','design:sampleSchedule:edit',@sample_page,1,1,1);
SET @sample_menu=@sample_menu+1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@sample_menu,'','字段管理',3,@sample_page,201,'design:sampleSchedule:fields','design:sampleSchedule:fields',@sample_page,1,1,1);
SET @sample_menu=@sample_menu+1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@sample_menu,'','布局管理',3,@sample_page,202,'design:sampleSchedule:layout','design:sampleSchedule:layout',@sample_page,1,1,1);
SET @sample_menu=@sample_menu+1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@sample_menu,'','必填管理',3,@sample_page,203,'design:sampleSchedule:required','design:sampleSchedule:required',@sample_page,1,1,1);
SET @sample_menu=@sample_menu+1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@sample_menu,'','按钮管理',3,@sample_page,204,'design:sampleSchedule:buttons','design:sampleSchedule:buttons',@sample_page,1,1,1);
SET @sample_menu=@sample_menu+1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@sample_menu,'','明细列管理',3,@sample_page,205,'design:sampleSchedule:rows','design:sampleSchedule:rows',@sample_page,1,1,1);
SET @sample_menu=@sample_menu+1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@sample_menu,'','删除动态字段',3,@sample_page,206,'design:sampleSchedule:remove','design:sampleSchedule:remove',@sample_page,1,1,1);
SET @sample_menu=@sample_menu+1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@sample_menu,'','发布页面',3,@sample_page,207,'design:sampleSchedule:publish','design:sampleSchedule:publish',@sample_page,1,1,1);
SET @sample_menu=@sample_menu+1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@sample_menu,'','调用 Webhook',3,@sample_page,208,'design:sampleSchedule:webhook','design:sampleSchedule:webhook',@sample_page,1,1,1);
SET @sample_menu=@sample_menu+1;
SET @sample_page=@sample_menu;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,path,component,icon,perms_type,create_by,update_by)
VALUES (@sample_menu,'SAMPLE_REVIEW','样衣评审',2,@sample_orders,80,'/business/sample/review/list','/business/sample/review/list.vue','FileTextOutlined',1,1,1);
SET @sample_menu=@sample_menu+1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@sample_menu,'','查询',3,@sample_page,1,'sample:review:query','sample:review:query',@sample_page,1,1,1);
SET @sample_menu=@sample_menu+1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@sample_menu,'','新建',3,@sample_page,2,'sample:review:add','sample:review:add',@sample_page,1,1,1);
SET @sample_menu=@sample_menu+1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@sample_menu,'','编辑',3,@sample_page,3,'sample:review:update','sample:review:update',@sample_page,1,1,1);
SET @sample_menu=@sample_menu+1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@sample_menu,'','审核',3,@sample_page,4,'sample:review:approve','sample:review:approve',@sample_page,1,1,1);
SET @sample_menu=@sample_menu+1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@sample_menu,'','作废',3,@sample_page,5,'sample:review:void','sample:review:void',@sample_page,1,1,1);
SET @sample_menu=@sample_menu+1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@sample_menu,'','动态字段导入',3,@sample_page,6,'sample:review:import','sample:review:import',@sample_page,1,1,1);
SET @sample_menu=@sample_menu+1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@sample_menu,'','动态字段导出',3,@sample_page,7,'sample:review:export','sample:review:export',@sample_page,1,1,1);
SET @sample_menu=@sample_menu+1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@sample_menu,'','编辑页面',3,@sample_page,200,'design:sampleReview:edit','design:sampleReview:edit',@sample_page,1,1,1);
SET @sample_menu=@sample_menu+1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@sample_menu,'','字段管理',3,@sample_page,201,'design:sampleReview:fields','design:sampleReview:fields',@sample_page,1,1,1);
SET @sample_menu=@sample_menu+1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@sample_menu,'','布局管理',3,@sample_page,202,'design:sampleReview:layout','design:sampleReview:layout',@sample_page,1,1,1);
SET @sample_menu=@sample_menu+1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@sample_menu,'','必填管理',3,@sample_page,203,'design:sampleReview:required','design:sampleReview:required',@sample_page,1,1,1);
SET @sample_menu=@sample_menu+1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@sample_menu,'','按钮管理',3,@sample_page,204,'design:sampleReview:buttons','design:sampleReview:buttons',@sample_page,1,1,1);
SET @sample_menu=@sample_menu+1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@sample_menu,'','明细列管理',3,@sample_page,205,'design:sampleReview:rows','design:sampleReview:rows',@sample_page,1,1,1);
SET @sample_menu=@sample_menu+1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@sample_menu,'','删除动态字段',3,@sample_page,206,'design:sampleReview:remove','design:sampleReview:remove',@sample_page,1,1,1);
SET @sample_menu=@sample_menu+1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@sample_menu,'','发布页面',3,@sample_page,207,'design:sampleReview:publish','design:sampleReview:publish',@sample_page,1,1,1);
SET @sample_menu=@sample_menu+1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@sample_menu,'','调用 Webhook',3,@sample_page,208,'design:sampleReview:webhook','design:sampleReview:webhook',@sample_page,1,1,1);
SET @sample_menu=@sample_menu+1;
SET @sample_page=@sample_menu;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,path,component,icon,perms_type,create_by,update_by)
VALUES (@sample_menu,'SAMPLE_LOAN','样衣借还',2,@sample_orders,90,'/business/sample/loan/list','/business/sample/loan/list.vue','FileTextOutlined',1,1,1);
SET @sample_menu=@sample_menu+1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@sample_menu,'','查询',3,@sample_page,1,'sample:loan:query','sample:loan:query',@sample_page,1,1,1);
SET @sample_menu=@sample_menu+1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@sample_menu,'','新建',3,@sample_page,2,'sample:loan:add','sample:loan:add',@sample_page,1,1,1);
SET @sample_menu=@sample_menu+1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@sample_menu,'','编辑',3,@sample_page,3,'sample:loan:update','sample:loan:update',@sample_page,1,1,1);
SET @sample_menu=@sample_menu+1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@sample_menu,'','审核',3,@sample_page,4,'sample:loan:approve','sample:loan:approve',@sample_page,1,1,1);
SET @sample_menu=@sample_menu+1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@sample_menu,'','作废',3,@sample_page,5,'sample:loan:void','sample:loan:void',@sample_page,1,1,1);
SET @sample_menu=@sample_menu+1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@sample_menu,'','归还',3,@sample_page,6,'sample:loan:return','sample:loan:return',@sample_page,1,1,1);
SET @sample_menu=@sample_menu+1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@sample_menu,'','动态字段导入',3,@sample_page,7,'sample:loan:import','sample:loan:import',@sample_page,1,1,1);
SET @sample_menu=@sample_menu+1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@sample_menu,'','动态字段导出',3,@sample_page,8,'sample:loan:export','sample:loan:export',@sample_page,1,1,1);
SET @sample_menu=@sample_menu+1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@sample_menu,'','编辑页面',3,@sample_page,200,'design:sampleLoan:edit','design:sampleLoan:edit',@sample_page,1,1,1);
SET @sample_menu=@sample_menu+1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@sample_menu,'','字段管理',3,@sample_page,201,'design:sampleLoan:fields','design:sampleLoan:fields',@sample_page,1,1,1);
SET @sample_menu=@sample_menu+1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@sample_menu,'','布局管理',3,@sample_page,202,'design:sampleLoan:layout','design:sampleLoan:layout',@sample_page,1,1,1);
SET @sample_menu=@sample_menu+1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@sample_menu,'','必填管理',3,@sample_page,203,'design:sampleLoan:required','design:sampleLoan:required',@sample_page,1,1,1);
SET @sample_menu=@sample_menu+1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@sample_menu,'','按钮管理',3,@sample_page,204,'design:sampleLoan:buttons','design:sampleLoan:buttons',@sample_page,1,1,1);
SET @sample_menu=@sample_menu+1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@sample_menu,'','明细列管理',3,@sample_page,205,'design:sampleLoan:rows','design:sampleLoan:rows',@sample_page,1,1,1);
SET @sample_menu=@sample_menu+1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@sample_menu,'','删除动态字段',3,@sample_page,206,'design:sampleLoan:remove','design:sampleLoan:remove',@sample_page,1,1,1);
SET @sample_menu=@sample_menu+1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@sample_menu,'','发布页面',3,@sample_page,207,'design:sampleLoan:publish','design:sampleLoan:publish',@sample_page,1,1,1);
SET @sample_menu=@sample_menu+1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@sample_menu,'','调用 Webhook',3,@sample_page,208,'design:sampleLoan:webhook','design:sampleLoan:webhook',@sample_page,1,1,1);
SET @sample_menu=@sample_menu+1;
SET @sample_page=@sample_menu;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,path,component,icon,perms_type,create_by,update_by)
VALUES (@sample_menu,'SAMPLE_PROGRESS','样板生产进度',2,@sample_orders,100,'/business/sample/progress/list','/business/sample/progress/list.vue','FileTextOutlined',1,1,1);
SET @sample_menu=@sample_menu+1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@sample_menu,'','查询',3,@sample_page,1,'sample:progress:query','sample:progress:query',@sample_page,1,1,1);
SET @sample_menu=@sample_menu+1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@sample_menu,'','新建',3,@sample_page,2,'sample:progress:add','sample:progress:add',@sample_page,1,1,1);
SET @sample_menu=@sample_menu+1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@sample_menu,'','编辑',3,@sample_page,3,'sample:progress:update','sample:progress:update',@sample_page,1,1,1);
SET @sample_menu=@sample_menu+1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@sample_menu,'','审核',3,@sample_page,4,'sample:progress:approve','sample:progress:approve',@sample_page,1,1,1);
SET @sample_menu=@sample_menu+1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@sample_menu,'','作废',3,@sample_page,5,'sample:progress:void','sample:progress:void',@sample_page,1,1,1);
SET @sample_menu=@sample_menu+1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@sample_menu,'','动态字段导入',3,@sample_page,6,'sample:progress:import','sample:progress:import',@sample_page,1,1,1);
SET @sample_menu=@sample_menu+1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@sample_menu,'','动态字段导出',3,@sample_page,7,'sample:progress:export','sample:progress:export',@sample_page,1,1,1);
SET @sample_menu=@sample_menu+1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@sample_menu,'','编辑页面',3,@sample_page,200,'design:sampleProgress:edit','design:sampleProgress:edit',@sample_page,1,1,1);
SET @sample_menu=@sample_menu+1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@sample_menu,'','字段管理',3,@sample_page,201,'design:sampleProgress:fields','design:sampleProgress:fields',@sample_page,1,1,1);
SET @sample_menu=@sample_menu+1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@sample_menu,'','布局管理',3,@sample_page,202,'design:sampleProgress:layout','design:sampleProgress:layout',@sample_page,1,1,1);
SET @sample_menu=@sample_menu+1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@sample_menu,'','必填管理',3,@sample_page,203,'design:sampleProgress:required','design:sampleProgress:required',@sample_page,1,1,1);
SET @sample_menu=@sample_menu+1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@sample_menu,'','按钮管理',3,@sample_page,204,'design:sampleProgress:buttons','design:sampleProgress:buttons',@sample_page,1,1,1);
SET @sample_menu=@sample_menu+1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@sample_menu,'','明细列管理',3,@sample_page,205,'design:sampleProgress:rows','design:sampleProgress:rows',@sample_page,1,1,1);
SET @sample_menu=@sample_menu+1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@sample_menu,'','删除动态字段',3,@sample_page,206,'design:sampleProgress:remove','design:sampleProgress:remove',@sample_page,1,1,1);
SET @sample_menu=@sample_menu+1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@sample_menu,'','发布页面',3,@sample_page,207,'design:sampleProgress:publish','design:sampleProgress:publish',@sample_page,1,1,1);
SET @sample_menu=@sample_menu+1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@sample_menu,'','调用 Webhook',3,@sample_page,208,'design:sampleProgress:webhook','design:sampleProgress:webhook',@sample_page,1,1,1);
SET @sample_menu=@sample_menu+1;
SET @sample_page=@sample_menu;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,path,component,icon,perms_type,create_by,update_by)
VALUES (@sample_menu,'SAMPLE_CAPACITY','样衣产能登记',2,@sample_orders,110,'/business/sample/capacity/list','/business/sample/capacity/list.vue','FileTextOutlined',1,1,1);
SET @sample_menu=@sample_menu+1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@sample_menu,'','查询',3,@sample_page,1,'sample:capacity:query','sample:capacity:query',@sample_page,1,1,1);
SET @sample_menu=@sample_menu+1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@sample_menu,'','新建',3,@sample_page,2,'sample:capacity:add','sample:capacity:add',@sample_page,1,1,1);
SET @sample_menu=@sample_menu+1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@sample_menu,'','编辑',3,@sample_page,3,'sample:capacity:update','sample:capacity:update',@sample_page,1,1,1);
SET @sample_menu=@sample_menu+1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@sample_menu,'','审核',3,@sample_page,4,'sample:capacity:approve','sample:capacity:approve',@sample_page,1,1,1);
SET @sample_menu=@sample_menu+1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@sample_menu,'','作废',3,@sample_page,5,'sample:capacity:void','sample:capacity:void',@sample_page,1,1,1);
SET @sample_menu=@sample_menu+1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@sample_menu,'','动态字段导入',3,@sample_page,6,'sample:capacity:import','sample:capacity:import',@sample_page,1,1,1);
SET @sample_menu=@sample_menu+1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@sample_menu,'','动态字段导出',3,@sample_page,7,'sample:capacity:export','sample:capacity:export',@sample_page,1,1,1);
SET @sample_menu=@sample_menu+1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@sample_menu,'','编辑页面',3,@sample_page,200,'design:sampleCapacity:edit','design:sampleCapacity:edit',@sample_page,1,1,1);
SET @sample_menu=@sample_menu+1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@sample_menu,'','字段管理',3,@sample_page,201,'design:sampleCapacity:fields','design:sampleCapacity:fields',@sample_page,1,1,1);
SET @sample_menu=@sample_menu+1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@sample_menu,'','布局管理',3,@sample_page,202,'design:sampleCapacity:layout','design:sampleCapacity:layout',@sample_page,1,1,1);
SET @sample_menu=@sample_menu+1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@sample_menu,'','必填管理',3,@sample_page,203,'design:sampleCapacity:required','design:sampleCapacity:required',@sample_page,1,1,1);
SET @sample_menu=@sample_menu+1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@sample_menu,'','按钮管理',3,@sample_page,204,'design:sampleCapacity:buttons','design:sampleCapacity:buttons',@sample_page,1,1,1);
SET @sample_menu=@sample_menu+1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@sample_menu,'','明细列管理',3,@sample_page,205,'design:sampleCapacity:rows','design:sampleCapacity:rows',@sample_page,1,1,1);
SET @sample_menu=@sample_menu+1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@sample_menu,'','删除动态字段',3,@sample_page,206,'design:sampleCapacity:remove','design:sampleCapacity:remove',@sample_page,1,1,1);
SET @sample_menu=@sample_menu+1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@sample_menu,'','发布页面',3,@sample_page,207,'design:sampleCapacity:publish','design:sampleCapacity:publish',@sample_page,1,1,1);
SET @sample_menu=@sample_menu+1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@sample_menu,'','调用 Webhook',3,@sample_page,208,'design:sampleCapacity:webhook','design:sampleCapacity:webhook',@sample_page,1,1,1);
SET @sample_menu=@sample_menu+1;
SET @sample_page=@sample_menu;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,path,component,icon,perms_type,create_by,update_by)
VALUES (@sample_menu,'SAMPLE_WAGE','样衣工工资',2,@sample_finance,120,'/business/sample/wage/list','/business/sample/wage/list.vue','FileTextOutlined',1,1,1);
SET @sample_menu=@sample_menu+1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@sample_menu,'','查询',3,@sample_page,1,'sample:wage:query','sample:wage:query',@sample_page,1,1,1);
SET @sample_menu=@sample_menu+1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@sample_menu,'','新建',3,@sample_page,2,'sample:wage:add','sample:wage:add',@sample_page,1,1,1);
SET @sample_menu=@sample_menu+1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@sample_menu,'','编辑',3,@sample_page,3,'sample:wage:update','sample:wage:update',@sample_page,1,1,1);
SET @sample_menu=@sample_menu+1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@sample_menu,'','审核',3,@sample_page,4,'sample:wage:approve','sample:wage:approve',@sample_page,1,1,1);
SET @sample_menu=@sample_menu+1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@sample_menu,'','作废',3,@sample_page,5,'sample:wage:void','sample:wage:void',@sample_page,1,1,1);
SET @sample_menu=@sample_menu+1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@sample_menu,'','工资金额',3,@sample_page,6,'sample:wage:amount','sample:wage:amount',@sample_page,1,1,1);
SET @sample_menu=@sample_menu+1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@sample_menu,'','动态字段导入',3,@sample_page,7,'sample:wage:import','sample:wage:import',@sample_page,1,1,1);
SET @sample_menu=@sample_menu+1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@sample_menu,'','动态字段导出',3,@sample_page,8,'sample:wage:export','sample:wage:export',@sample_page,1,1,1);
SET @sample_menu=@sample_menu+1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@sample_menu,'','编辑页面',3,@sample_page,200,'design:sampleWage:edit','design:sampleWage:edit',@sample_page,1,1,1);
SET @sample_menu=@sample_menu+1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@sample_menu,'','字段管理',3,@sample_page,201,'design:sampleWage:fields','design:sampleWage:fields',@sample_page,1,1,1);
SET @sample_menu=@sample_menu+1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@sample_menu,'','布局管理',3,@sample_page,202,'design:sampleWage:layout','design:sampleWage:layout',@sample_page,1,1,1);
SET @sample_menu=@sample_menu+1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@sample_menu,'','必填管理',3,@sample_page,203,'design:sampleWage:required','design:sampleWage:required',@sample_page,1,1,1);
SET @sample_menu=@sample_menu+1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@sample_menu,'','按钮管理',3,@sample_page,204,'design:sampleWage:buttons','design:sampleWage:buttons',@sample_page,1,1,1);
SET @sample_menu=@sample_menu+1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@sample_menu,'','明细列管理',3,@sample_page,205,'design:sampleWage:rows','design:sampleWage:rows',@sample_page,1,1,1);
SET @sample_menu=@sample_menu+1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@sample_menu,'','删除动态字段',3,@sample_page,206,'design:sampleWage:remove','design:sampleWage:remove',@sample_page,1,1,1);
SET @sample_menu=@sample_menu+1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@sample_menu,'','发布页面',3,@sample_page,207,'design:sampleWage:publish','design:sampleWage:publish',@sample_page,1,1,1);
SET @sample_menu=@sample_menu+1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@sample_menu,'','调用 Webhook',3,@sample_page,208,'design:sampleWage:webhook','design:sampleWage:webhook',@sample_page,1,1,1);
COMMIT;
