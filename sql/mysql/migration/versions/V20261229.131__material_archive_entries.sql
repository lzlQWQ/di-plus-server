-- 依赖 V20261229.129。暂停菜单写入，同一会话执行，遇错停止并回滚。
-- 面料、辅料分别保留档案入口。隐藏旧书签对应的两个重复导航，保留页面主键、路由、操作点及全部授权。
START TRANSACTION;
SET @material_root = (SELECT id FROM menu
    WHERE menu_no='ARCHIVE_ROOT' AND menu_type=1 AND visible_flag=1 AND disabled_flag=0 AND deleted=0);
SET @fabric_library = (SELECT id FROM menu
    WHERE menu_no='MATERIAL_FABRIC_LIBRARY' AND menu_type=2 AND parent_id=@material_root
      AND path='/business/material/fabric-library/list' AND component='/business/material/fabric-library/list.vue'
      AND visible_flag=1 AND disabled_flag=0 AND deleted=0);
SET @accessory_library = (SELECT id FROM menu
    WHERE menu_no='MATERIAL_ACCESSORY_LIBRARY' AND menu_type=2 AND parent_id=@material_root
      AND path='/business/material/accessory-library/list' AND component='/business/material/accessory-library/list.vue'
      AND visible_flag=1 AND disabled_flag=0 AND deleted=0);
-- 原档案及查询操作必须有效，旧导航不得含独立子项。重复执行在更新前中止。
SET @material_gate = (SELECT 1 UNION ALL SELECT 0 WHERE
    @fabric_library IS NULL OR @accessory_library IS NULL
    OR EXISTS (SELECT 1 FROM menu WHERE deleted=0 AND
        (parent_id IN (@fabric_library,@accessory_library) OR context_menu_id IN (@fabric_library,@accessory_library)))
    OR NOT EXISTS (SELECT 1 FROM menu m JOIN menu a ON a.parent_id=m.id AND a.context_menu_id=m.id
        WHERE m.menu_no='MATERIAL_ITEM' AND m.menu_type=2 AND m.path='/business/material/item/list'
          AND m.component='/business/material/item/list.vue' AND m.visible_flag=1 AND m.disabled_flag=0 AND m.deleted=0
          AND a.menu_type=3 AND a.api_perms='material:item:query' AND a.web_perms=a.api_perms
          AND a.visible_flag=1 AND a.disabled_flag=0 AND a.deleted=0)
    OR NOT EXISTS (SELECT 1 FROM menu m JOIN menu a ON a.parent_id=m.id AND a.context_menu_id=m.id
        WHERE m.menu_no='MATERIAL_ACCESSORY' AND m.menu_type=2 AND m.path='/business/material/accessory/list'
          AND m.component='/business/material/accessory/list.vue' AND m.visible_flag=1 AND m.disabled_flag=0 AND m.deleted=0
          AND a.menu_type=3 AND a.api_perms='material:accessory:query' AND a.web_perms=a.api_perms
          AND a.visible_flag=1 AND a.disabled_flag=0 AND a.deleted=0));

UPDATE menu SET visible_flag=0
WHERE @material_gate=1 AND id IN (@fabric_library,@accessory_library) AND parent_id=@material_root
  AND menu_type=2 AND visible_flag=1 AND disabled_flag=0 AND deleted=0;
SET @material_hidden = ROW_COUNT();
SET @material_verified = (SELECT 1 UNION ALL SELECT 0 WHERE @material_hidden<>2);
COMMIT;
