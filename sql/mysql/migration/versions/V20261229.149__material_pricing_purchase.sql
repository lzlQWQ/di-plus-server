-- 依赖 V20261229.31。停写并备份 material_pricing 后执行一次，旧记录的来源列均为空。
-- 同一供应商的同一采购行只有一条未停用的自动报价。复用原供应商索引前缀，逆向按供应商和原单定位。
-- 失败先核对 SHOW CREATE TABLE 及迁移记录，未生效再重试。退版时停写并保留已生成的来源关系。
ALTER TABLE material_pricing
    ADD COLUMN purchase_id BIGINT(20) UNSIGNED NULL COMMENT '自动引价来源采购单，手工报价为空' AFTER status,
    ADD COLUMN purchase_line_id BIGINT(20) UNSIGNED NULL COMMENT '引价同档合并时首条采购明细' AFTER purchase_id,
    ADD CONSTRAINT ck_pricing_purchase_source CHECK (
        (purchase_id IS NULL AND purchase_line_id IS NULL)
        OR (purchase_id IS NOT NULL AND purchase_line_id IS NOT NULL AND supplier_id IS NOT NULL AND price IS NOT NULL)),
    DROP INDEX idx_pricing_supplier,
    ADD UNIQUE KEY uk_pricing_purchase (supplier_id, purchase_id, ((IF(status='DISABLED',NULL,purchase_line_id))));
