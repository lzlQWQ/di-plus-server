-- V20261229.195 依赖 V20261229.92 的检验项目与工艺不良页面。新增 1 个操作，不自动授权。
-- 停写并备份，先运行 checks/检验项目_打印核对.sql。同一连接严格模式，出错立即停止并回滚。
START TRANSACTION;
SET @m_quality_criterion = (
    SELECT p.id FROM menu p JOIN menu a ON a.parent_id=p.id AND a.context_menu_id=p.id
    WHERE p.menu_no='QUALITY_CRITERION' AND p.menu_type=2 AND p.disabled_flag=0 AND p.visible_flag=1 AND p.deleted=0
      AND p.path='/business/quality/criterion/list' AND p.component='/business/quality/criterion/list.vue'
      AND a.menu_type=3 AND a.deleted=0 AND a.disabled_flag=0 AND a.visible_flag=1 AND a.perms_type=1
      AND a.api_perms='quality:criterion:query' AND a.web_perms=a.api_perms
);
-- 父页或查询入口异常、重放、位置冲突及残留授权均拒绝分配主键。
SET @menu_id = (
    SELECT m.last_id FROM (SELECT MAX(id) AS last_id FROM menu) m
    WHERE @m_quality_criterion IS NOT NULL
      AND NOT EXISTS (SELECT 1 FROM menu WHERE parent_id=@m_quality_criterion AND (sort=7 OR menu_name='打印预览'))
      AND NOT EXISTS (SELECT 1 FROM menu WHERE CONCAT_WS(',',web_perms,api_perms)
          REGEXP '(^|,)[[:space:]]*quality:criterion:print[[:space:]]*(,|$)')
      AND NOT EXISTS (SELECT 1 FROM menu WHERE parent_id=m.last_id+1 OR context_menu_id=m.last_id+1)
      AND NOT EXISTS (SELECT 1 FROM role_menu WHERE menu_id=m.last_id+1)
      AND NOT EXISTS (SELECT 1 FROM user_direct_permission WHERE menu_id=m.last_id+1)
      AND NOT EXISTS (SELECT 1 FROM open_endpoint WHERE route IN (
          'GET /admin/pageFields/qualityCriterion/print-preview','GET /openapi/pageFields/qualityCriterion/print-preview'))
);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','打印预览',3,@m_quality_criterion,7,'quality:criterion:print','quality:criterion:print',@m_quality_criterion,1,1,1);
COMMIT;
