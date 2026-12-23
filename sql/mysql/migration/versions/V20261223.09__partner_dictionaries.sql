-- 往来单位领域 · 空字典目录（17 个，不含供应商证书字典，不预插 dict_data 业务选项）
-- 作者：lzl
-- 确认目标库尚无同名 partner_* 字典编码后在同一会话顺序执行，执行期间暂停字典写入。
SET @dict_id = (SELECT COALESCE(MAX(id), 0) FROM `dict`);

SET @dict_id = @dict_id + 1;
INSERT INTO `dict` (`id`, `dict_name`, `dict_code`, `remark`, `create_time`, `update_time`)
VALUES (@dict_id, '往来单位·加工类型', 'partner_factory_type', '加工厂专管目录（仅通过加工厂档案入口维护，通用字典隔离）', CURRENT_TIMESTAMP, CURRENT_TIMESTAMP);

SET @dict_id = @dict_id + 1;
INSERT INTO `dict` (`id`, `dict_name`, `dict_code`, `remark`, `create_time`, `update_time`)
VALUES (@dict_id, '往来单位·付款方式', 'partner_pay_type', '加工厂档案、供应商档案共用', CURRENT_TIMESTAMP, CURRENT_TIMESTAMP);

SET @dict_id = @dict_id + 1;
INSERT INTO `dict` (`id`, `dict_name`, `dict_code`, `remark`, `create_time`, `update_time`)
VALUES (@dict_id, '往来单位·发票类型', 'partner_invoice_type', '加工厂档案、供应商档案共用', CURRENT_TIMESTAMP, CURRENT_TIMESTAMP);

SET @dict_id = @dict_id + 1;
INSERT INTO `dict` (`id`, `dict_name`, `dict_code`, `remark`, `create_time`, `update_time`)
VALUES (@dict_id, '往来单位·税率', 'partner_tax_rate', '加工厂档案、供应商档案共用', CURRENT_TIMESTAMP, CURRENT_TIMESTAMP);

SET @dict_id = @dict_id + 1;
INSERT INTO `dict` (`id`, `dict_name`, `dict_code`, `remark`, `create_time`, `update_time`)
VALUES (@dict_id, '往来单位·贸易条件', 'partner_trade', '加工厂档案、供应商档案共用', CURRENT_TIMESTAMP, CURRENT_TIMESTAMP);

SET @dict_id = @dict_id + 1;
INSERT INTO `dict` (`id`, `dict_name`, `dict_code`, `remark`, `create_time`, `update_time`)
VALUES (@dict_id, '往来单位·纳税类型', 'partner_pay_tax_type', '加工厂档案、供应商档案共用', CURRENT_TIMESTAMP, CURRENT_TIMESTAMP);

SET @dict_id = @dict_id + 1;
INSERT INTO `dict` (`id`, `dict_name`, `dict_code`, `remark`, `create_time`, `update_time`)
VALUES (@dict_id, '往来单位·生产单位', 'partner_produce_unit', '加工厂档案', CURRENT_TIMESTAMP, CURRENT_TIMESTAMP);

SET @dict_id = @dict_id + 1;
INSERT INTO `dict` (`id`, `dict_name`, `dict_code`, `remark`, `create_time`, `update_time`)
VALUES (@dict_id, '往来单位·加工厂认证要求', 'partner_factory_cert_require', '加工厂档案', CURRENT_TIMESTAMP, CURRENT_TIMESTAMP);

SET @dict_id = @dict_id + 1;
INSERT INTO `dict` (`id`, `dict_name`, `dict_code`, `remark`, `create_time`, `update_time`)
VALUES (@dict_id, '往来单位·加工厂品质情况', 'partner_factory_quality_req', '加工厂档案', CURRENT_TIMESTAMP, CURRENT_TIMESTAMP);

SET @dict_id = @dict_id + 1;
INSERT INTO `dict` (`id`, `dict_name`, `dict_code`, `remark`, `create_time`, `update_time`)
VALUES (@dict_id, '往来单位·供应商分类字典', 'partner_supplier_category', '供应商档案', CURRENT_TIMESTAMP, CURRENT_TIMESTAMP);

SET @dict_id = @dict_id + 1;
INSERT INTO `dict` (`id`, `dict_name`, `dict_code`, `remark`, `create_time`, `update_time`)
VALUES (@dict_id, '往来单位·交货方式', 'partner_delivery_type', '供应商档案', CURRENT_TIMESTAMP, CURRENT_TIMESTAMP);

SET @dict_id = @dict_id + 1;
INSERT INTO `dict` (`id`, `dict_name`, `dict_code`, `remark`, `create_time`, `update_time`)
VALUES (@dict_id, '往来单位·供应商是否指定评估', 'partner_supplier_is_specify', '供应商档案', CURRENT_TIMESTAMP, CURRENT_TIMESTAMP);

SET @dict_id = @dict_id + 1;
INSERT INTO `dict` (`id`, `dict_name`, `dict_code`, `remark`, `create_time`, `update_time`)
VALUES (@dict_id, '往来单位·供应商开发能力', 'partner_supplier_dev_cap', '供应商档案', CURRENT_TIMESTAMP, CURRENT_TIMESTAMP);

SET @dict_id = @dict_id + 1;
INSERT INTO `dict` (`id`, `dict_name`, `dict_code`, `remark`, `create_time`, `update_time`)
VALUES (@dict_id, '往来单位·供应商配合度', 'partner_supplier_coop_degree', '供应商档案', CURRENT_TIMESTAMP, CURRENT_TIMESTAMP);

SET @dict_id = @dict_id + 1;
INSERT INTO `dict` (`id`, `dict_name`, `dict_code`, `remark`, `create_time`, `update_time`)
VALUES (@dict_id, '往来单位·供应商品质等级', 'partner_supplier_quality_grade', '供应商档案', CURRENT_TIMESTAMP, CURRENT_TIMESTAMP);

SET @dict_id = @dict_id + 1;
INSERT INTO `dict` (`id`, `dict_name`, `dict_code`, `remark`, `create_time`, `update_time`)
VALUES (@dict_id, '往来单位·供应商价格档位', 'partner_supplier_price_tier', '供应商档案', CURRENT_TIMESTAMP, CURRENT_TIMESTAMP);

SET @dict_id = @dict_id + 1;
INSERT INTO `dict` (`id`, `dict_name`, `dict_code`, `remark`, `create_time`, `update_time`)
VALUES (@dict_id, '往来单位·供应商等级', 'partner_supplier_grade', '供应商档案', CURRENT_TIMESTAMP, CURRENT_TIMESTAMP);
