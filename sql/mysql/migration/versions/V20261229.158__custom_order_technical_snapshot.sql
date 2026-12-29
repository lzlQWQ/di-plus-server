-- 依赖 V20261229.78。停写备份后确认 order_custom 存在且尚无本列。
-- 历史单据保持 NULL，不自动填充或授权。重复执行应因原列已存在而失败。
ALTER TABLE `order_custom`
  ADD COLUMN `technical_data` json DEFAULT NULL COMMENT '款号尺寸、工艺及文件管理引用' AFTER `remark`;
