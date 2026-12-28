-- 物料检验提交、扣分与自动退单。先停写备份 supply_record，按版本执行一次，禁止覆盖历史数据。
-- 默认无提交、无判定、无自动归属，不修改存量业务状态，不发布开关或角色授权。
-- 检查历史三列均空、既有来源索引未改。MySQL DDL 隐式提交，失败停写核验版本，恢复原程序及表备份。
-- 自动退货来源锁内按 source_id、auto_return_of 及有效状态 DRAFT/APPROVED/POSTED 查重，保留 VOID/REVERSED 历史。
ALTER TABLE supply_record
    ADD COLUMN submitted tinyint unsigned NULL COMMENT '检验单提交状态' AFTER inspection_type,
    ADD COLUMN score_result varchar(64) NULL COMMENT '面料检验扣分判定' AFTER submitted,
    ADD COLUMN auto_return_of bigint unsigned NULL COMMENT '自动退货所属检验单主键' AFTER source_type,
    ADD CONSTRAINT chk_supply_auto_return CHECK (auto_return_of IS NULL OR kind IN ('Reject', 'Return')),
    ADD CONSTRAINT chk_supply_submitted CHECK (submitted IS NULL OR
        (kind IN ('FabricQuality', 'AccessoryQuality') AND submitted IN (0, 1)));
-- submitted 取值为 1 已提交，0 或 NULL 未提交。score_result 记录判定文字，分卷判定时同时记录不合格卷数。
