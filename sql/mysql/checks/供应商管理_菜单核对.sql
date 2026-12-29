-- .129 执行前、执行后首次授权前各核对一次。非预期值立即停止，核对原库、备份、预定升级版本及历史授权。
-- 第 1 组首尾编号不变，baseline 恒为 1，occupied_keys 和 block_size 由 0 变为 158，其余均为 0。
WITH start_menu AS (
    SELECT COALESCE(MIN(CASE WHEN menu_no='SRM_DIRECTORY' THEN id END)-1,MAX(id),0) AS last_id FROM menu
)
SELECT m.last_id+1 AS first_id,m.last_id+158 AS last_id,
       (SELECT COUNT(*) FROM menu WHERE api_perms='design:basicPallet:webhook' AND web_perms=api_perms
           AND menu_type=3 AND visible_flag=0 AND disabled_flag=1 AND deleted=0) AS baseline,
       (SELECT COUNT(*) FROM menu WHERE menu_no IN ('SRM_DIRECTORY','SRM_PROFILE','SRM_RELATION','SRM_SCORE','SRM_REVIEW','SRM_BID','SRM_SELECTION','SRM_RULES','SRM_MIGRATION','MATERIAL_FABRIC_LIBRARY','MATERIAL_ACCESSORY_LIBRARY')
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
              OR CONCAT_WS(',',web_perms,api_perms) REGEXP '(^|,)[[:space:]]*(design:srmMigration:remove|design:srmMigration:publish|material:item:transfer|material:item:supplierHistory|material:accessory:transfer|material:accessory:supplierHistory|partner:accountChange:plaintext)[[:space:]]*(,|$)') AS occupied_keys,
       (SELECT COUNT(*) FROM menu WHERE id BETWEEN m.last_id+1 AND m.last_id+158) AS block_size,
       (SELECT COUNT(*) FROM menu WHERE id NOT BETWEEN m.last_id+1 AND m.last_id+158 AND (parent_id BETWEEN m.last_id+1 AND m.last_id+158 OR context_menu_id BETWEEN m.last_id+1 AND m.last_id+158)) AS stray_links,
       (SELECT COUNT(*) FROM role_menu WHERE menu_id BETWEEN m.last_id+1 AND m.last_id+158) AS role_grants,
       (SELECT COUNT(*) FROM user_direct_permission WHERE menu_id BETWEEN m.last_id+1 AND m.last_id+158) AS direct_grants,
       (SELECT COUNT(*) FROM role_field_permission WHERE deleted=0 AND (resource_code LIKE 'srm%'
              OR (resource_code='materialItem' AND field_code IN ('purchaseUnitText','categoryAlias','sourceId','lastSyncTime','normalizeIssue'))
              OR (resource_code='materialAccessory' AND field_code IN ('purchaseUnitText','categoryAlias','sourceId','lastSyncTime','normalizeIssue'))
              OR (resource_code='partnerAccount' AND field_code IN ('receivingBank','invoiceType','invoiceTaxRate','actualTaxRate'))
              OR (resource_code='partnerAccountChangeCreate' AND field_code IN ('receivingBank','invoiceType','invoiceTaxRate','actualTaxRate','bankName','bankCode','bankNumber','status','accountType','swiftCode','taxpayerNumber','address','phone'))
              OR (resource_code='partnerAccountChange' AND field_code IN ('receivingBank','invoiceType','invoiceTaxRate','actualTaxRate','bankName','bankCode','bankNumber','status','accountType','swiftCode','taxpayerNumber','address','phone','beforeReceivingBank','beforeInvoiceType','beforeInvoiceTaxRate','beforeActualTaxRate','beforeBankName','beforeBankCode','beforeBankNumber','beforeStatus','beforeAccountType','beforeSwiftCode','beforeTaxpayerNumber','beforeAddress','beforePhone','sourceVersion'))
              OR (resource_code='fabricPurchase' AND field_code IN ('selectionConfirmed','selectionReason'))
              OR (resource_code='fabricPurchaseCreate' AND field_code IN ('selectionConfirmed','selectionReason'))
              OR (resource_code='accessoryPurchase' AND field_code IN ('selectionConfirmed','selectionReason'))
              OR (resource_code='accessoryPurchaseCreate' AND field_code IN ('selectionConfirmed','selectionReason')))) AS role_fields,
       (SELECT COUNT(*) FROM user_direct_permission WHERE deleted=0 AND (resource_code LIKE 'srm%'
              OR (resource_code='materialItem' AND field_code IN ('purchaseUnitText','categoryAlias','sourceId','lastSyncTime','normalizeIssue'))
              OR (resource_code='materialAccessory' AND field_code IN ('purchaseUnitText','categoryAlias','sourceId','lastSyncTime','normalizeIssue'))
              OR (resource_code='partnerAccount' AND field_code IN ('receivingBank','invoiceType','invoiceTaxRate','actualTaxRate'))
              OR (resource_code='partnerAccountChangeCreate' AND field_code IN ('receivingBank','invoiceType','invoiceTaxRate','actualTaxRate','bankName','bankCode','bankNumber','status','accountType','swiftCode','taxpayerNumber','address','phone'))
              OR (resource_code='partnerAccountChange' AND field_code IN ('receivingBank','invoiceType','invoiceTaxRate','actualTaxRate','bankName','bankCode','bankNumber','status','accountType','swiftCode','taxpayerNumber','address','phone','beforeReceivingBank','beforeInvoiceType','beforeInvoiceTaxRate','beforeActualTaxRate','beforeBankName','beforeBankCode','beforeBankNumber','beforeStatus','beforeAccountType','beforeSwiftCode','beforeTaxpayerNumber','beforeAddress','beforePhone','sourceVersion'))
              OR (resource_code='fabricPurchase' AND field_code IN ('selectionConfirmed','selectionReason'))
              OR (resource_code='fabricPurchaseCreate' AND field_code IN ('selectionConfirmed','selectionReason'))
              OR (resource_code='accessoryPurchase' AND field_code IN ('selectionConfirmed','selectionReason'))
              OR (resource_code='accessoryPurchaseCreate' AND field_code IN ('selectionConfirmed','selectionReason')))) AS direct_fields,
       (SELECT COUNT(*) FROM role_data_scope WHERE deleted=0 AND data_scope_type IN (1902,1905,1906,1908,1909)) AS role_scopes,
       (SELECT COUNT(*) FROM user_direct_permission WHERE deleted=0 AND data_scope_type IN (1902,1905,1906,1908,1909)) AS direct_scopes
