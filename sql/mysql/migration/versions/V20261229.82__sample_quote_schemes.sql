-- 依赖 V20261229.18，停写并备份三表后仅执行一次。中断后逐表核对，禁止重放已执行的 ALTER。
-- 历史报价保留原含损耗数量及金额，不重算、不追补签名或财审状态。
ALTER TABLE sample_document
    ADD signed_name varchar(120) DEFAULT NULL COMMENT '报价签名人' AFTER finance_time,
    ADD signed_at datetime DEFAULT NULL COMMENT '报价签名时间' AFTER signed_name,
    ADD profit_amount decimal(26,8) unsigned DEFAULT NULL COMMENT '报价利润额（元）' AFTER amount;
ALTER TABLE sample_line
    ADD loss_rate decimal(26,8) unsigned DEFAULT NULL COMMENT '报价用量追加损耗率（%）' AFTER quantity;
-- detail_group 新增 schemes 币种方案，复用 crafts 报价工序和 pictures 特殊工艺图。
ALTER TABLE sample_detail
    ADD scheme_name varchar(120) DEFAULT NULL COMMENT '报价方案名称' AFTER responsibility_owner,
    ADD currency char(3) DEFAULT NULL COMMENT '报价币种代码' AFTER scheme_name,
    ADD exchange_rate decimal(26,8) unsigned DEFAULT NULL COMMENT '每单位报价币种对应人民币元' AFTER currency,
    ADD project_qty decimal(18,0) unsigned DEFAULT NULL COMMENT '方案报价件数' AFTER exchange_rate;
