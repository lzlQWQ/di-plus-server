-- V20261224.14，前置 .13。三单图片与附件独立，原附件和旧单据均不回填。
-- 验收：检查三个 JSON 列并在各类单据验证查看、添加、排序、备注、删除。
-- 失败时停止写入，按迁移记录检查已执行 DDL，恢复迁移前备份并核对版本。
ALTER TABLE trade_order
    ADD COLUMN order_pictures JSON NULL COMMENT '单据图片文件编号，按添加顺序' AFTER attachment_ids,
    ADD COLUMN order_picture_notes JSON NULL COMMENT '图片备注，与图片编号按位置对应' AFTER order_pictures,
    ADD COLUMN order_picture_sort JSON NULL COMMENT '图片展示顺序，文件编号排列' AFTER order_picture_notes;
