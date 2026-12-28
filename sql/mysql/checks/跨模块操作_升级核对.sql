-- V20261228.26 跨模块操作。停写后、恢复业务前各核对一次。仅查询，不做授权或修复。
-- 1. 应有 41 行，分属 18 个原页面。每行 page_count 和 enabled_count 均为 1。
-- 升级前 occupied_count、valid_count 均为 0，升级后均为 1。包含历史删除、停用和逗号分隔的操作码。
-- 任何数量异常都要中止，复查菜单、原权限、版本和备份，不可补跑部分语句。
WITH expected AS (
    -- VALUES 中的文本默认使用连接排序规则，按菜单字段的大小写敏感规则比对。
    SELECT CONVERT(page_no USING utf8mb4) COLLATE utf8mb4_0900_as_cs AS page_no,
           CONVERT(permission_code USING utf8mb4) COLLATE utf8mb4_0900_as_cs AS permission_code,
           CONVERT(action_name USING utf8mb4) COLLATE utf8mb4_0900_as_cs AS action_name,
           sort_no
    FROM (VALUES
        ROW('PRODUCT_ITEM','product:item:usage','查看使用记录',20),
        ROW('PRODUCT_ITEM','product:item:techQuery','款号技术明细查询',21),
        ROW('PRODUCT_ITEM','product:item:techSave','款号技术明细维护',22),
        ROW('MATERIAL_ITEM','material:item:usage','查看使用记录',20),
        ROW('MATERIAL_ACCESSORY','material:accessory:usage','查看使用记录',20),
        ROW('PRODUCT_BARCODE','product:barcode:approve','审核条码',6),
        ROW('PRODUCT_BARCODE','product:barcode:revoke','反审核条码',7),
        ROW('PRODUCT_PRICE','product:customerPrice:query','查看客户授权价与等级价',7),
        ROW('PRODUCT_PRICE','product:customerPrice:add','新增客户价',8),
        ROW('PRODUCT_PRICE','product:customerPrice:update','修改客户价',9),
        ROW('PRODUCT_PRICE','product:customerPrice:approve','审核客户价',10),
        ROW('PRODUCT_PRICE','product:customerPrice:revoke','撤审客户价',11),
        ROW('PRODUCT_PRICE','product:customerPrice:export','导出客户价',12),
        ROW('PRODUCT_PRICE','product:customerPrice:quote','按客户选用已审价',13),
        ROW('SUPPLY_FABRIC_QUALITY','supply:fabricquality:batch','批量检验',10),
        ROW('SUPPLY_FABRIC_QUALITY','supply:fabricquality:exempt','免检放行',11),
        ROW('SUPPLY_ACCESSORY_QUALITY','supply:accessoryquality:batch','批量检验',10),
        ROW('SUPPLY_ACCESSORY_QUALITY','supply:accessoryquality:exempt','免检放行',11),
        ROW('STOCK_ALLOCATE','stock:allocate:close','关闭未发余量',12),
        ROW('STOCK_ALLOCATE','stock:allocate:reopen','恢复配货',13),
        ROW('PRODUCTION_ORDER','order:productionorder:transfer','生产订单转单',19),
        ROW('SAMPLE_LOAN','sample:loan:partialReturn','分次归还',9),
        ROW('SAMPLE_LOAN','sample:loan:returnHistory','归还记录',10),
        ROW('SAMPLE_WAGE','sample:wage:transfer','从进度或产能带入工资',9),
        ROW('FINANCE_PAYABLEOPENING','finance:payableopening:matchQuery','查询核销',11),
        ROW('FINANCE_PAYABLEADJUST','finance:payableadjust:matchQuery','查询核销',11),
        ROW('FINANCE_PAYABLEEXPENSE','finance:payableexpense:matchQuery','查询核销',11),
        ROW('FINANCE_PAYABLEEXPENSE','finance:payableexpense:matchAdd','新增核销',12),
        ROW('FINANCE_PAYABLEEXPENSE','finance:payableexpense:matchUpdate','修改核销',13),
        ROW('FINANCE_PAYABLEEXPENSE','finance:payableexpense:matchConfirm','确认核销',14),
        ROW('FINANCE_PAYABLEEXPENSE','finance:payableexpense:matchWithdraw','撤回核销',15),
        ROW('FINANCE_PAYABLEEXPENSE','finance:payableexpense:matchVoid','作废核销',16),
        ROW('FINANCE_RECEIVABLEOPENING','finance:receivableopening:matchQuery','查询核销',11),
        ROW('FINANCE_ADVANCE','finance:advance:matchQuery','查询核销',11),
        ROW('FINANCE_ADVANCE','finance:advance:matchAdd','新增核销',12),
        ROW('FINANCE_ADVANCE','finance:advance:matchUpdate','修改核销',13),
        ROW('FINANCE_ADVANCE','finance:advance:matchConfirm','确认核销',14),
        ROW('FINANCE_ADVANCE','finance:advance:matchWithdraw','撤回核销',15),
        ROW('FINANCE_ADVANCE','finance:advance:matchVoid','作废核销',16),
        ROW('FINANCE_RECEIVABLEADJUST','finance:receivableadjust:matchQuery','查询核销',11),
        ROW('CUSTOMER_ARCHIVE','design:customer:rows','明细列管理',445)
    ) AS items(page_no,permission_code,action_name,sort_no)
)
SELECT e.page_no,e.permission_code,e.action_name,
       COUNT(DISTINCT p.id) AS page_count,
       COUNT(DISTINCT CASE WHEN p.disabled_flag=0 THEN p.id END) AS enabled_count,
       COUNT(DISTINCT a.id) AS occupied_count,
       COUNT(DISTINCT CASE WHEN a.menu_type=3 AND a.deleted=0 AND a.disabled_flag=0 AND a.visible_flag=1
                             AND a.parent_id=p.id AND a.context_menu_id=p.id AND a.perms_type=1
                             AND a.api_perms=e.permission_code AND a.web_perms=e.permission_code
                             AND a.menu_name=e.action_name AND a.sort=e.sort_no THEN a.id END) AS valid_count
FROM expected e
LEFT JOIN menu p ON p.menu_no=e.page_no AND p.menu_type=2 AND p.deleted=0
LEFT JOIN menu a ON CONCAT_WS(',',a.web_perms,a.api_perms) REGEXP CONCAT('(^|,)[[:space:]]*',e.permission_code,'[[:space:]]*(,|$)')
GROUP BY e.page_no,e.permission_code,e.action_name,e.sort_no
ORDER BY e.page_no,e.sort_no;

-- 2. 新操作从「款号档案 → 查看使用记录」起连续 41 个编号。升级前后两个 grants 均须为 0。
-- 升级前 menu_count=0，升级后为 41。另与备份逐行比对原角色、个人、字段、范围及开放平台授权。
WITH first_action AS (
    SELECT COALESCE(MIN(CASE WHEN web_perms='product:item:usage' THEN id END),MAX(id)+1) AS first_id FROM menu
)
SELECT first_id,first_id+40 AS last_id,
       (SELECT COUNT(*) FROM menu WHERE id BETWEEN first_id AND first_id+40) AS menu_count,
       (SELECT COUNT(*) FROM role_menu WHERE deleted=0 AND menu_id BETWEEN first_id AND first_id+40) AS role_grants,
       (SELECT COUNT(*) FROM user_direct_permission WHERE deleted=0 AND menu_id BETWEEN first_id AND first_id+40) AS direct_grants
FROM first_action;
