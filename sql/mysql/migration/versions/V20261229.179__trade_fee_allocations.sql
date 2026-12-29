-- 依赖 V20261229.73 和 basic_trade。仅原表无下列字段时执行一次，旧单据不补造航次或凭据。
ALTER TABLE finance_trade_fee
    ADD COLUMN attachment_ids json DEFAULT NULL COMMENT '受保护财务凭据文件主键列表' AFTER voucher,
    ADD COLUMN voyage varchar(100) DEFAULT NULL COMMENT '船名航次或航班' AFTER attachment_ids,
    ADD COLUMN departure_port_id bigint(20) unsigned DEFAULT NULL COMMENT '起运港主键' AFTER voyage,
    ADD COLUMN arrival_port_id bigint(20) unsigned DEFAULT NULL COMMENT '到达港主键' AFTER departure_port_id,
    ADD COLUMN volume decimal(18,6) unsigned DEFAULT NULL COMMENT '本批体积（立方米）' AFTER arrival_port_id,
    ADD COLUMN total_volume decimal(20,6) unsigned DEFAULT NULL COMMENT '分摊总体积（立方米）' AFTER volume,
    ADD COLUMN allocation_number varchar(24) DEFAULT NULL COMMENT '分摊批号（首张费用单号）' AFTER total_volume,
    ADD COLUMN allocation_total decimal(14,2) unsigned DEFAULT NULL COMMENT '分摊前费用总额' AFTER allocation_number;
