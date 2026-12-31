-- V20261231.09 生产订单明细选用的货品规格
-- 适用：主库已完成 V20261231.08 货品条码扩长，trade_order_line 含 size_name 且三列均不存在。
-- 选定条码与 V20261231.08 的 product_sku.barcode 一致，最长 150 字符。
-- 仅新增可空列，不按款号、色码、品牌、当前规格或下游制单反推原单。
-- 验收：核对列顺序、类型与可空性，未进行业务写入前原行三列均应为 NULL。
-- 中断：先核对实际表结构与版本记录。三列均未加时按安装说明续办，已加则禁止重放。
ALTER TABLE `trade_order_line`
    ADD COLUMN `sku_id` bigint unsigned NULL DEFAULT NULL COMMENT '生产明细选定的货品规格主键' AFTER `size_name`,
    ADD COLUMN `sku_version` int unsigned NULL DEFAULT NULL COMMENT '选定货品规格时的版本号' AFTER `sku_id`,
    ADD COLUMN `sku_barcode` varchar(150) NULL DEFAULT NULL COMMENT '选定货品规格时的条码' AFTER `sku_version`;
