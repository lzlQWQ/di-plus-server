-- W07 成品入库联动。停写备份以下四表，依赖原库存和外协单据及 .61 的库存财审列，均完成后再启动服务。
-- 旧单凭图、匹数、交接、出库关联均留空。四段 DDL 分别提交，失败时核对结构，禁止直接重放。
ALTER TABLE stock_document
    ADD COLUMN receipt_image BIGINT(20) UNSIGNED NULL COMMENT '入库凭图文件' AFTER customer_id,
    ADD COLUMN receipt_origin_id BIGINT(20) UNSIGNED NULL COMMENT '自动销售的入库单' AFTER receipt_image,
    ADD COLUMN receipt_sale_id BIGINT(20) UNSIGNED NULL COMMENT '自制入库自动销售单' AFTER receipt_origin_id,
    ADD COLUMN receipt_sale_version INT UNSIGNED NULL COMMENT '自动销售预期版本' AFTER receipt_sale_id,
    ADD CONSTRAINT chk_receipt_sale_origin CHECK (
        (receipt_origin_id IS NULL OR kind='sale')
        AND ((receipt_sale_id IS NULL AND receipt_sale_version IS NULL)
        OR (kind='selfin' AND receipt_sale_id IS NOT NULL AND receipt_sale_version IS NOT NULL)));

ALTER TABLE stock_line
    ADD COLUMN dispatch_id BIGINT(20) UNSIGNED NULL COMMENT '自制入库交接单' AFTER progress_id,
    ADD COLUMN roll_count BIGINT(20) UNSIGNED NULL COMMENT '实收匹数' AFTER quantity,
    ADD CONSTRAINT chk_stock_dispatch_source CHECK (dispatch_id IS NULL OR progress_id IS NOT NULL),
    ADD CONSTRAINT chk_stock_receipt_roll CHECK (roll_count IS NULL OR roll_count > 0);

ALTER TABLE cooperation_document
    ADD COLUMN customer_id BIGINT(20) UNSIGNED NULL COMMENT '自动出库客户' AFTER warehouse_id,
    ADD COLUMN receipt_image BIGINT(20) UNSIGNED NULL COMMENT '入库凭图文件' AFTER customer_id,
    ADD COLUMN receipt_sale_id BIGINT(20) UNSIGNED NULL COMMENT '成品入库自动销售单' AFTER receipt_image,
    ADD COLUMN receipt_sale_version INT UNSIGNED NULL COMMENT '自动销售预期版本' AFTER receipt_sale_id,
    ADD COLUMN finance_approved TINYINT UNSIGNED NOT NULL DEFAULT 0 COMMENT '成品入库财审标志' AFTER receipt_sale_version,
    ADD CONSTRAINT chk_cooperation_receipt_audit CHECK (
        finance_approved=0 OR (finance_approved=1 AND kind IN ('buyin','processin') AND status='POSTED'));
-- finance_approved 0 未财审，1 已财审。
ALTER TABLE cooperation_line
    ADD COLUMN roll_count BIGINT(20) UNSIGNED NULL COMMENT '实收匹数' AFTER quantity,
    ADD CONSTRAINT chk_cooperation_receipt_roll CHECK (roll_count IS NULL OR roll_count > 0);
