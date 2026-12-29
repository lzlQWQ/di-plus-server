-- 样衣评审补充图片。依赖 V20261228.39，主图 review_image_id 独占原图片坐标与批注。
-- 升级前停写并备份 sample_line，确认以下三列不存在。中断时根据实表核对，禁止重复执行。
ALTER TABLE sample_line
    ADD review_image2_id bigint(20) unsigned DEFAULT NULL COMMENT '样衣评审第二张图片文件' AFTER review_image_id,
    ADD review_image3_id bigint(20) unsigned DEFAULT NULL COMMENT '样衣评审第三张图片文件' AFTER review_image2_id,
    ADD review_image4_id bigint(20) unsigned DEFAULT NULL COMMENT '样衣评审第四张图片文件' AFTER review_image3_id;
-- 升级后核对历史行新增字段均为空、原主图和坐标不变。回退前导出新图片的关联关系，再由备份恢复。
