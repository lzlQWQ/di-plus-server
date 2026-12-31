-- 产品档案：接收衣智原条码，并允许按完整条码保存打印明细。作者：lzl
-- 先扩打印明细，再扩货品规格，避免新增长条码后无法制单。
ALTER TABLE `product_label_line`
    MODIFY COLUMN `barcode` varchar(150) NOT NULL COMMENT '制单时的条码';

ALTER TABLE `product_sku`
    MODIFY COLUMN `barcode` varchar(150) NOT NULL COMMENT '条码',
    MODIFY COLUMN `external_barcode` varchar(100) DEFAULT NULL COMMENT '外部码';