FROM start_menu m;

-- 第 2 组共 158 行。prerequisites 恒为 1。occupied_slots 和 valid_count 均由 0 变为 1。
-- 旧菜单、角色与个人授权另与备份核对，开放应用按配套接口检查脚本核对。
WITH expected AS (
    SELECT CONVERT(node_key USING utf8mb4) COLLATE utf8mb4_0900_as_cs AS node_key,
           CONVERT(anchor_key USING utf8mb4) COLLATE utf8mb4_0900_as_cs AS anchor_key,
           CONVERT(parent_key USING utf8mb4) COLLATE utf8mb4_0900_as_cs AS parent_key,
           CONVERT(title USING utf8mb4) COLLATE utf8mb4_0900_as_cs AS title,
           seq,
           kind,
           CONVERT(route USING utf8mb4) COLLATE utf8mb4_0900_as_cs AS route,
           CONVERT(glyph USING utf8mb4) COLLATE utf8mb4_0900_as_cs AS glyph,
           step_id
    FROM (VALUES
        ROW('SRM_DIRECTORY','PARTNER_ROOT','PARTNER_ROOT','供货分类',210,2,'/business/srm/directory/list','ApartmentOutlined',0),
        ROW('srm:directory:query','PARTNER_ROOT','SRM_DIRECTORY','查询',1,3,'','',1),
        ROW('srm:directory:add','PARTNER_ROOT','SRM_DIRECTORY','新建',2,3,'','',2),
        ROW('srm:directory:update','PARTNER_ROOT','SRM_DIRECTORY','修改',3,3,'','',3),
        ROW('srm:directory:status','PARTNER_ROOT','SRM_DIRECTORY','启停',4,3,'','',4),
        ROW('srm:directory:partners','PARTNER_ROOT','SRM_DIRECTORY','供方家数联查',5,3,'','',5),
        ROW('srm:directory:precheck','PARTNER_ROOT','SRM_DIRECTORY','导入预检',6,3,'','',6),
        ROW('design:srmDirectory:edit','PARTNER_ROOT','SRM_DIRECTORY','编辑页面',200,3,'','',7),
        ROW('design:srmDirectory:fields','PARTNER_ROOT','SRM_DIRECTORY','字段管理',201,3,'','',8),
        ROW('design:srmDirectory:layout','PARTNER_ROOT','SRM_DIRECTORY','布局管理',202,3,'','',9),
        ROW('design:srmDirectory:required','PARTNER_ROOT','SRM_DIRECTORY','必填管理',203,3,'','',10),
        ROW('design:srmDirectory:buttons','PARTNER_ROOT','SRM_DIRECTORY','按钮管理',204,3,'','',11),
        ROW('design:srmDirectory:remove','PARTNER_ROOT','SRM_DIRECTORY','删除动态字段',206,3,'','',12),
        ROW('design:srmDirectory:publish','PARTNER_ROOT','SRM_DIRECTORY','发布页面',207,3,'','',13),
        ROW('SRM_PROFILE','PARTNER_ROOT','PARTNER_ROOT','供方准入与变更',220,2,'/business/srm/profile/list','TeamOutlined',14),
        ROW('srm:profile:query','PARTNER_ROOT','SRM_PROFILE','查询',1,3,'','',15),
        ROW('srm:profile:admit','PARTNER_ROOT','SRM_PROFILE','准入',2,3,'','',16),
        ROW('srm:profile:change','PARTNER_ROOT','SRM_PROFILE','资料及开票变更',3,3,'','',17),
        ROW('srm:profile:status','PARTNER_ROOT','SRM_PROFILE','启停清退',4,3,'','',18),
        ROW('srm:profile:approve','PARTNER_ROOT','SRM_PROFILE','总监审批',5,3,'','',19),
        ROW('srm:profile:finance','PARTNER_ROOT','SRM_PROFILE','财务复核',6,3,'','',20),
        ROW('srm:profile:withdraw','PARTNER_ROOT','SRM_PROFILE','撤回',7,3,'','',21),
        ROW('srm:profile:proof','PARTNER_ROOT','SRM_PROFILE','查看证照',8,3,'','',22),
        ROW('design:srmProfile:edit','PARTNER_ROOT','SRM_PROFILE','档案编辑页面',200,3,'','',23),
        ROW('design:srmProfile:fields','PARTNER_ROOT','SRM_PROFILE','档案字段管理',201,3,'','',24),
        ROW('design:srmProfile:layout','PARTNER_ROOT','SRM_PROFILE','档案布局管理',202,3,'','',25),
        ROW('design:srmProfile:required','PARTNER_ROOT','SRM_PROFILE','档案必填管理',203,3,'','',26),
        ROW('design:srmProfile:buttons','PARTNER_ROOT','SRM_PROFILE','档案按钮管理',204,3,'','',27),
        ROW('design:srmProfile:remove','PARTNER_ROOT','SRM_PROFILE','档案删除动态字段',206,3,'','',28),
        ROW('design:srmProfile:publish','PARTNER_ROOT','SRM_PROFILE','档案发布页面',207,3,'','',29),
        ROW('design:srmProfileChange:edit','PARTNER_ROOT','SRM_PROFILE','申请编辑页面',210,3,'','',30),
        ROW('design:srmProfileChange:fields','PARTNER_ROOT','SRM_PROFILE','申请字段管理',211,3,'','',31),
        ROW('design:srmProfileChange:layout','PARTNER_ROOT','SRM_PROFILE','申请布局管理',212,3,'','',32),
        ROW('design:srmProfileChange:required','PARTNER_ROOT','SRM_PROFILE','申请必填管理',213,3,'','',33),
        ROW('design:srmProfileChange:buttons','PARTNER_ROOT','SRM_PROFILE','申请按钮管理',214,3,'','',34),
        ROW('design:srmProfileChange:remove','PARTNER_ROOT','SRM_PROFILE','申请删除动态字段',216,3,'','',35),
        ROW('design:srmProfileChange:publish','PARTNER_ROOT','SRM_PROFILE','申请发布页面',217,3,'','',36),
        ROW('SRM_RELATION','PARTNER_ROOT','PARTNER_ROOT','供货组合与交接',230,2,'/business/srm/relation/list','LinkOutlined',37),
        ROW('srm:relation:query','PARTNER_ROOT','SRM_RELATION','查询',1,3,'','',38),
        ROW('srm:relation:add','PARTNER_ROOT','SRM_RELATION','追加分类',2,3,'','',39),
        ROW('srm:relation:primary','PARTNER_ROOT','SRM_RELATION','切换主要分类',3,3,'','',40),
        ROW('srm:relation:remove','PARTNER_ROOT','SRM_RELATION','解除关联',4,3,'','',41),
        ROW('srm:relation:restore','PARTNER_ROOT','SRM_RELATION','恢复关联',5,3,'','',42),
        ROW('srm:relation:state','PARTNER_ROOT','SRM_RELATION','申请变更合作状态',6,3,'','',43),
        ROW('srm:relation:transfer','PARTNER_ROOT','SRM_RELATION','交接',7,3,'','',44),
        ROW('srm:relation:delegate','PARTNER_ROOT','SRM_RELATION','离职代发',8,3,'','',45),
        ROW('srm:relation:approve','PARTNER_ROOT','SRM_RELATION','负责人审批',9,3,'','',46),
        ROW('srm:relation:accept','PARTNER_ROOT','SRM_RELATION','接手确认',10,3,'','',47),
        ROW('srm:relation:withdraw','PARTNER_ROOT','SRM_RELATION','撤回',11,3,'','',48),
        ROW('srm:relation:update','PARTNER_ROOT','SRM_RELATION','编辑组合扩展',12,3,'','',49),
        ROW('design:srmRelation:edit','PARTNER_ROOT','SRM_RELATION','组合编辑页面',200,3,'','',50),
        ROW('design:srmRelation:fields','PARTNER_ROOT','SRM_RELATION','组合字段管理',201,3,'','',51),
        ROW('design:srmRelation:layout','PARTNER_ROOT','SRM_RELATION','组合布局管理',202,3,'','',52),
        ROW('design:srmRelation:required','PARTNER_ROOT','SRM_RELATION','组合必填管理',203,3,'','',53),
        ROW('design:srmRelation:buttons','PARTNER_ROOT','SRM_RELATION','组合按钮管理',204,3,'','',54),
        ROW('design:srmRelation:remove','PARTNER_ROOT','SRM_RELATION','组合删除动态字段',206,3,'','',55),
        ROW('design:srmRelation:publish','PARTNER_ROOT','SRM_RELATION','组合发布页面',207,3,'','',56),
        ROW('design:srmRelationChange:edit','PARTNER_ROOT','SRM_RELATION','申请编辑页面',210,3,'','',57),
        ROW('design:srmRelationChange:fields','PARTNER_ROOT','SRM_RELATION','申请字段管理',211,3,'','',58),
        ROW('design:srmRelationChange:layout','PARTNER_ROOT','SRM_RELATION','申请布局管理',212,3,'','',59),
        ROW('design:srmRelationChange:required','PARTNER_ROOT','SRM_RELATION','申请必填管理',213,3,'','',60),
        ROW('design:srmRelationChange:buttons','PARTNER_ROOT','SRM_RELATION','申请按钮管理',214,3,'','',61),
        ROW('design:srmRelationChange:remove','PARTNER_ROOT','SRM_RELATION','申请删除动态字段',216,3,'','',62),
        ROW('design:srmRelationChange:publish','PARTNER_ROOT','SRM_RELATION','申请发布页面',217,3,'','',63),
        ROW('SRM_SCORE','PARTNER_ROOT','PARTNER_ROOT','分类评分档案',240,2,'/business/srm/score/list','StarOutlined',64),
        ROW('srm:score:query','PARTNER_ROOT','SRM_SCORE','查询',1,3,'','',65),
        ROW('srm:score:submit','PARTNER_ROOT','SRM_SCORE','提交评估',2,3,'','',66),
        ROW('srm:score:approve','PARTNER_ROOT','SRM_SCORE','审批',3,3,'','',67),
        ROW('srm:score:withdraw','PARTNER_ROOT','SRM_SCORE','撤回',4,3,'','',68),
        ROW('srm:score:history','PARTNER_ROOT','SRM_SCORE','查看历史',5,3,'','',69),
        ROW('srm:score:reassign','PARTNER_ROOT','SRM_SCORE','失效审批人改派',6,3,'','',70),
        ROW('srm:evidence:query','PARTNER_ROOT','SRM_SCORE','查看评分证据',20,3,'','',71),
        ROW('design:srmScore:edit','PARTNER_ROOT','SRM_SCORE','编辑页面',200,3,'','',72),
        ROW('design:srmScore:fields','PARTNER_ROOT','SRM_SCORE','字段管理',201,3,'','',73),
        ROW('design:srmScore:layout','PARTNER_ROOT','SRM_SCORE','布局管理',202,3,'','',74),
        ROW('design:srmScore:required','PARTNER_ROOT','SRM_SCORE','必填管理',203,3,'','',75),
        ROW('design:srmScore:buttons','PARTNER_ROOT','SRM_SCORE','按钮管理',204,3,'','',76),
        ROW('design:srmScore:rows','PARTNER_ROOT','SRM_SCORE','明细列管理',205,3,'','',77),
        ROW('design:srmScore:remove','PARTNER_ROOT','SRM_SCORE','删除动态字段',206,3,'','',78),
        ROW('design:srmScore:publish','PARTNER_ROOT','SRM_SCORE','发布页面',207,3,'','',79),
        ROW('SRM_REVIEW','PARTNER_ROOT','PARTNER_ROOT','我的待办',250,2,'/business/srm/review/list','ScheduleOutlined',80),
        ROW('srm:review:query','PARTNER_ROOT','SRM_REVIEW','查询',1,3,'','',81),
        ROW('srm:review:keep','PARTNER_ROOT','SRM_REVIEW','保持原评分',2,3,'','',82),
        ROW('srm:review:batchKeep','PARTNER_ROOT','SRM_REVIEW','批量保持',3,3,'','',83),
        ROW('srm:review:scan','PARTNER_ROOT','SRM_REVIEW','补扫与重试提醒',4,3,'','',84),
        ROW('srm:review:exceptions','PARTNER_ROOT','SRM_REVIEW','查看待认领',5,3,'','',85),
        ROW('design:srmReview:edit','PARTNER_ROOT','SRM_REVIEW','编辑页面',200,3,'','',86),
        ROW('design:srmReview:fields','PARTNER_ROOT','SRM_REVIEW','字段管理',201,3,'','',87),
        ROW('design:srmReview:layout','PARTNER_ROOT','SRM_REVIEW','布局管理',202,3,'','',88),
        ROW('design:srmReview:required','PARTNER_ROOT','SRM_REVIEW','必填管理',203,3,'','',89),
        ROW('design:srmReview:buttons','PARTNER_ROOT','SRM_REVIEW','按钮管理',204,3,'','',90),
        ROW('design:srmReview:remove','PARTNER_ROOT','SRM_REVIEW','删除动态字段',206,3,'','',91),
        ROW('design:srmReview:publish','PARTNER_ROOT','SRM_REVIEW','发布页面',207,3,'','',92),
        ROW('SRM_BID','PARTNER_ROOT','PARTNER_ROOT','内部询价与定标',260,2,'/business/srm/bid/list','AuditOutlined',93),
        ROW('srm:bid:query','PARTNER_ROOT','SRM_BID','查询',1,3,'','',94),
        ROW('srm:bid:add','PARTNER_ROOT','SRM_BID','新建需求',2,3,'','',95),
        ROW('srm:bid:assign','PARTNER_ROOT','SRM_BID','分配',3,3,'','',96),
        ROW('srm:bid:withdraw','PARTNER_ROOT','SRM_BID','撤回',4,3,'','',97),
        ROW('srm:bid:quote','PARTNER_ROOT','SRM_BID','代录报价',5,3,'','',98),
        ROW('srm:bid:compare','PARTNER_ROOT','SRM_BID','查看各家报价与比价',6,3,'','',99),
        ROW('srm:bid:award','PARTNER_ROOT','SRM_BID','申请定标',7,3,'','',100),
        ROW('srm:bid:reopen','PARTNER_ROOT','SRM_BID','申请重报',8,3,'','',101),
        ROW('srm:bid:change','PARTNER_ROOT','SRM_BID','申请换标',9,3,'','',102),
        ROW('srm:bid:approve','PARTNER_ROOT','SRM_BID','审批',10,3,'','',103),
        ROW('srm:bid:transfer','PARTNER_ROOT','SRM_BID','转采购价或关联外协',11,3,'','',104),
        ROW('srm:bid:close','PARTNER_ROOT','SRM_BID','强制结束',12,3,'','',105),
        ROW('srm:bid:void','PARTNER_ROOT','SRM_BID','作废',13,3,'','',106),
        ROW('design:srmBid:edit','PARTNER_ROOT','SRM_BID','编辑页面',200,3,'','',107),
        ROW('design:srmBid:fields','PARTNER_ROOT','SRM_BID','字段管理',201,3,'','',108),
        ROW('design:srmBid:layout','PARTNER_ROOT','SRM_BID','布局管理',202,3,'','',109),
        ROW('design:srmBid:required','PARTNER_ROOT','SRM_BID','必填管理',203,3,'','',110),
        ROW('design:srmBid:buttons','PARTNER_ROOT','SRM_BID','按钮管理',204,3,'','',111),
        ROW('design:srmBid:rows','PARTNER_ROOT','SRM_BID','明细列管理',205,3,'','',112),
        ROW('design:srmBid:remove','PARTNER_ROOT','SRM_BID','删除动态字段',206,3,'','',113),
        ROW('design:srmBid:publish','PARTNER_ROOT','SRM_BID','发布页面',207,3,'','',114),
        ROW('SRM_SELECTION','PARTNER_ROOT','PARTNER_ROOT','选商监控与等级分布',270,2,'/business/srm/selection/list','BarChartOutlined',115),
        ROW('srm:selection:query','PARTNER_ROOT','SRM_SELECTION','查看未选明细及异常',1,3,'','',116),
        ROW('srm:selection:ratio','PARTNER_ROOT','SRM_SELECTION','采购未选比例',2,3,'','',117),
        ROW('srm:selection:distribution','PARTNER_ROOT','SRM_SELECTION','等级分布与下钻',3,3,'','',118),
        ROW('srm:selection:export','PARTNER_ROOT','SRM_SELECTION','导出',4,3,'','',119),
        ROW('srm:selection:select','PARTNER_ROOT','SRM_SELECTION','候选选商',5,3,'','',120),
        ROW('SRM_RULES','PARTNER_ROOT','PARTNER_ROOT','评分与公司配置',280,2,'/business/srm/rules/list','SettingOutlined',121),
        ROW('srm:rules:query','PARTNER_ROOT','SRM_RULES','查看',1,3,'','',122),
        ROW('srm:rules:create','PARTNER_ROOT','SRM_RULES','新增版本',2,3,'','',123),
        ROW('srm:rules:trial','PARTNER_ROOT','SRM_RULES','试算',3,3,'','',124),
        ROW('srm:rules:publish','PARTNER_ROOT','SRM_RULES','发布规则',4,3,'','',125),
        ROW('srm:rules:rerun','PARTNER_ROOT','SRM_RULES','重算',5,3,'','',126),
        ROW('srm:rules:settings','PARTNER_ROOT','SRM_RULES','组织与周期',6,3,'','',127),
        ROW('srm:rules:switch','PARTNER_ROOT','SRM_RULES','启停',7,3,'','',128),
        ROW('design:srmRules:edit','PARTNER_ROOT','SRM_RULES','编辑页面',200,3,'','',129),
        ROW('design:srmRules:fields','PARTNER_ROOT','SRM_RULES','字段管理',201,3,'','',130),
        ROW('design:srmRules:layout','PARTNER_ROOT','SRM_RULES','布局管理',202,3,'','',131),
        ROW('design:srmRules:required','PARTNER_ROOT','SRM_RULES','必填管理',203,3,'','',132),
        ROW('design:srmRules:buttons','PARTNER_ROOT','SRM_RULES','按钮管理',204,3,'','',133),
        ROW('design:srmRules:remove','PARTNER_ROOT','SRM_RULES','删除动态字段',206,3,'','',134),
        ROW('design:srmRules:publish','PARTNER_ROOT','SRM_RULES','发布页面',207,3,'','',135),
        ROW('SRM_MIGRATION','PARTNER_ROOT','PARTNER_ROOT','供应商迁移及异常',290,2,'/business/srm/migration/list','ImportOutlined',136),
        ROW('srm:migration:query','PARTNER_ROOT','SRM_MIGRATION','查询迁移批次',1,3,'','',137),
        ROW('srm:migration:precheck','PARTNER_ROOT','SRM_MIGRATION','登记与预检',2,3,'','',138),
        ROW('srm:migration:import','PARTNER_ROOT','SRM_MIGRATION','确认受控导入',3,3,'','',139),
        ROW('srm:migration:retry','PARTNER_ROOT','SRM_MIGRATION','重跑预检',4,3,'','',140),
        ROW('srm:migration:resolve','PARTNER_ROOT','SRM_MIGRATION','处理异常',5,3,'','',141),
        ROW('srm:migration:exempt','PARTNER_ROOT','SRM_MIGRATION','评分免审',6,3,'','',142),
        ROW('srm:migration:reconcile','PARTNER_ROOT','SRM_MIGRATION','查看旧衣智差异',7,3,'','',143),
        ROW('design:srmMigration:edit','PARTNER_ROOT','SRM_MIGRATION','编辑页面',200,3,'','',144),
        ROW('design:srmMigration:fields','PARTNER_ROOT','SRM_MIGRATION','字段管理',201,3,'','',145),
        ROW('design:srmMigration:layout','PARTNER_ROOT','SRM_MIGRATION','布局管理',202,3,'','',146),
        ROW('design:srmMigration:required','PARTNER_ROOT','SRM_MIGRATION','必填管理',203,3,'','',147),
        ROW('design:srmMigration:buttons','PARTNER_ROOT','SRM_MIGRATION','按钮管理',204,3,'','',148),
        ROW('design:srmMigration:remove','PARTNER_ROOT','SRM_MIGRATION','删除动态字段',206,3,'','',149),
        ROW('design:srmMigration:publish','PARTNER_ROOT','SRM_MIGRATION','发布页面',207,3,'','',150),
        ROW('MATERIAL_FABRIC_LIBRARY','ARCHIVE_ROOT','ARCHIVE_ROOT','面料库（新）',21,2,'/business/material/fabric-library/list','SkinOutlined',151),
        ROW('material:item:transfer','MATERIAL_ITEM','MATERIAL_ITEM','主供方转供',56,3,'','',152),
        ROW('material:item:supplierHistory','MATERIAL_ITEM','MATERIAL_ITEM','查看曾供',57,3,'','',153),
        ROW('MATERIAL_ACCESSORY_LIBRARY','ARCHIVE_ROOT','ARCHIVE_ROOT','辅料库（新）',31,2,'/business/material/accessory-library/list','SkinOutlined',154),
        ROW('material:accessory:transfer','MATERIAL_ACCESSORY','MATERIAL_ACCESSORY','主供方转供',56,3,'','',155),
        ROW('material:accessory:supplierHistory','MATERIAL_ACCESSORY','MATERIAL_ACCESSORY','查看曾供',57,3,'','',156),
        ROW('partner:accountChange:plaintext','PARTNER_ACCOUNT_CHANGE','PARTNER_ACCOUNT_CHANGE','查看收款账号原文',7,3,'','',157)
    ) AS items(node_key,anchor_key,parent_key,title,seq,kind,route,glyph,step_id)
), anchors AS (
    SELECT CONVERT(page_no USING utf8mb4) COLLATE utf8mb4_0900_as_cs AS page_no,
           kind,
           CONVERT(route USING utf8mb4) COLLATE utf8mb4_0900_as_cs AS route,
           CONVERT(query_perm USING utf8mb4) COLLATE utf8mb4_0900_as_cs AS query_perm
    FROM (VALUES
        ROW('PARTNER_ROOT',1,'',''),
        ROW('ARCHIVE_ROOT',1,'',''),
        ROW('MATERIAL_ITEM',2,'/business/material/item/list','material:item:query'),
        ROW('MATERIAL_ACCESSORY',2,'/business/material/accessory/list','material:accessory:query'),
        ROW('PARTNER_ACCOUNT_CHANGE',2,'/business/partner/account-change/list','partner:accountChange:query')
    ) AS items(page_no,kind,route,query_perm)
), existing AS (
    SELECT r.page_no,COUNT(p.id) AS matches_count
    FROM anchors r LEFT JOIN menu p ON p.menu_no=r.page_no AND p.menu_type=r.kind
        AND p.visible_flag=1 AND p.disabled_flag=0 AND p.deleted=0
        AND (r.kind=1 OR (p.path=r.route AND p.component=CONCAT(r.route,'.vue')
            AND (SELECT COUNT(*) FROM menu a WHERE a.parent_id=p.id AND a.context_menu_id=p.id
              AND a.menu_type=3 AND a.perms_type=1 AND a.deleted=0 AND a.visible_flag=1 AND a.disabled_flag=0
              AND a.api_perms=r.query_perm AND a.web_perms=a.api_perms)=1))
    GROUP BY r.page_no
)
SELECT e.node_key,MAX(x.matches_count) AS prerequisites,COUNT(a.id) AS occupied_slots,
       COUNT(CASE WHEN a.id=h.id+e.step_id AND a.menu_type=e.kind AND a.perms_type=1
          AND a.visible_flag=1 AND a.disabled_flag=0 AND a.menu_name=e.title AND a.sort=e.seq
          AND ((e.kind=3 AND a.menu_no='' AND a.context_menu_id=p.id AND a.api_perms=e.node_key AND a.web_perms=e.node_key)
            OR (e.kind=2 AND a.menu_no=e.node_key AND a.path=e.route AND a.component=CONCAT(e.route,'.vue')
                AND a.icon=e.glyph AND a.api_perms IS NULL AND a.web_perms IS NULL AND a.context_menu_id IS NULL))
          THEN 1 END) AS valid_count
FROM expected e JOIN existing x ON x.page_no=e.anchor_key
LEFT JOIN menu h ON h.menu_no='SRM_DIRECTORY' AND h.deleted=0
LEFT JOIN menu p ON p.menu_no=e.parent_key AND p.menu_type=e.kind-1 AND p.deleted=0 AND p.visible_flag=1 AND p.disabled_flag=0
LEFT JOIN menu a ON a.parent_id=p.id AND a.deleted=0 AND (a.sort=e.seq OR a.menu_name=e.title)
GROUP BY e.node_key ORDER BY MIN(e.step_id);
