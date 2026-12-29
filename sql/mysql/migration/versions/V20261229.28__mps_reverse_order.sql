-- V20261229.28 生产制单反建生产订单的来源防重。前置 V20261228.87。
-- 停写并备份 mps_order，检查原有四个二级索引、split_part_id 以及新列和唯一键均未登记。
-- 仅新增两个内部标识、一个唯一约束和成对校验。既有制单两列均为空，不重算历史占用，不调整授权。
-- 单次执行。成功后核对行数、字段定义、唯一键和旧行空值。重复执行会因同名列拒绝。
-- DDL 隐式提交，中断后保持停写并核对真实结构，必要时从本次备份恢复后再确认版本。
ALTER TABLE mps_order
    ADD COLUMN reverse_customer_id bigint(20) unsigned NULL COMMENT '反建生产订单的客户主键' AFTER remark,
    ADD COLUMN reverse_source_no varchar(100) NULL COMMENT '反建生产订单的外部单号' AFTER reverse_customer_id,
    ADD UNIQUE KEY uk_mps_reverse_source (reverse_customer_id, reverse_source_no),
    ADD CONSTRAINT chk_mps_reverse_source CHECK ((reverse_customer_id IS NULL) = (reverse_source_no IS NULL));
