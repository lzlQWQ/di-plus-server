-- 依赖 .129、.132、.133。先暂停菜单与授权写入。同一会话严格模式执行，遇错立即回滚。无预授权。
START TRANSACTION;
SET @srm_root = (SELECT id FROM menu WHERE menu_no='PARTNER_ROOT' AND menu_type=1 AND deleted=0 AND visible_flag=1 AND disabled_flag=0);
SET @srm_selection = (SELECT id FROM menu WHERE menu_no='SRM_SELECTION' AND menu_type=2 AND parent_id=@srm_root
    AND path='/business/srm/selection/list' AND deleted=0 AND visible_flag=1 AND disabled_flag=0);
-- 缺少原选商页、同号同路径、操作重复或残留授权时，首条插入主键为空，整批停止。
SET @menu_id = (SELECT n.last_id FROM (
    SELECT COALESCE(MAX(id),0) AS last_id,COUNT(CASE WHEN menu_no='SRM_INCIDENT'
        OR TRIM(LEADING '/' FROM path)='business/srm/incident/list'
        OR TRIM(LEADING '/' FROM component)='business/srm/incident/list.vue'
        OR CONCAT_WS(',',web_perms,api_perms) REGEXP '(^|,)[[:space:]]*(srm:selection:editions|srm:selection:seal|srm:incident:query|srm:incident:retry)[[:space:]]*(,|$)'
        THEN 1 END) AS conflicts FROM menu
    ) n WHERE n.conflicts=0 AND @srm_selection IS NOT NULL
        AND NOT EXISTS (SELECT 1 FROM menu WHERE parent_id BETWEEN n.last_id+1 AND n.last_id+5
            OR context_menu_id BETWEEN n.last_id+1 AND n.last_id+5)
        AND NOT EXISTS (SELECT 1 FROM role_menu WHERE menu_id BETWEEN n.last_id+1 AND n.last_id+5)
        AND NOT EXISTS (SELECT 1 FROM user_direct_permission WHERE menu_id BETWEEN n.last_id+1 AND n.last_id+5));
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','查看本人封存版本',3,@srm_selection,6,'srm:selection:editions','srm:selection:editions',@srm_selection,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','封存选商报表',3,@srm_selection,7,'srm:selection:seal','srm:selection:seal',@srm_selection,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,path,component,icon,perms_type,create_by,update_by)
VALUES (@menu_id,'SRM_INCIDENT','供应商异常中心',2,@srm_root,300,'/business/srm/incident/list','/business/srm/incident/list.vue','AlertOutlined',1,1,1);
SET @srm_incident = @menu_id;
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','查询供应商异常中心',3,@srm_incident,1,'srm:incident:query','srm:incident:query',@srm_incident,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','重试评估补扫与提醒',3,@srm_incident,2,'srm:incident:retry','srm:incident:retry',@srm_incident,1,1,1);
COMMIT;
