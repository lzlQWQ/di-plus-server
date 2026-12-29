-- 品质参数与抽检方案。依赖 V20261228.67，维护窗口备份后执行，失败核对表定义再恢复。
-- 旧版本保持空范围，检验单仍按原方案主键回显。发布键按客户、品牌和款号分类隔离。
ALTER TABLE quality_plan
    ADD COLUMN brand_id bigint(20) unsigned DEFAULT NULL COMMENT '适用品牌主键' AFTER customer_id,
    ADD COLUMN category_id bigint(20) unsigned DEFAULT NULL COMMENT '款号分类主键' AFTER brand_id,
    ADD KEY idx_quality_plan_brand (brand_id,deleted),
    ADD KEY idx_quality_plan_category (category_id,deleted),
    ADD CONSTRAINT chk_quality_plan_scope CHECK (kind='FINISHED' OR (brand_id IS NULL AND category_id IS NULL)),
    DROP INDEX uk_quality_plan_day,
    ADD UNIQUE KEY uk_quality_plan_day (kind,effective_date,(IF(published=1,IFNULL(customer_id,0),NULL)),
        (IFNULL(brand_id,0)),(IFNULL(category_id,0)),(IF(kind='AQL',sampling_level,'')),
        (IF(kind='AQL',quality_level,'')),(IFNULL(first_qty,0)));
