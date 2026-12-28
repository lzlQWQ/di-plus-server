-- V20261228.12 款号管理：在原规格价格上补充生效区间，沿用原条码、组合唯一键和审核状态。
-- 仅用于未加入下述两列的存量库，升级前备份 product_sku，暂停款号写入。
-- 旧记录两端均空，不限制日期。核对记录数、非空价格、价格审核及原有授权与升级前一致。
-- 一次 ALTER 原子执行，失败先核对表结构和迁移历史，禁止盲目重放。回退须先备份期间新值再恢复旧版及备份。
ALTER TABLE `product_sku`
    ADD COLUMN `effective_from` date DEFAULT NULL COMMENT '价格生效日期，空值表示不限起始日' AFTER `cost_price`,
    ADD COLUMN `effective_to` date DEFAULT NULL COMMENT '价格截止日期，含当日，空值表示不限截止日' AFTER `effective_from`,
    ADD CONSTRAINT `ck_product_sku_effective_period` CHECK (`effective_from` <= `effective_to`);
