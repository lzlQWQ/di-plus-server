-- 两类分类按已有身份和字段资源独立授权。历史空值表示尚未维护。
ALTER TABLE partner_category
    ADD COLUMN customized TINYINT(1) UNSIGNED NULL COMMENT '是否定制',
    ADD COLUMN industry_code VARCHAR(20) NULL COMMENT '行业编码',
    ADD COLUMN remark VARCHAR(255) NULL COMMENT '备注';
