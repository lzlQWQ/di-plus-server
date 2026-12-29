-- V20261229.129 依赖 .115 及本批供应商业务结构。新增 11 页、147 个操作，不调整或增授既有权限。
-- 暂停菜单及授权写入，备份后先执行 checks/供应商管理_菜单核对.sql。同一会话、严格模式，遇错立即停止并回滚。
START TRANSACTION;
SET @m_partner_root = (SELECT p.id FROM menu p
    WHERE p.menu_no='PARTNER_ROOT' AND p.menu_type=1 AND p.visible_flag=1 AND p.disabled_flag=0 AND p.deleted=0);
SET @m_archive_root = (SELECT p.id FROM menu p
    WHERE p.menu_no='ARCHIVE_ROOT' AND p.menu_type=1 AND p.visible_flag=1 AND p.disabled_flag=0 AND p.deleted=0);
SET @m_material_item = (SELECT p.id FROM menu p JOIN menu a ON a.parent_id=p.id AND a.context_menu_id=p.id
    WHERE p.menu_no='MATERIAL_ITEM' AND p.menu_type=2 AND p.visible_flag=1 AND p.disabled_flag=0 AND p.deleted=0
      AND p.path='/business/material/item/list' AND p.component='/business/material/item/list.vue'
      AND a.menu_type=3 AND a.perms_type=1 AND a.deleted=0 AND a.visible_flag=1 AND a.disabled_flag=0
      AND a.api_perms='material:item:query' AND a.web_perms=a.api_perms);
SET @m_material_accessory = (SELECT p.id FROM menu p JOIN menu a ON a.parent_id=p.id AND a.context_menu_id=p.id
    WHERE p.menu_no='MATERIAL_ACCESSORY' AND p.menu_type=2 AND p.visible_flag=1 AND p.disabled_flag=0 AND p.deleted=0
      AND p.path='/business/material/accessory/list' AND p.component='/business/material/accessory/list.vue'
      AND a.menu_type=3 AND a.perms_type=1 AND a.deleted=0 AND a.visible_flag=1 AND a.disabled_flag=0
      AND a.api_perms='material:accessory:query' AND a.web_perms=a.api_perms);
SET @m_partner_account_change = (SELECT p.id FROM menu p JOIN menu a ON a.parent_id=p.id AND a.context_menu_id=p.id
    WHERE p.menu_no='PARTNER_ACCOUNT_CHANGE' AND p.menu_type=2 AND p.visible_flag=1 AND p.disabled_flag=0 AND p.deleted=0
      AND p.path='/business/partner/account-change/list' AND p.component='/business/partner/account-change/list.vue'
      AND a.menu_type=3 AND a.perms_type=1 AND a.deleted=0 AND a.visible_flag=1 AND a.disabled_flag=0
      AND a.api_perms='partner:accountChange:query' AND a.web_perms=a.api_perms);

