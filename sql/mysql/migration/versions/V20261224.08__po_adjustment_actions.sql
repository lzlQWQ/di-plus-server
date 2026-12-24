-- 新增三个独立操作，保留已有授权。按权限键判重。
START TRANSACTION;
SET @parent = (SELECT id FROM menu WHERE menu_no='PRODUCTION_ORDER' AND deleted=0);
SET @offset_id = (SELECT MAX(id) FROM menu);
INSERT INTO menu (id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
SELECT @offset_id+n,'',title,3,@parent,15+n,perm,perm,@parent,1,1,1
FROM (VALUES
    ROW(1,'申请调整','order:productionorder:adjust'),
    ROW(2,'通过调整','order:productionorder:acceptadjustment'),
    ROW(3,'驳回调整','order:productionorder:rejectadjustment')
) AS nodes(n,title,perm)
WHERE @parent IS NOT NULL AND NOT EXISTS (SELECT 1 FROM menu m WHERE m.api_perms=nodes.perm OR m.web_perms=nodes.perm);
COMMIT;
