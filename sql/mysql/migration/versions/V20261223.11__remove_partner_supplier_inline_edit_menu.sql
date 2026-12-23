-- 供应商档案列表页取消行内编辑（统一由详情表单维护），停用并逻辑删除行内编辑操作项。
UPDATE `menu`
SET `visible_flag` = 0,
    `disabled_flag` = 1,
    `deleted` = 1,
    `update_time` = CURRENT_TIMESTAMP
WHERE `api_perms` = 'partner:supplier:rows'
   OR `web_perms` = 'partner:supplier:rows';