-- 缺前置、重复执行、同名同位、孤立引用或残留授权均使主键为空，阻止首条插入。
SET @menu_id = (
    SELECT m.last_id FROM (
        SELECT COALESCE(MAX(id),0) AS last_id,COUNT(CASE WHEN menu_no IN ('SRM_DIRECTORY','SRM_PROFILE','SRM_RELATION','SRM_SCORE','SRM_REVIEW','SRM_BID','SRM_SELECTION','SRM_RULES','SRM_MIGRATION','MATERIAL_FABRIC_LIBRARY','MATERIAL_ACCESSORY_LIBRARY')
              OR TRIM(LEADING '/' FROM path) IN ('business/material/accessory-library/list','business/material/accessory-library/list.vue','business/material/fabric-library/list','business/material/fabric-library/list.vue','business/srm/bid/list','business/srm/bid/list.vue','business/srm/directory/list','business/srm/directory/list.vue','business/srm/migration/list','business/srm/migration/list.vue','business/srm/profile/list','business/srm/profile/list.vue','business/srm/relation/list','business/srm/relation/list.vue','business/srm/review/list','business/srm/review/list.vue','business/srm/rules/list','business/srm/rules/list.vue','business/srm/score/list','business/srm/score/list.vue','business/srm/selection/list','business/srm/selection/list.vue')
              OR TRIM(LEADING '/' FROM component) IN ('business/material/accessory-library/list','business/material/accessory-library/list.vue','business/material/fabric-library/list','business/material/fabric-library/list.vue','business/srm/bid/list','business/srm/bid/list.vue','business/srm/directory/list','business/srm/directory/list.vue','business/srm/migration/list','business/srm/migration/list.vue','business/srm/profile/list','business/srm/profile/list.vue','business/srm/relation/list','business/srm/relation/list.vue','business/srm/review/list','business/srm/review/list.vue','business/srm/rules/list','business/srm/rules/list.vue','business/srm/score/list','business/srm/score/list.vue','business/srm/selection/list','business/srm/selection/list.vue')
              OR CONCAT_WS(',',web_perms,api_perms) REGEXP '(^|,)[[:space:]]*(srm:directory:query|srm:directory:add|srm:directory:update|srm:directory:status|srm:directory:partners|srm:directory:precheck|design:srmDirectory:edit|design:srmDirectory:fields|design:srmDirectory:layout|design:srmDirectory:required)[[:space:]]*(,|$)'
              OR CONCAT_WS(',',web_perms,api_perms) REGEXP '(^|,)[[:space:]]*(design:srmDirectory:buttons|design:srmDirectory:remove|design:srmDirectory:publish|srm:profile:query|srm:profile:admit|srm:profile:change|srm:profile:status|srm:profile:approve|srm:profile:finance|srm:profile:withdraw)[[:space:]]*(,|$)'
              OR CONCAT_WS(',',web_perms,api_perms) REGEXP '(^|,)[[:space:]]*(srm:profile:proof|design:srmProfile:edit|design:srmProfile:fields|design:srmProfile:layout|design:srmProfile:required|design:srmProfile:buttons|design:srmProfile:remove|design:srmProfile:publish|design:srmProfileChange:edit|design:srmProfileChange:fields)[[:space:]]*(,|$)'
              OR CONCAT_WS(',',web_perms,api_perms) REGEXP '(^|,)[[:space:]]*(design:srmProfileChange:layout|design:srmProfileChange:required|design:srmProfileChange:buttons|design:srmProfileChange:remove|design:srmProfileChange:publish|srm:relation:query|srm:relation:add|srm:relation:primary|srm:relation:remove|srm:relation:restore)[[:space:]]*(,|$)'
              OR CONCAT_WS(',',web_perms,api_perms) REGEXP '(^|,)[[:space:]]*(srm:relation:state|srm:relation:transfer|srm:relation:delegate|srm:relation:approve|srm:relation:accept|srm:relation:withdraw|srm:relation:update|design:srmRelation:edit|design:srmRelation:fields|design:srmRelation:layout)[[:space:]]*(,|$)'
              OR CONCAT_WS(',',web_perms,api_perms) REGEXP '(^|,)[[:space:]]*(design:srmRelation:required|design:srmRelation:buttons|design:srmRelation:remove|design:srmRelation:publish|design:srmRelationChange:edit|design:srmRelationChange:fields|design:srmRelationChange:layout|design:srmRelationChange:required|design:srmRelationChange:buttons|design:srmRelationChange:remove)[[:space:]]*(,|$)'
              OR CONCAT_WS(',',web_perms,api_perms) REGEXP '(^|,)[[:space:]]*(design:srmRelationChange:publish|srm:score:query|srm:score:submit|srm:score:approve|srm:score:withdraw|srm:score:history|srm:score:reassign|srm:evidence:query|design:srmScore:edit|design:srmScore:fields)[[:space:]]*(,|$)'
              OR CONCAT_WS(',',web_perms,api_perms) REGEXP '(^|,)[[:space:]]*(design:srmScore:layout|design:srmScore:required|design:srmScore:buttons|design:srmScore:rows|design:srmScore:remove|design:srmScore:publish|srm:review:query|srm:review:keep|srm:review:batchKeep|srm:review:scan)[[:space:]]*(,|$)'
              OR CONCAT_WS(',',web_perms,api_perms) REGEXP '(^|,)[[:space:]]*(srm:review:exceptions|design:srmReview:edit|design:srmReview:fields|design:srmReview:layout|design:srmReview:required|design:srmReview:buttons|design:srmReview:remove|design:srmReview:publish|srm:bid:query|srm:bid:add)[[:space:]]*(,|$)'
              OR CONCAT_WS(',',web_perms,api_perms) REGEXP '(^|,)[[:space:]]*(srm:bid:assign|srm:bid:withdraw|srm:bid:quote|srm:bid:compare|srm:bid:award|srm:bid:reopen|srm:bid:change|srm:bid:approve|srm:bid:transfer|srm:bid:close)[[:space:]]*(,|$)'
              OR CONCAT_WS(',',web_perms,api_perms) REGEXP '(^|,)[[:space:]]*(srm:bid:void|design:srmBid:edit|design:srmBid:fields|design:srmBid:layout|design:srmBid:required|design:srmBid:buttons|design:srmBid:rows|design:srmBid:remove|design:srmBid:publish|srm:selection:query)[[:space:]]*(,|$)'
              OR CONCAT_WS(',',web_perms,api_perms) REGEXP '(^|,)[[:space:]]*(srm:selection:ratio|srm:selection:distribution|srm:selection:export|srm:selection:select|srm:rules:query|srm:rules:create|srm:rules:trial|srm:rules:publish|srm:rules:rerun|srm:rules:settings)[[:space:]]*(,|$)'
              OR CONCAT_WS(',',web_perms,api_perms) REGEXP '(^|,)[[:space:]]*(srm:rules:switch|design:srmRules:edit|design:srmRules:fields|design:srmRules:layout|design:srmRules:required|design:srmRules:buttons|design:srmRules:remove|design:srmRules:publish|srm:migration:query|srm:migration:precheck)[[:space:]]*(,|$)'
              OR CONCAT_WS(',',web_perms,api_perms) REGEXP '(^|,)[[:space:]]*(srm:migration:import|srm:migration:retry|srm:migration:resolve|srm:migration:exempt|srm:migration:reconcile|design:srmMigration:edit|design:srmMigration:fields|design:srmMigration:layout|design:srmMigration:required|design:srmMigration:buttons)[[:space:]]*(,|$)'
              OR CONCAT_WS(',',web_perms,api_perms) REGEXP '(^|,)[[:space:]]*(design:srmMigration:remove|design:srmMigration:publish|material:item:transfer|material:item:supplierHistory|material:accessory:transfer|material:accessory:supplierHistory|partner:accountChange:plaintext)[[:space:]]*(,|$)' THEN 1 END) AS conflicts
        FROM menu
    ) m
    WHERE m.conflicts=0
      AND (SELECT COUNT(*) FROM menu WHERE api_perms='design:basicPallet:webhook' AND web_perms=api_perms
           AND menu_type=3 AND visible_flag=0 AND disabled_flag=1 AND deleted=0)=1
      AND @m_partner_root IS NOT NULL
      AND @m_archive_root IS NOT NULL
      AND @m_material_item IS NOT NULL
      AND @m_material_accessory IS NOT NULL
      AND @m_partner_account_change IS NOT NULL
      AND (SELECT COUNT(*) FROM menu WHERE deleted=0 AND ((parent_id=@m_partner_root AND (sort IN (210,220,230,240,250,260,270,280,290) OR menu_name IN ('供货分类','供方准入与变更','供货组合与交接','分类评分档案','我的待办','内部询价与定标','选商监控与等级分布','评分与公司配置','供应商迁移及异常')))
              OR (parent_id=@m_archive_root AND (sort IN (21,31) OR menu_name IN ('面料库（新）','辅料库（新）')))
              OR (parent_id=@m_material_item AND (sort IN (56,57) OR menu_name IN ('主供方转供','查看曾供')))
              OR (parent_id=@m_material_accessory AND (sort IN (56,57) OR menu_name IN ('主供方转供','查看曾供')))
              OR (parent_id=@m_partner_account_change AND (sort IN (7) OR menu_name IN ('查看收款账号原文')))))=0
      AND (SELECT COUNT(*) FROM menu WHERE id NOT BETWEEN m.last_id+1 AND m.last_id+158 AND (parent_id BETWEEN m.last_id+1 AND m.last_id+158 OR context_menu_id BETWEEN m.last_id+1 AND m.last_id+158))=0
      AND (SELECT COUNT(*) FROM role_menu WHERE menu_id BETWEEN m.last_id+1 AND m.last_id+158)=0
      AND (SELECT COUNT(*) FROM user_direct_permission WHERE menu_id BETWEEN m.last_id+1 AND m.last_id+158)=0
      AND (SELECT COUNT(*) FROM role_field_permission WHERE deleted=0 AND (resource_code LIKE 'srm%'
              OR (resource_code='materialItem' AND field_code IN ('purchaseUnitText','categoryAlias','sourceId','lastSyncTime','normalizeIssue'))
              OR (resource_code='materialAccessory' AND field_code IN ('purchaseUnitText','categoryAlias','sourceId','lastSyncTime','normalizeIssue'))
              OR (resource_code='partnerAccount' AND field_code IN ('receivingBank','invoiceType','invoiceTaxRate','actualTaxRate'))
              OR (resource_code='partnerAccountChangeCreate' AND field_code IN ('receivingBank','invoiceType','invoiceTaxRate','actualTaxRate','bankName','bankCode','bankNumber','status','accountType','swiftCode','taxpayerNumber','address','phone'))
              OR (resource_code='partnerAccountChange' AND field_code IN ('receivingBank','invoiceType','invoiceTaxRate','actualTaxRate','bankName','bankCode','bankNumber','status','accountType','swiftCode','taxpayerNumber','address','phone','beforeReceivingBank','beforeInvoiceType','beforeInvoiceTaxRate','beforeActualTaxRate','beforeBankName','beforeBankCode','beforeBankNumber','beforeStatus','beforeAccountType','beforeSwiftCode','beforeTaxpayerNumber','beforeAddress','beforePhone','sourceVersion'))
              OR (resource_code='fabricPurchase' AND field_code IN ('selectionConfirmed','selectionReason'))
              OR (resource_code='fabricPurchaseCreate' AND field_code IN ('selectionConfirmed','selectionReason'))
              OR (resource_code='accessoryPurchase' AND field_code IN ('selectionConfirmed','selectionReason'))
              OR (resource_code='accessoryPurchaseCreate' AND field_code IN ('selectionConfirmed','selectionReason'))))=0
      AND (SELECT COUNT(*) FROM user_direct_permission WHERE deleted=0 AND (resource_code LIKE 'srm%'
              OR (resource_code='materialItem' AND field_code IN ('purchaseUnitText','categoryAlias','sourceId','lastSyncTime','normalizeIssue'))
              OR (resource_code='materialAccessory' AND field_code IN ('purchaseUnitText','categoryAlias','sourceId','lastSyncTime','normalizeIssue'))
              OR (resource_code='partnerAccount' AND field_code IN ('receivingBank','invoiceType','invoiceTaxRate','actualTaxRate'))
              OR (resource_code='partnerAccountChangeCreate' AND field_code IN ('receivingBank','invoiceType','invoiceTaxRate','actualTaxRate','bankName','bankCode','bankNumber','status','accountType','swiftCode','taxpayerNumber','address','phone'))
              OR (resource_code='partnerAccountChange' AND field_code IN ('receivingBank','invoiceType','invoiceTaxRate','actualTaxRate','bankName','bankCode','bankNumber','status','accountType','swiftCode','taxpayerNumber','address','phone','beforeReceivingBank','beforeInvoiceType','beforeInvoiceTaxRate','beforeActualTaxRate','beforeBankName','beforeBankCode','beforeBankNumber','beforeStatus','beforeAccountType','beforeSwiftCode','beforeTaxpayerNumber','beforeAddress','beforePhone','sourceVersion'))
              OR (resource_code='fabricPurchase' AND field_code IN ('selectionConfirmed','selectionReason'))
              OR (resource_code='fabricPurchaseCreate' AND field_code IN ('selectionConfirmed','selectionReason'))
              OR (resource_code='accessoryPurchase' AND field_code IN ('selectionConfirmed','selectionReason'))
              OR (resource_code='accessoryPurchaseCreate' AND field_code IN ('selectionConfirmed','selectionReason'))))=0
      AND (SELECT COUNT(*) FROM role_data_scope WHERE deleted=0 AND data_scope_type IN (1902,1905,1906,1908,1909))=0
      AND (SELECT COUNT(*) FROM user_direct_permission WHERE deleted=0 AND data_scope_type IN (1902,1905,1906,1908,1909))=0
);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,path,component,icon,perms_type,create_by,update_by)
VALUES (@menu_id,'SRM_DIRECTORY','供货分类',2,@m_partner_root,210,'/business/srm/directory/list','/business/srm/directory/list.vue','ApartmentOutlined',1,1,1);
SET @m_srm_directory = @menu_id;
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','查询',3,@m_srm_directory,1,'srm:directory:query','srm:directory:query',@m_srm_directory,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','新建',3,@m_srm_directory,2,'srm:directory:add','srm:directory:add',@m_srm_directory,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','修改',3,@m_srm_directory,3,'srm:directory:update','srm:directory:update',@m_srm_directory,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','启停',3,@m_srm_directory,4,'srm:directory:status','srm:directory:status',@m_srm_directory,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','供方家数联查',3,@m_srm_directory,5,'srm:directory:partners','srm:directory:partners',@m_srm_directory,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','导入预检',3,@m_srm_directory,6,'srm:directory:precheck','srm:directory:precheck',@m_srm_directory,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','编辑页面',3,@m_srm_directory,200,'design:srmDirectory:edit','design:srmDirectory:edit',@m_srm_directory,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','字段管理',3,@m_srm_directory,201,'design:srmDirectory:fields','design:srmDirectory:fields',@m_srm_directory,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','布局管理',3,@m_srm_directory,202,'design:srmDirectory:layout','design:srmDirectory:layout',@m_srm_directory,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','必填管理',3,@m_srm_directory,203,'design:srmDirectory:required','design:srmDirectory:required',@m_srm_directory,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','按钮管理',3,@m_srm_directory,204,'design:srmDirectory:buttons','design:srmDirectory:buttons',@m_srm_directory,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','删除动态字段',3,@m_srm_directory,206,'design:srmDirectory:remove','design:srmDirectory:remove',@m_srm_directory,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','发布页面',3,@m_srm_directory,207,'design:srmDirectory:publish','design:srmDirectory:publish',@m_srm_directory,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,path,component,icon,perms_type,create_by,update_by)
VALUES (@menu_id,'SRM_PROFILE','供方准入与变更',2,@m_partner_root,220,'/business/srm/profile/list','/business/srm/profile/list.vue','TeamOutlined',1,1,1);
SET @m_srm_profile = @menu_id;
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','查询',3,@m_srm_profile,1,'srm:profile:query','srm:profile:query',@m_srm_profile,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','准入',3,@m_srm_profile,2,'srm:profile:admit','srm:profile:admit',@m_srm_profile,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','资料及开票变更',3,@m_srm_profile,3,'srm:profile:change','srm:profile:change',@m_srm_profile,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','启停清退',3,@m_srm_profile,4,'srm:profile:status','srm:profile:status',@m_srm_profile,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','总监审批',3,@m_srm_profile,5,'srm:profile:approve','srm:profile:approve',@m_srm_profile,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','财务复核',3,@m_srm_profile,6,'srm:profile:finance','srm:profile:finance',@m_srm_profile,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','撤回',3,@m_srm_profile,7,'srm:profile:withdraw','srm:profile:withdraw',@m_srm_profile,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','查看证照',3,@m_srm_profile,8,'srm:profile:proof','srm:profile:proof',@m_srm_profile,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','档案编辑页面',3,@m_srm_profile,200,'design:srmProfile:edit','design:srmProfile:edit',@m_srm_profile,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','档案字段管理',3,@m_srm_profile,201,'design:srmProfile:fields','design:srmProfile:fields',@m_srm_profile,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','档案布局管理',3,@m_srm_profile,202,'design:srmProfile:layout','design:srmProfile:layout',@m_srm_profile,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','档案必填管理',3,@m_srm_profile,203,'design:srmProfile:required','design:srmProfile:required',@m_srm_profile,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','档案按钮管理',3,@m_srm_profile,204,'design:srmProfile:buttons','design:srmProfile:buttons',@m_srm_profile,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','档案删除动态字段',3,@m_srm_profile,206,'design:srmProfile:remove','design:srmProfile:remove',@m_srm_profile,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','档案发布页面',3,@m_srm_profile,207,'design:srmProfile:publish','design:srmProfile:publish',@m_srm_profile,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','申请编辑页面',3,@m_srm_profile,210,'design:srmProfileChange:edit','design:srmProfileChange:edit',@m_srm_profile,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','申请字段管理',3,@m_srm_profile,211,'design:srmProfileChange:fields','design:srmProfileChange:fields',@m_srm_profile,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','申请布局管理',3,@m_srm_profile,212,'design:srmProfileChange:layout','design:srmProfileChange:layout',@m_srm_profile,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','申请必填管理',3,@m_srm_profile,213,'design:srmProfileChange:required','design:srmProfileChange:required',@m_srm_profile,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','申请按钮管理',3,@m_srm_profile,214,'design:srmProfileChange:buttons','design:srmProfileChange:buttons',@m_srm_profile,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','申请删除动态字段',3,@m_srm_profile,216,'design:srmProfileChange:remove','design:srmProfileChange:remove',@m_srm_profile,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','申请发布页面',3,@m_srm_profile,217,'design:srmProfileChange:publish','design:srmProfileChange:publish',@m_srm_profile,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,path,component,icon,perms_type,create_by,update_by)
VALUES (@menu_id,'SRM_RELATION','供货组合与交接',2,@m_partner_root,230,'/business/srm/relation/list','/business/srm/relation/list.vue','LinkOutlined',1,1,1);
SET @m_srm_relation = @menu_id;
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','查询',3,@m_srm_relation,1,'srm:relation:query','srm:relation:query',@m_srm_relation,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','追加分类',3,@m_srm_relation,2,'srm:relation:add','srm:relation:add',@m_srm_relation,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','切换主要分类',3,@m_srm_relation,3,'srm:relation:primary','srm:relation:primary',@m_srm_relation,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','解除关联',3,@m_srm_relation,4,'srm:relation:remove','srm:relation:remove',@m_srm_relation,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','恢复关联',3,@m_srm_relation,5,'srm:relation:restore','srm:relation:restore',@m_srm_relation,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','申请变更合作状态',3,@m_srm_relation,6,'srm:relation:state','srm:relation:state',@m_srm_relation,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','交接',3,@m_srm_relation,7,'srm:relation:transfer','srm:relation:transfer',@m_srm_relation,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','离职代发',3,@m_srm_relation,8,'srm:relation:delegate','srm:relation:delegate',@m_srm_relation,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','负责人审批',3,@m_srm_relation,9,'srm:relation:approve','srm:relation:approve',@m_srm_relation,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','接手确认',3,@m_srm_relation,10,'srm:relation:accept','srm:relation:accept',@m_srm_relation,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','撤回',3,@m_srm_relation,11,'srm:relation:withdraw','srm:relation:withdraw',@m_srm_relation,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','编辑组合扩展',3,@m_srm_relation,12,'srm:relation:update','srm:relation:update',@m_srm_relation,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','组合编辑页面',3,@m_srm_relation,200,'design:srmRelation:edit','design:srmRelation:edit',@m_srm_relation,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','组合字段管理',3,@m_srm_relation,201,'design:srmRelation:fields','design:srmRelation:fields',@m_srm_relation,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','组合布局管理',3,@m_srm_relation,202,'design:srmRelation:layout','design:srmRelation:layout',@m_srm_relation,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','组合必填管理',3,@m_srm_relation,203,'design:srmRelation:required','design:srmRelation:required',@m_srm_relation,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','组合按钮管理',3,@m_srm_relation,204,'design:srmRelation:buttons','design:srmRelation:buttons',@m_srm_relation,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','组合删除动态字段',3,@m_srm_relation,206,'design:srmRelation:remove','design:srmRelation:remove',@m_srm_relation,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','组合发布页面',3,@m_srm_relation,207,'design:srmRelation:publish','design:srmRelation:publish',@m_srm_relation,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','申请编辑页面',3,@m_srm_relation,210,'design:srmRelationChange:edit','design:srmRelationChange:edit',@m_srm_relation,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','申请字段管理',3,@m_srm_relation,211,'design:srmRelationChange:fields','design:srmRelationChange:fields',@m_srm_relation,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','申请布局管理',3,@m_srm_relation,212,'design:srmRelationChange:layout','design:srmRelationChange:layout',@m_srm_relation,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','申请必填管理',3,@m_srm_relation,213,'design:srmRelationChange:required','design:srmRelationChange:required',@m_srm_relation,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','申请按钮管理',3,@m_srm_relation,214,'design:srmRelationChange:buttons','design:srmRelationChange:buttons',@m_srm_relation,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','申请删除动态字段',3,@m_srm_relation,216,'design:srmRelationChange:remove','design:srmRelationChange:remove',@m_srm_relation,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','申请发布页面',3,@m_srm_relation,217,'design:srmRelationChange:publish','design:srmRelationChange:publish',@m_srm_relation,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,path,component,icon,perms_type,create_by,update_by)
VALUES (@menu_id,'SRM_SCORE','分类评分档案',2,@m_partner_root,240,'/business/srm/score/list','/business/srm/score/list.vue','StarOutlined',1,1,1);
SET @m_srm_score = @menu_id;
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','查询',3,@m_srm_score,1,'srm:score:query','srm:score:query',@m_srm_score,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','提交评估',3,@m_srm_score,2,'srm:score:submit','srm:score:submit',@m_srm_score,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','审批',3,@m_srm_score,3,'srm:score:approve','srm:score:approve',@m_srm_score,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','撤回',3,@m_srm_score,4,'srm:score:withdraw','srm:score:withdraw',@m_srm_score,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','查看历史',3,@m_srm_score,5,'srm:score:history','srm:score:history',@m_srm_score,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','失效审批人改派',3,@m_srm_score,6,'srm:score:reassign','srm:score:reassign',@m_srm_score,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','查看评分证据',3,@m_srm_score,20,'srm:evidence:query','srm:evidence:query',@m_srm_score,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','编辑页面',3,@m_srm_score,200,'design:srmScore:edit','design:srmScore:edit',@m_srm_score,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','字段管理',3,@m_srm_score,201,'design:srmScore:fields','design:srmScore:fields',@m_srm_score,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','布局管理',3,@m_srm_score,202,'design:srmScore:layout','design:srmScore:layout',@m_srm_score,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','必填管理',3,@m_srm_score,203,'design:srmScore:required','design:srmScore:required',@m_srm_score,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','按钮管理',3,@m_srm_score,204,'design:srmScore:buttons','design:srmScore:buttons',@m_srm_score,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','明细列管理',3,@m_srm_score,205,'design:srmScore:rows','design:srmScore:rows',@m_srm_score,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','删除动态字段',3,@m_srm_score,206,'design:srmScore:remove','design:srmScore:remove',@m_srm_score,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','发布页面',3,@m_srm_score,207,'design:srmScore:publish','design:srmScore:publish',@m_srm_score,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,path,component,icon,perms_type,create_by,update_by)
VALUES (@menu_id,'SRM_REVIEW','我的待办',2,@m_partner_root,250,'/business/srm/review/list','/business/srm/review/list.vue','ScheduleOutlined',1,1,1);
SET @m_srm_review = @menu_id;
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','查询',3,@m_srm_review,1,'srm:review:query','srm:review:query',@m_srm_review,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','保持原评分',3,@m_srm_review,2,'srm:review:keep','srm:review:keep',@m_srm_review,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','批量保持',3,@m_srm_review,3,'srm:review:batchKeep','srm:review:batchKeep',@m_srm_review,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','补扫与重试提醒',3,@m_srm_review,4,'srm:review:scan','srm:review:scan',@m_srm_review,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','查看待认领',3,@m_srm_review,5,'srm:review:exceptions','srm:review:exceptions',@m_srm_review,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','编辑页面',3,@m_srm_review,200,'design:srmReview:edit','design:srmReview:edit',@m_srm_review,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','字段管理',3,@m_srm_review,201,'design:srmReview:fields','design:srmReview:fields',@m_srm_review,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','布局管理',3,@m_srm_review,202,'design:srmReview:layout','design:srmReview:layout',@m_srm_review,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','必填管理',3,@m_srm_review,203,'design:srmReview:required','design:srmReview:required',@m_srm_review,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','按钮管理',3,@m_srm_review,204,'design:srmReview:buttons','design:srmReview:buttons',@m_srm_review,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','删除动态字段',3,@m_srm_review,206,'design:srmReview:remove','design:srmReview:remove',@m_srm_review,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','发布页面',3,@m_srm_review,207,'design:srmReview:publish','design:srmReview:publish',@m_srm_review,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,path,component,icon,perms_type,create_by,update_by)
VALUES (@menu_id,'SRM_BID','内部询价与定标',2,@m_partner_root,260,'/business/srm/bid/list','/business/srm/bid/list.vue','AuditOutlined',1,1,1);
SET @m_srm_bid = @menu_id;
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','查询',3,@m_srm_bid,1,'srm:bid:query','srm:bid:query',@m_srm_bid,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','新建需求',3,@m_srm_bid,2,'srm:bid:add','srm:bid:add',@m_srm_bid,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','分配',3,@m_srm_bid,3,'srm:bid:assign','srm:bid:assign',@m_srm_bid,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','撤回',3,@m_srm_bid,4,'srm:bid:withdraw','srm:bid:withdraw',@m_srm_bid,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','代录报价',3,@m_srm_bid,5,'srm:bid:quote','srm:bid:quote',@m_srm_bid,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','查看各家报价与比价',3,@m_srm_bid,6,'srm:bid:compare','srm:bid:compare',@m_srm_bid,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','申请定标',3,@m_srm_bid,7,'srm:bid:award','srm:bid:award',@m_srm_bid,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','申请重报',3,@m_srm_bid,8,'srm:bid:reopen','srm:bid:reopen',@m_srm_bid,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','申请换标',3,@m_srm_bid,9,'srm:bid:change','srm:bid:change',@m_srm_bid,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','审批',3,@m_srm_bid,10,'srm:bid:approve','srm:bid:approve',@m_srm_bid,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','转采购价或关联外协',3,@m_srm_bid,11,'srm:bid:transfer','srm:bid:transfer',@m_srm_bid,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','强制结束',3,@m_srm_bid,12,'srm:bid:close','srm:bid:close',@m_srm_bid,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','作废',3,@m_srm_bid,13,'srm:bid:void','srm:bid:void',@m_srm_bid,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','编辑页面',3,@m_srm_bid,200,'design:srmBid:edit','design:srmBid:edit',@m_srm_bid,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','字段管理',3,@m_srm_bid,201,'design:srmBid:fields','design:srmBid:fields',@m_srm_bid,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','布局管理',3,@m_srm_bid,202,'design:srmBid:layout','design:srmBid:layout',@m_srm_bid,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','必填管理',3,@m_srm_bid,203,'design:srmBid:required','design:srmBid:required',@m_srm_bid,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','按钮管理',3,@m_srm_bid,204,'design:srmBid:buttons','design:srmBid:buttons',@m_srm_bid,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','明细列管理',3,@m_srm_bid,205,'design:srmBid:rows','design:srmBid:rows',@m_srm_bid,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','删除动态字段',3,@m_srm_bid,206,'design:srmBid:remove','design:srmBid:remove',@m_srm_bid,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','发布页面',3,@m_srm_bid,207,'design:srmBid:publish','design:srmBid:publish',@m_srm_bid,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,path,component,icon,perms_type,create_by,update_by)
VALUES (@menu_id,'SRM_SELECTION','选商监控与等级分布',2,@m_partner_root,270,'/business/srm/selection/list','/business/srm/selection/list.vue','BarChartOutlined',1,1,1);
SET @m_srm_selection = @menu_id;
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','查看未选明细及异常',3,@m_srm_selection,1,'srm:selection:query','srm:selection:query',@m_srm_selection,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','采购未选比例',3,@m_srm_selection,2,'srm:selection:ratio','srm:selection:ratio',@m_srm_selection,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','等级分布与下钻',3,@m_srm_selection,3,'srm:selection:distribution','srm:selection:distribution',@m_srm_selection,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','导出',3,@m_srm_selection,4,'srm:selection:export','srm:selection:export',@m_srm_selection,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','候选选商',3,@m_srm_selection,5,'srm:selection:select','srm:selection:select',@m_srm_selection,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,path,component,icon,perms_type,create_by,update_by)
VALUES (@menu_id,'SRM_RULES','评分与公司配置',2,@m_partner_root,280,'/business/srm/rules/list','/business/srm/rules/list.vue','SettingOutlined',1,1,1);
SET @m_srm_rules = @menu_id;
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','查看',3,@m_srm_rules,1,'srm:rules:query','srm:rules:query',@m_srm_rules,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','新增版本',3,@m_srm_rules,2,'srm:rules:create','srm:rules:create',@m_srm_rules,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','试算',3,@m_srm_rules,3,'srm:rules:trial','srm:rules:trial',@m_srm_rules,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','发布规则',3,@m_srm_rules,4,'srm:rules:publish','srm:rules:publish',@m_srm_rules,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','重算',3,@m_srm_rules,5,'srm:rules:rerun','srm:rules:rerun',@m_srm_rules,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','组织与周期',3,@m_srm_rules,6,'srm:rules:settings','srm:rules:settings',@m_srm_rules,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','启停',3,@m_srm_rules,7,'srm:rules:switch','srm:rules:switch',@m_srm_rules,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','编辑页面',3,@m_srm_rules,200,'design:srmRules:edit','design:srmRules:edit',@m_srm_rules,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','字段管理',3,@m_srm_rules,201,'design:srmRules:fields','design:srmRules:fields',@m_srm_rules,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','布局管理',3,@m_srm_rules,202,'design:srmRules:layout','design:srmRules:layout',@m_srm_rules,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','必填管理',3,@m_srm_rules,203,'design:srmRules:required','design:srmRules:required',@m_srm_rules,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','按钮管理',3,@m_srm_rules,204,'design:srmRules:buttons','design:srmRules:buttons',@m_srm_rules,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','删除动态字段',3,@m_srm_rules,206,'design:srmRules:remove','design:srmRules:remove',@m_srm_rules,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','发布页面',3,@m_srm_rules,207,'design:srmRules:publish','design:srmRules:publish',@m_srm_rules,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,path,component,icon,perms_type,create_by,update_by)
VALUES (@menu_id,'SRM_MIGRATION','供应商迁移及异常',2,@m_partner_root,290,'/business/srm/migration/list','/business/srm/migration/list.vue','ImportOutlined',1,1,1);
SET @m_srm_migration = @menu_id;
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','查询迁移批次',3,@m_srm_migration,1,'srm:migration:query','srm:migration:query',@m_srm_migration,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','登记与预检',3,@m_srm_migration,2,'srm:migration:precheck','srm:migration:precheck',@m_srm_migration,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','确认受控导入',3,@m_srm_migration,3,'srm:migration:import','srm:migration:import',@m_srm_migration,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','重跑预检',3,@m_srm_migration,4,'srm:migration:retry','srm:migration:retry',@m_srm_migration,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','处理异常',3,@m_srm_migration,5,'srm:migration:resolve','srm:migration:resolve',@m_srm_migration,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','评分免审',3,@m_srm_migration,6,'srm:migration:exempt','srm:migration:exempt',@m_srm_migration,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','查看旧衣智差异',3,@m_srm_migration,7,'srm:migration:reconcile','srm:migration:reconcile',@m_srm_migration,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','编辑页面',3,@m_srm_migration,200,'design:srmMigration:edit','design:srmMigration:edit',@m_srm_migration,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','字段管理',3,@m_srm_migration,201,'design:srmMigration:fields','design:srmMigration:fields',@m_srm_migration,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','布局管理',3,@m_srm_migration,202,'design:srmMigration:layout','design:srmMigration:layout',@m_srm_migration,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','必填管理',3,@m_srm_migration,203,'design:srmMigration:required','design:srmMigration:required',@m_srm_migration,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','按钮管理',3,@m_srm_migration,204,'design:srmMigration:buttons','design:srmMigration:buttons',@m_srm_migration,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','删除动态字段',3,@m_srm_migration,206,'design:srmMigration:remove','design:srmMigration:remove',@m_srm_migration,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','发布页面',3,@m_srm_migration,207,'design:srmMigration:publish','design:srmMigration:publish',@m_srm_migration,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,path,component,icon,perms_type,create_by,update_by)
VALUES (@menu_id,'MATERIAL_FABRIC_LIBRARY','面料库（新）',2,@m_archive_root,21,'/business/material/fabric-library/list','/business/material/fabric-library/list.vue','SkinOutlined',1,1,1);
SET @m_material_fabric_library = @menu_id;
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','主供方转供',3,@m_material_item,56,'material:item:transfer','material:item:transfer',@m_material_item,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','查看曾供',3,@m_material_item,57,'material:item:supplierHistory','material:item:supplierHistory',@m_material_item,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,path,component,icon,perms_type,create_by,update_by)
VALUES (@menu_id,'MATERIAL_ACCESSORY_LIBRARY','辅料库（新）',2,@m_archive_root,31,'/business/material/accessory-library/list','/business/material/accessory-library/list.vue','SkinOutlined',1,1,1);
SET @m_material_accessory_library = @menu_id;
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','主供方转供',3,@m_material_accessory,56,'material:accessory:transfer','material:accessory:transfer',@m_material_accessory,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','查看曾供',3,@m_material_accessory,57,'material:accessory:supplierHistory','material:accessory:supplierHistory',@m_material_accessory,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','查看收款账号原文',3,@m_partner_account_change,7,'partner:accountChange:plaintext','partner:accountChange:plaintext',@m_partner_account_change,1,1,1);
COMMIT;
