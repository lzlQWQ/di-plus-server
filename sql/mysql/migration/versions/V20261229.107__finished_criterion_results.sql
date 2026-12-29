-- 依赖 V20261229.34、V20261229.48。停写备份两表，确认无同名列或约束再执行，失败恢复备份。
-- 已有审核人姓名保留历史原值，不按姓名反推人员主键。新审核按业务审计字段授权、按页核对当前姓名。
ALTER TABLE finished_inspection
    ADD approved_by bigint(20) unsigned DEFAULT NULL COMMENT '审核人' AFTER approved_name,
    ADD pending_result tinyint unsigned NOT NULL DEFAULT 0 COMMENT '含待确认的检验项目' AFTER passed,
    ADD CONSTRAINT chk_finished_pending CHECK (pending_result IN (0,1) AND (pending_result=0 OR status<>'APPROVED'));
-- pending_result 0 无待确认、1 待确认。审核前必须逐项完成判定。
ALTER TABLE finished_inspection_line
    ADD criterion_id bigint(20) unsigned DEFAULT NULL COMMENT '检验项目来源' AFTER kind,
    ADD criterion_version int unsigned DEFAULT NULL COMMENT '检验项目版本' AFTER criterion_id,
    ADD result_status varchar(12) DEFAULT NULL COMMENT '项目判定' AFTER qualified,
    ADD result_images varchar(200) DEFAULT NULL COMMENT '项目实拍图片文件编号' AFTER result_status,
    DROP CHECK chk_finished_kind,
    ADD CONSTRAINT chk_finished_line_kind CHECK (kind IN ('SIZE','MATERIAL','CRAFT','RESULT')),
    ADD CONSTRAINT chk_finished_result CHECK (
        (kind='RESULT' AND criterion_id IS NOT NULL AND criterion_version IS NOT NULL
            AND result_status IS NOT NULL AND result_status IN ('PASS','FAIL','PENDING','NA'))
        OR (kind<>'RESULT' AND criterion_id IS NULL AND criterion_version IS NULL
            AND result_status IS NULL AND result_images IS NULL));
-- kind RESULT 逐项检验。result_status PASS 合格、FAIL 不合格、PENDING 待确认、NA 不适用。
-- 验收按同一检验单的稳定项目键防重，审核、反审、作废、明细扩展值及图片权限独立复核。
