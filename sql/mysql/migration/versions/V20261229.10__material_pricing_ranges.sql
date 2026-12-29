-- 依赖 V20261228.65。停写备份 material_pricing 后单次执行，失败先核对 SHOW CREATE TABLE 再恢复备份。
-- 原有记录保持按物料生效。仅损耗允许分类、右端点和固定数量，采购价继续按供应商匹配。
ALTER TABLE material_pricing
    ADD COLUMN category_id BIGINT(20) UNSIGNED NULL COMMENT '适用分类，空为指定物料' AFTER material_id,
    ADD COLUMN max_qty DECIMAL(20,8) UNSIGNED NULL COMMENT '损耗数量上限，含边界' AFTER min_qty,
    ADD COLUMN fixed_loss DECIMAL(20,8) UNSIGNED NULL COMMENT '每条适用生产用料的固定损耗量' AFTER loss_rate,
    DROP CHECK ck_pricing_kind,
    ADD CONSTRAINT ck_pricing_range CHECK (max_qty IS NULL OR max_qty > min_qty),
    ADD CONSTRAINT ck_pricing_kind_v2 CHECK (
        (price IS NOT NULL AND price >= 0 AND supplier_id IS NOT NULL AND loss_rate IS NULL
            AND fixed_loss IS NULL AND max_qty IS NULL AND category_id IS NULL)
        OR (price IS NULL AND supplier_id IS NULL AND currency_id IS NULL
            AND ((loss_rate IS NOT NULL AND loss_rate >= 0 AND fixed_loss IS NULL)
                OR (fixed_loss IS NOT NULL AND fixed_loss >= 0 AND loss_rate IS NULL)))),
    DROP INDEX uk_pricing_active,
    ADD UNIQUE KEY uk_pricing_active (((IF(category_id IS NULL,material_id,0))), ((IFNULL(category_id,0))),
        unit_name, spec, color_code, min_qty, valid_from,
        ((IF(status='APPROVED',IFNULL(supplier_id,0),NULL))), ((IFNULL(currency_id,0)))),
    ADD KEY idx_pricing_category (category_id, status, valid_from);
