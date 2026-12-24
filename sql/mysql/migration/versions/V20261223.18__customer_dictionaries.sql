-- 客户档案领域 · 空字典目录（13 个，复用 4 个既有 partner_* 目录，不预插 dict_data 业务选项）
-- 作者：lzl
-- 确认目标库尚无同名 customer_* 字典编码后在同一会话顺序执行，执行期间暂停字典写入。
SET @dict_id = (SELECT COALESCE(MAX(id), 0) FROM `dict`);

SET @dict_id = @dict_id + 1;
INSERT INTO `dict` (`id`, `dict_name`, `dict_code`, `remark`, `create_time`, `update_time`)
VALUES (@dict_id, '客户档案·客户等级', 'customer_grade', '客户档案', CURRENT_TIMESTAMP, CURRENT_TIMESTAMP);

SET @dict_id = @dict_id + 1;
INSERT INTO `dict` (`id`, `dict_name`, `dict_code`, `remark`, `create_time`, `update_time`)
VALUES (@dict_id, '客户档案·客户类型', 'customer_type', '客户档案', CURRENT_TIMESTAMP, CURRENT_TIMESTAMP);

SET @dict_id = @dict_id + 1;
INSERT INTO `dict` (`id`, `dict_name`, `dict_code`, `remark`, `create_time`, `update_time`)
VALUES (@dict_id, '客户档案·运费承担方式', 'customer_freight_pay_type', '客户档案', CURRENT_TIMESTAMP, CURRENT_TIMESTAMP);

SET @dict_id = @dict_id + 1;
INSERT INTO `dict` (`id`, `dict_name`, `dict_code`, `remark`, `create_time`, `update_time`)
VALUES (@dict_id, '客户档案·收款方式', 'customer_receive_type', '客户档案', CURRENT_TIMESTAMP, CURRENT_TIMESTAMP);

SET @dict_id = @dict_id + 1;
INSERT INTO `dict` (`id`, `dict_name`, `dict_code`, `remark`, `create_time`, `update_time`)
VALUES (@dict_id, '客户档案·价格类型', 'customer_price_type', '客户档案', CURRENT_TIMESTAMP, CURRENT_TIMESTAMP);

SET @dict_id = @dict_id + 1;
INSERT INTO `dict` (`id`, `dict_name`, `dict_code`, `remark`, `create_time`, `update_time`)
VALUES (@dict_id, '客户档案·贸易方式', 'customer_trade_mode', '客户档案', CURRENT_TIMESTAMP, CURRENT_TIMESTAMP);

SET @dict_id = @dict_id + 1;
INSERT INTO `dict` (`id`, `dict_name`, `dict_code`, `remark`, `create_time`, `update_time`)
VALUES (@dict_id, '客户档案·主要订单类型偏好', 'customer_order_preference', '客户档案', CURRENT_TIMESTAMP, CURRENT_TIMESTAMP);

SET @dict_id = @dict_id + 1;
INSERT INTO `dict` (`id`, `dict_name`, `dict_code`, `remark`, `create_time`, `update_time`)
VALUES (@dict_id, '客户档案·主要销售渠道', 'customer_sales_channel', '客户档案', CURRENT_TIMESTAMP, CURRENT_TIMESTAMP);

SET @dict_id = @dict_id + 1;
INSERT INTO `dict` (`id`, `dict_name`, `dict_code`, `remark`, `create_time`, `update_time`)
VALUES (@dict_id, '客户档案·客户价格档次', 'customer_price_tier', '客户档案', CURRENT_TIMESTAMP, CURRENT_TIMESTAMP);

SET @dict_id = @dict_id + 1;
INSERT INTO `dict` (`id`, `dict_name`, `dict_code`, `remark`, `create_time`, `update_time`)
VALUES (@dict_id, '客户档案·客户数量档次', 'customer_quantity_tier', '客户档案', CURRENT_TIMESTAMP, CURRENT_TIMESTAMP);

SET @dict_id = @dict_id + 1;
INSERT INTO `dict` (`id`, `dict_name`, `dict_code`, `remark`, `create_time`, `update_time`)
VALUES (@dict_id, '客户档案·信保情况', 'customer_credit_ins_status', '客户档案', CURRENT_TIMESTAMP, CURRENT_TIMESTAMP);

SET @dict_id = @dict_id + 1;
INSERT INTO `dict` (`id`, `dict_name`, `dict_code`, `remark`, `create_time`, `update_time`)
VALUES (@dict_id, '客户档案·国际贸易付款方式', 'customer_intl_pay_method', '客户档案', CURRENT_TIMESTAMP, CURRENT_TIMESTAMP);

SET @dict_id = @dict_id + 1;
INSERT INTO `dict` (`id`, `dict_name`, `dict_code`, `remark`, `create_time`, `update_time`)
VALUES (@dict_id, '客户档案·验货要求', 'customer_inspection_req', '客户档案', CURRENT_TIMESTAMP, CURRENT_TIMESTAMP);
