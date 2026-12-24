-- 工序组历史日志改用 406，采购与生产单据保留 401。作者：lzl
-- 先备份并暂停写入。匹配工序组主键和操作名，包含已逻辑删除的工序组。
UPDATE data_change_log AS l
JOIN process_group AS g ON g.id = l.target_data_id
SET l.business_type = 406
WHERE l.business_type = 401
  AND l.operation IN ('新建工序组档案', '编辑工序组档案', '上移工序组排序', '下移工序组排序', '删除工序组档案');
