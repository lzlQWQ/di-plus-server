-- V20261228.72 依赖 .71。面辅料检验的理化项目沿用 .15 的页面和 .16 的布局，各补一项明细列管理权限。
-- 停写备份后先执行 checks/面辅料检验_明细权限核对.sql。严格模式，同一连接执行，遇错立即停止并回滚。
-- 不改动旧布局、导入导出权限或授权关系。
START TRANSACTION;
SET @fabric_inspection = (
    SELECT p.id FROM menu p JOIN menu a ON a.parent_id=p.id AND a.context_menu_id=p.id
    JOIN support_page_design d ON d.resource_code='supplyFabricQuality'
    WHERE p.menu_no='SUPPLY_FABRIC_QUALITY' AND p.menu_type=2 AND p.disabled_flag=0 AND p.visible_flag=1 AND p.deleted=0
      AND p.path='/business/supply/fabric-quality/list' AND p.component='/business/supply/fabric-quality/list.vue'
      AND a.menu_type=3 AND a.deleted=0 AND a.disabled_flag=0 AND a.perms_type=1
      AND a.api_perms='design:supplyFabricQuality:edit' AND a.web_perms=a.api_perms
);
SET @accessory_inspection = (
    SELECT p.id FROM menu p JOIN menu a ON a.parent_id=p.id AND a.context_menu_id=p.id
    JOIN support_page_design d ON d.resource_code='supplyAccessoryQuality'
    WHERE p.menu_no='SUPPLY_ACCESSORY_QUALITY' AND p.menu_type=2 AND p.disabled_flag=0 AND p.visible_flag=1 AND p.deleted=0
      AND p.path='/business/supply/accessory-quality/list' AND p.component='/business/supply/accessory-quality/list.vue'
      AND a.menu_type=3 AND a.deleted=0 AND a.disabled_flag=0 AND a.perms_type=1
      AND a.api_perms='design:supplyAccessoryQuality:edit' AND a.web_perms=a.api_perms
);

-- 页面、布局或原设计权限缺失，位置、权限或主键引用冲突时不发放主键，首条插入失败，禁止跳过。
SET @menu_id = (
    SELECT m.last_id FROM (
        SELECT COALESCE(MAX(id),0) AS last_id,
            COUNT(CASE WHEN CONCAT_WS(',',web_perms,api_perms) REGEXP
                '(^|,)[[:space:]]*design:supply(Fabric|Accessory)Quality:rows[[:space:]]*(,|$)' THEN 1 END) AS conflicts
        FROM menu
    ) m
    WHERE m.conflicts=0 AND @fabric_inspection IS NOT NULL AND @accessory_inspection IS NOT NULL
      AND (SELECT COUNT(*) FROM menu WHERE parent_id IN (@fabric_inspection,@accessory_inspection)
           AND deleted=0 AND (sort=205 OR menu_name='明细列管理'))=0
      AND (SELECT COUNT(*) FROM menu WHERE parent_id BETWEEN m.last_id+1 AND m.last_id+2
           OR context_menu_id BETWEEN m.last_id+1 AND m.last_id+2)=0
      AND (SELECT COUNT(*) FROM role_menu WHERE menu_id BETWEEN m.last_id+1 AND m.last_id+2)=0
      AND (SELECT COUNT(*) FROM user_direct_permission WHERE menu_id BETWEEN m.last_id+1 AND m.last_id+2)=0
);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','明细列管理',3,@fabric_inspection,205,'design:supplyFabricQuality:rows','design:supplyFabricQuality:rows',@fabric_inspection,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','明细列管理',3,@accessory_inspection,205,'design:supplyAccessoryQuality:rows','design:supplyAccessoryQuality:rows',@accessory_inspection,1,1,1);
COMMIT;
