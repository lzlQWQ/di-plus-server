-- 仅在 V20261228.04 库存结构已就绪且本版本未执行时，停写并备份后单次执行。DDL 隐式提交。
-- 部分失败时核对两表各列和约束，仅补未完成语句或从备份恢复，禁止整批重放。
-- 库存调拨沿用旧批次维度，目标色规与 supply_record 容量一致。历史空值表示沿用原色规。
ALTER TABLE stock_line
  ADD COLUMN target_color varchar(200) NULL COMMENT '调入颜色' AFTER target_bin_id,
  ADD COLUMN target_spec varchar(200) NULL COMMENT '调入规格' AFTER target_color,
  ADD COLUMN color_series varchar(180) NULL COMMENT '调入色系' AFTER target_spec,
  ADD COLUMN release_track tinyint unsigned NULL COMMENT '释放跟单归属' AFTER color_series,
  ADD COLUMN scan_code varchar(200) NULL COMMENT '调拨来源条码' AFTER release_track,
  ADD CONSTRAINT ck_stock_release_track CHECK (release_track IS NULL OR release_track IN (0,1));
-- 现有卷匹条码沿用有效状态，期初建账与卷匹复用 uk_stock_barcode。
ALTER TABLE stock_document
  ADD COLUMN barcode_state tinyint unsigned NOT NULL DEFAULT 1 COMMENT '单内条码启用状态' AFTER reason,
  ADD CONSTRAINT ck_stock_barcode_state CHECK (barcode_state IN (0,1));
-- release_track 1 释放，0 或空值保持。barcode_state 1 启用，0 停用。
