-- 依赖成品检验与送检额度迁移。先备份并停写，核对原记录均有制单及配码，失败按备份恢复。
-- 保留历史制单来源和原结论，不回填阶段、缺陷和洗后数据，不调整仓库数量或任何授权。
ALTER TABLE finished_inspection
    MODIFY mps_id bigint(20) unsigned DEFAULT NULL COMMENT '生产制单',
    MODIFY mps_line_id bigint(20) unsigned DEFAULT NULL COMMENT '制单配码',
    MODIFY mps_no varchar(384) DEFAULT NULL COMMENT '制单号',
    MODIFY production_no varchar(64) DEFAULT NULL COMMENT '生产订单号',
    ADD sample_id bigint(20) unsigned DEFAULT NULL COMMENT '样品订单' AFTER production_no,
    ADD sample_line_id bigint(20) unsigned DEFAULT NULL COMMENT '样品配码' AFTER sample_id,
    ADD sample_no varchar(64) DEFAULT NULL COMMENT '样品单号' AFTER sample_line_id,
    ADD inspection_stage varchar(12) DEFAULT NULL COMMENT '检验阶段' AFTER sample_no,
    ADD minor_qty int unsigned DEFAULT NULL COMMENT '轻微缺陷数' AFTER bad_qty,
    ADD major_qty int unsigned DEFAULT NULL COMMENT '严重缺陷数' AFTER minor_qty,
    ADD approved_name varchar(64) DEFAULT NULL COMMENT '审核人姓名' AFTER remark,
    ADD approved_at datetime DEFAULT NULL COMMENT '审核时间' AFTER approved_name,
    -- 合并来源索引。样品查询均限定 mps_id IS NULL，制单查询仍命中首列。其他索引保持不变。
    DROP INDEX idx_finished_source,
    ADD KEY idx_finished_source (mps_id,sample_id,deleted,status),
    ADD CONSTRAINT chk_finished_stage CHECK (inspection_stage IN ('EARLY','MIDDLE','FINAL')),
    ADD CONSTRAINT chk_finished_origin CHECK (
      (sample_id IS NULL AND sample_line_id IS NULL AND sample_no IS NULL
        AND mps_id IS NOT NULL AND mps_line_id IS NOT NULL AND mps_no IS NOT NULL AND production_no IS NOT NULL)
      OR (sample_id IS NOT NULL AND sample_line_id IS NOT NULL AND sample_no IS NOT NULL
        AND mps_id IS NULL AND mps_line_id IS NULL AND mps_no IS NULL AND production_no IS NULL));
-- inspection_stage EARLY 初期、MIDDLE 中期、FINAL 尾期。空值表示未记录阶段。
ALTER TABLE finished_inspection_line
    ADD wash_standard decimal(24,8) DEFAULT NULL COMMENT '洗后标准尺寸' AFTER actual,
    ADD wash_actual decimal(24,8) unsigned DEFAULT NULL COMMENT '洗后实测尺寸' AFTER wash_standard,
    ADD negative_tolerance decimal(24,8) unsigned DEFAULT NULL COMMENT '样品尺寸负公差绝对值' AFTER wash_actual,
    ADD minor_defects int unsigned DEFAULT NULL COMMENT '项目轻微缺陷数' AFTER negative_tolerance,
    ADD major_defects int unsigned DEFAULT NULL COMMENT '项目严重缺陷数' AFTER minor_defects,
    ADD CONSTRAINT chk_finished_wash CHECK (kind='SIZE' OR (wash_actual IS NULL AND wash_standard IS NULL AND negative_tolerance IS NULL));
-- 验收两类来源互斥，作废释放占用，复检沿用快照且清空实测及缺陷。
