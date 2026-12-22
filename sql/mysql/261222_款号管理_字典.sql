-- 空字典目录。企业可在字典管理按需维护选项。
SET @dict_id = (SELECT COALESCE(MAX(id), 0) FROM `dict`);

SET @dict_id = @dict_id + 1;
INSERT INTO `dict` (`id`, `dict_name`, `dict_code`, `remark`, `create_time`, `update_time`)
VALUES (@dict_id, '款号管理·计量单位', 'product_unit', '款号档案', CURRENT_TIMESTAMP, CURRENT_TIMESTAMP);

SET @dict_id = @dict_id + 1;
INSERT INTO `dict` (`id`, `dict_name`, `dict_code`, `remark`, `create_time`, `update_time`)
VALUES (@dict_id, '款号管理·季节', 'product_season', '款号档案', CURRENT_TIMESTAMP, CURRENT_TIMESTAMP);

SET @dict_id = @dict_id + 1;
INSERT INTO `dict` (`id`, `dict_name`, `dict_code`, `remark`, `create_time`, `update_time`)
VALUES (@dict_id, '款号管理·系列', 'product_series', '款号档案', CURRENT_TIMESTAMP, CURRENT_TIMESTAMP);

SET @dict_id = @dict_id + 1;
INSERT INTO `dict` (`id`, `dict_name`, `dict_code`, `remark`, `create_time`, `update_time`)
VALUES (@dict_id, '款号管理·波段', 'product_wave', '款号档案', CURRENT_TIMESTAMP, CURRENT_TIMESTAMP);

SET @dict_id = @dict_id + 1;
INSERT INTO `dict` (`id`, `dict_name`, `dict_code`, `remark`, `create_time`, `update_time`)
VALUES (@dict_id, '款号管理·性别', 'product_gender', '款号档案', CURRENT_TIMESTAMP, CURRENT_TIMESTAMP);

SET @dict_id = @dict_id + 1;
INSERT INTO `dict` (`id`, `dict_name`, `dict_code`, `remark`, `create_time`, `update_time`)
VALUES (@dict_id, '款号管理·样衣阶段', 'product_sample_stage', '款号档案', CURRENT_TIMESTAMP, CURRENT_TIMESTAMP);

SET @dict_id = @dict_id + 1;
INSERT INTO `dict` (`id`, `dict_name`, `dict_code`, `remark`, `create_time`, `update_time`)
VALUES (@dict_id, '款号管理·面料系列', 'product_fabric_series', '款号档案', CURRENT_TIMESTAMP, CURRENT_TIMESTAMP);
