-- 停写并备份 product_item_material、product_item_tech 及对应菜单和授权。旧用料未确认，不按当前开关追认。
-- 遇错停止，DDL 会自动提交，回退时恢复备份和配套代码，已创建的归属表按备份恢复方案处理，不要重跑完整脚本。
-- 确认动作、只读字段及开关由本批统一注册，不自动给角色授权。
ALTER TABLE product_item_material
    ADD COLUMN confirmed_by BIGINT(20) UNSIGNED NULL COMMENT '最后确认人员，反确认清空' AFTER remark,
    ADD COLUMN confirmed_by_name VARCHAR(160) NULL COMMENT '确认时的人员名称' AFTER confirmed_by,
    ADD COLUMN confirmed_at DATETIME(3) NULL COMMENT '确认时间，空为待确认' AFTER confirmed_by_name;

-- 保留已移除附件的历史归属，防止失去当前关联后退回普通文件权限。
CREATE TABLE product_item_attachment (
    item_id BIGINT(20) UNSIGNED NOT NULL COMMENT '所属款号',
    file_id BIGINT(20) UNSIGNED NOT NULL COMMENT '文件主键',
    deleted TINYINT UNSIGNED NOT NULL DEFAULT 0 COMMENT '已移除',
    PRIMARY KEY (item_id, file_id),
    KEY idx_product_attachment_file (file_id, deleted, item_id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_as_cs COMMENT='款号技术附件归属索引，审计与版本由主档管理';

-- 只插入去重后的款号和附件组合，最多为现存技术资料所有非空附件数，含已删除款号以阻止下载。
-- 先核对非空附件均为正整数主键数组，非法内容中止迁移。无附件不产生行。
START TRANSACTION;
INSERT INTO product_item_attachment (item_id, file_id)
SELECT DISTINCT t.id, a.file_id
FROM product_item_tech t
JOIN JSON_TABLE(IFNULL(t.attachments, JSON_ARRAY()), '$[*]' COLUMNS (
    file_id BIGINT(20) UNSIGNED PATH '$' ERROR ON ERROR
)) AS a ON TRUE
WHERE a.file_id IS NOT NULL;
COMMIT;
