-- 生产制单结案及成本归集。先停写并备份，确认 .43 的 chk_mps_status 和 .59 的 mps_cost 已存在。
-- 两段 DDL 各自提交；失败核对 SHOW CREATE TABLE 后按备份恢复，禁止重复执行。无权限或历史核算数据写入。
ALTER TABLE mps_order
    DROP CHECK chk_mps_status,
    ADD CONSTRAINT chk_mps_close_status CHECK (status IN ('DRAFT','APPROVED','CLOSED','VOID'));

-- 既有未确认版本均为撤销，默认值 0 保留原义。归集不代替确认，不能与确认同时生效。
ALTER TABLE mps_cost
    ADD COLUMN collected tinyint(1) unsigned NOT NULL DEFAULT 0 COMMENT '是否为结案归集的未确认版本' AFTER confirmed,
    ADD CONSTRAINT chk_mps_cost_collected CHECK (collected IN (0,1) AND collected + confirmed <= 1);
-- status 原 DRAFT 草稿、APPROVED 已审核、VOID 已作废，新增 CLOSED 已结案。只有已作废释放额度。
-- collected 0 表示原人工确认或撤销，1 表示结案归集。confirmed 1 已确认、0 未确认，归集必须未确认。
