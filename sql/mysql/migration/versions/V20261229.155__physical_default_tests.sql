-- V20261229.155 仅用于已有 .48 检验项目表的存量环境。停写核对三列均不存在后单次执行。
-- 旧记录三列均为空，默认不参与生成。负值用于缩水率等允许负界限的物测项目。
ALTER TABLE `quality_criterion`
    ADD COLUMN `physical_type` varchar(12) DEFAULT NULL COMMENT '默认物测类别' AFTER `accepted`,
    ADD COLUMN `physical_min` decimal(18,6) DEFAULT NULL COMMENT '理化项目下限，含端点，可为负' AFTER `physical_type`,
    ADD COLUMN `physical_max` decimal(18,6) DEFAULT NULL COMMENT '理化项目上限，含端点，可为负' AFTER `physical_min`,
    ADD CONSTRAINT `ck_criterion_physical` CHECK (
        (`physical_type` IS NULL AND `physical_min` IS NULL AND `physical_max` IS NULL)
        OR (`kind` = 'ITEM' AND `physical_type` IS NOT NULL AND `physical_type` IN ('FABRIC', 'ACCESSORY', 'FINISHED')
            AND (`physical_min` IS NOT NULL OR `physical_max` IS NOT NULL)
            AND (`physical_min` IS NULL OR `physical_max` IS NULL OR `physical_min` <= `physical_max`))
    );
-- physical_type：FABRIC 面料、ACCESSORY 辅料、FINISHED 成品、NULL 不加入物测默认模板。
