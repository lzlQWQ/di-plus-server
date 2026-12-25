-- 只读核对。正式建菜单使用 sql/mysql/di_plus.sql 或 migration/versions/V20261223.04__system_code_rules.sql。
-- 通用单号应可见且启用，查询权限前后端一致。序列号隐藏，保留原数据。
SELECT root.menu_name AS parent_name, page.menu_no, page.menu_name, page.path,
       page.component, page.visible_flag, page.disabled_flag, action.api_perms, action.web_perms,
       action.disabled_flag AS action_disabled
FROM menu AS root
JOIN menu AS page ON page.parent_id = root.id AND page.deleted = 0
LEFT JOIN menu AS action ON action.parent_id = page.id AND action.deleted = 0
  AND action.api_perms = 'support:bizNo:query'
WHERE root.menu_no = 'SUPPORT_ROOT' AND root.deleted = 0
  AND page.menu_no IN ('SUPPORT_BIZ_NO', 'SUPPORT_SERIAL_NUMBER')
ORDER BY page.menu_no;
