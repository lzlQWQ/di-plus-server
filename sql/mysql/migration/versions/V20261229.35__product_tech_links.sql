-- 依赖 V20261228.37、.38。停写备份后按序执行一次，下一版 .36 继续扩充分组。
-- 扩展两张技术资料表并建立按组的文件归属索引，不改历史资料或授权。重复执行会在原约束不存在时失败。
-- 每段 DDL 独立提交。中断时先核对三张表的 SHOW CREATE TABLE 及归属数，按实际缺项补齐或从同一时点备份恢复。
ALTER TABLE `product_item_tech_line`
    DROP CHECK chk_tech_line_group_v37,
    ADD COLUMN issue_qty int unsigned DEFAULT NULL COMMENT '标准包装配发件数' AFTER quantity,
    ADD COLUMN wash_symbol varchar(120) DEFAULT NULL COMMENT '洗涤图示名称' AFTER picture,
    ADD COLUMN composition varchar(300) DEFAULT NULL COMMENT '面料成分' AFTER wash_symbol,
    ADD COLUMN english_name varchar(200) DEFAULT NULL COMMENT '英文品名' AFTER composition,
    ADD COLUMN customs_unit varchar(40) DEFAULT NULL COMMENT '报关单位' AFTER english_name,
    ADD COLUMN tag_rate decimal(12,6) unsigned DEFAULT NULL COMMENT '吊牌费率（%）' AFTER customs_unit,
    ADD COLUMN formula varchar(300) DEFAULT NULL COMMENT '报关换算公式' AFTER tag_rate,
    ADD COLUMN paper_date date DEFAULT NULL COMMENT '制版日期' AFTER formula,
    ADD COLUMN paper_file varchar(19) DEFAULT NULL COMMENT '纸样原文件' AFTER paper_date,
    ADD COLUMN paper_id bigint(20) unsigned DEFAULT NULL COMMENT '关联纸样行' AFTER paper_file,
    ADD COLUMN process_remark varchar(300) DEFAULT NULL COMMENT '图样工艺要求' AFTER paper_id,
    ADD CONSTRAINT chk_tech_line_group_v35 CHECK (group_code IN (
        'consumption','pack','wash','fee','grade','fitting','fill','box','standard','customs','paper','pattern')),
    ADD CONSTRAINT chk_tech_links_v35 CHECK (
        (group_code = 'paper' OR (paper_date IS NULL AND paper_file IS NULL))
        AND (group_code = 'pattern' OR (paper_id IS NULL AND process_remark IS NULL))
        AND (group_code = 'wash' OR (wash_symbol IS NULL AND composition IS NULL))
        AND (group_code = 'customs' OR (english_name IS NULL AND customs_unit IS NULL AND tag_rate IS NULL AND formula IS NULL))
        AND (group_code = 'standard' OR issue_qty IS NULL)
        AND (group_code <> 'standard' OR (scheme_name IS NOT NULL AND style_color IS NOT NULL AND quantity IS NULL))
        AND (group_code <> 'customs' OR (country IS NOT NULL AND code IS NOT NULL AND customs_unit IS NOT NULL))
        AND (group_code <> 'paper' OR (scheme_name IS NOT NULL AND code IS NOT NULL))
        AND (group_code <> 'pattern' OR code IS NOT NULL)
    );
-- group_code 新增 standard 标准包装、customs 报关资料、paper 纸样、pattern 图样。

ALTER TABLE `product_item_tech_version`
    DROP CHECK chk_tech_version_group_v37,
    DROP CHECK chk_tech_review_state_v37,
    ADD CONSTRAINT chk_tech_version_group_v35 CHECK (group_code IN (
        'consumption','pack','wash','fee','grade','fitting','fill','box','standard','customs','paper','pattern')),
    ADD CONSTRAINT chk_tech_review_state_v35 CHECK (
        (approved_flag = 0 AND approver_id IS NULL AND approve_time IS NULL)
        OR (approved_flag = 1 AND group_code IN ('pack','fee','grade','fill','box','paper')
            AND approver_id IS NOT NULL AND approve_time IS NOT NULL)
    );
-- 同一款同一分组沿用 uk_tech_version_item_group。审核只新增 paper。

-- 归属索引使用组合键。分组版本、操作人与审计仍由原款号技术资料管理。
-- 已移除的绑定必须保留，避免文件退回通用访问权限。按文件主键反查授权来源。
CREATE TABLE product_item_tech_file (
    item_id bigint(20) unsigned NOT NULL COMMENT '所属款号',
    group_code varchar(20) NOT NULL COMMENT '技术分组',
    field_code varchar(20) NOT NULL COMMENT '文件所属字段',
    file_id bigint(20) unsigned NOT NULL COMMENT '文件主键',
    deleted tinyint unsigned NOT NULL DEFAULT 0 COMMENT '已移除',
    PRIMARY KEY (item_id, group_code, field_code, file_id),
    KEY idx_tech_file_source (file_id, deleted, item_id),
    CONSTRAINT chk_tech_file_source CHECK (
        (field_code='picture' AND group_code IN ('pack','wash','fill','paper','pattern'))
        OR (field_code='paperFile' AND group_code='paper')
    )
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_as_cs COMMENT='款号技术图片与纸样原件归属索引';
-- picture 为包装、洗唛、充绒、纸样或图样图片，paperFile 为纸样原件；deleted 为 0 有效、1 已移除。
-- 旧表尚无纸样原件，最多按历史非空图片行数填充。有效与已删除行同组复用同一文件时，以有效行优先。
START TRANSACTION;
INSERT INTO product_item_tech_file (item_id, group_code, field_code, file_id, deleted)
SELECT item_id, group_code, 'picture', CAST(picture AS UNSIGNED), MIN(deleted)
FROM product_item_tech_line
WHERE picture IS NOT NULL AND group_code IN ('pack','wash','fill')
GROUP BY item_id, group_code, CAST(picture AS UNSIGNED);
COMMIT;
