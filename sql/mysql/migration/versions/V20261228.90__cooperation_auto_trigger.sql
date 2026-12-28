-- 物料加工自动领料及入库。停写备份，确认 V20261228.52 已执行，目标列和约束尚不存在。
-- 既有 source_id 保留加工额度归属。仅自动转出的新单登记审核触发主键，不回填存量或授予权限。
ALTER TABLE cooperation_document
    ADD COLUMN auto_trigger_id bigint unsigned NULL COMMENT '自动生成触发单据' AFTER source_id,
    ADD CONSTRAINT ck_coop_auto_trigger CHECK (
        auto_trigger_id IS NULL OR
        (auto_trigger_id > 0 AND auto_trigger_id <> id AND source_id IS NOT NULL AND
         (kind IN ('fabricissue', 'accessoryissue') OR
          (kind IN ('fabricin', 'accessoryin') AND source_id = auto_trigger_id)))
    );
-- 验收新增列默认空、约束可见。查询按来源复用 idx_coop_source。DDL 隐式提交，中断时核对结构并从备份恢复，勿直接重跑。
