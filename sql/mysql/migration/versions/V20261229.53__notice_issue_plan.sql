-- 前置 V20261228.44，停写并备份 notice_document、notice_allocation，核实下列列尚不存在后执行一次。
-- DDL 非事务，失败立即停止，按版本对照备份恢复两表，禁止整批重放。仅追加可空字段，不追写历史、不动授权。
ALTER TABLE notice_document
    ADD COLUMN issue_images varchar(180) NULL COMMENT '出库图片' AFTER remark,
    ADD COLUMN force_reason varchar(200) NULL COMMENT '强制出库原因' AFTER issue_images,
    ADD COLUMN application_id bigint(20) unsigned NULL COMMENT '原申请单' AFTER force_reason,
    ADD COLUMN count_id bigint(20) unsigned NULL COMMENT '余料盘点单' AFTER application_id,
    ADD COLUMN application_line_id bigint(20) unsigned NULL COMMENT '原申请行' AFTER count_id,
    ADD COLUMN force_by bigint(20) unsigned NULL COMMENT '强制出库申请人' AFTER application_line_id;

ALTER TABLE notice_allocation
    ADD COLUMN dye_lot varchar(64) NULL COMMENT '缸号' AFTER quantity,
    ADD COLUMN case_code varchar(64) NULL COMMENT '箱号' AFTER dye_lot,
    ADD COLUMN group_code varchar(64) NULL COMMENT '组号' AFTER case_code,
    ADD COLUMN roll_code varchar(64) NULL COMMENT '卷匹号' AFTER group_code,
    ADD COLUMN frame_code varchar(64) NULL COMMENT '分框号' AFTER roll_code,
    ADD COLUMN scan_code varchar(64) NULL COMMENT '批次条码' AFTER frame_code;

