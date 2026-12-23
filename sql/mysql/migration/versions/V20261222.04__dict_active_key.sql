-- 同一分类内有效键唯一。停用仍保留键；软删除允许重建。升级前请按说明排查历史重复键。
ALTER TABLE `dict_data` ADD UNIQUE KEY `uk_dict_active_value` (`dict_id`, (CASE WHEN `deleted` = 0 THEN `data_value` ELSE NULL END));
