-- 面辅料抽检参数按适用物料分类、批量区间及送检日匹配。依赖 V20261229.12。
-- 维护窗口备份后执行。旧版未配置参数时沿用原建议和档位，不回写历史检验单。失败先核对表定义再恢复。
ALTER TABLE quality_plan
    ADD COLUMN material_category_id bigint(20) unsigned DEFAULT NULL COMMENT '适用物料分类主键' AFTER category_id,
    ADD COLUMN min_qty decimal(16,6) unsigned DEFAULT NULL COMMENT '起始数量（含）' AFTER material_category_id,
    ADD COLUMN max_qty decimal(16,6) unsigned DEFAULT NULL COMMENT '截止数量（含）' AFTER min_qty,
    ADD COLUMN inspection_method varchar(8) DEFAULT NULL COMMENT '建议检验方式' AFTER max_qty,
    ADD COLUMN inspection_rate decimal(7,4) unsigned DEFAULT NULL COMMENT '抽检率（百分比）' AFTER inspection_method,
    ADD COLUMN fixed_qty decimal(16,6) unsigned DEFAULT NULL COMMENT '定额抽检数' AFTER inspection_rate,
    ADD COLUMN flaw_standard varchar(100) DEFAULT NULL COMMENT '疵点标准' AFTER fixed_qty,
    ADD COLUMN sort_order int unsigned DEFAULT NULL COMMENT '面辅料方案排序号' AFTER flaw_standard,
    -- 按客户、类型、发布状态、删除标记查候选，再按物料分类、送检日过滤。分类反查只检验是否有引用。
    DROP INDEX idx_quality_plan_customer,
    ADD KEY idx_quality_plan_customer (customer_id,kind,published,deleted,material_category_id,effective_date),
    ADD CONSTRAINT chk_quality_plan_material CHECK (kind IN ('FABRIC','ACCESSORY') OR
        (material_category_id IS NULL AND min_qty IS NULL AND max_qty IS NULL AND inspection_method IS NULL
         AND inspection_rate IS NULL AND fixed_qty IS NULL AND flaw_standard IS NULL AND sort_order IS NULL)),
    ADD CONSTRAINT chk_quality_plan_range CHECK (max_qty IS NULL OR (min_qty IS NOT NULL AND max_qty>0 AND max_qty>=min_qty)),
    ADD CONSTRAINT chk_quality_plan_method CHECK (
        ((inspection_method IS NULL OR inspection_method='FULL' OR (inspection_method='AQL' AND kind='ACCESSORY'
           AND sampling_level IS NOT NULL AND quality_level IS NOT NULL)) AND inspection_rate IS NULL AND fixed_qty IS NULL)
        OR (inspection_method IS NOT NULL AND inspection_method='RATE' AND inspection_rate IS NOT NULL
            AND inspection_rate>0 AND inspection_rate<=100 AND fixed_qty IS NULL)
        OR (inspection_method IS NOT NULL AND inspection_method='FIXED' AND fixed_qty IS NOT NULL AND fixed_qty>0 AND inspection_rate IS NULL)),
    DROP INDEX uk_quality_plan_day,
    ADD UNIQUE KEY uk_quality_plan_day (kind,effective_date,(IF(published=1,IFNULL(customer_id,0),NULL)),
        (IFNULL(brand_id,0)),(IFNULL(category_id,0)),(IFNULL(material_category_id,0)),(IFNULL(min_qty+1,0)),
        (IF(kind='AQL',sampling_level,'')),(IF(kind='AQL',quality_level,'')),(IFNULL(first_qty,0)));
-- inspection_method 可取 FULL 全检、AQL 抽样水平、RATE 比例、FIXED 定额。
