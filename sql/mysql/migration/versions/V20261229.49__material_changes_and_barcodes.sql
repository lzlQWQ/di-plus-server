-- 前置：现有 material_item 含 remark，八个新增列和 material_item_barcode 均不存在。
-- 停写并备份后仅按版本执行一次，不对历史记录推断申请或发码。失败立即停止；
-- 核对已提交 DDL 和版本记录，恢复执行前备份并复核，禁止重复执行。
ALTER TABLE material_item
    ADD COLUMN change_name varchar(160) NULL COMMENT '拟变更名称' AFTER remark,
    ADD COLUMN change_category_id bigint(20) unsigned NULL COMMENT '拟变更分类' AFTER change_name,
    ADD COLUMN change_reason varchar(500) NULL COMMENT '变更原因' AFTER change_category_id,
    ADD COLUMN change_state varchar(16) NULL COMMENT '最近申请状态' AFTER change_reason,
    ADD COLUMN prior_name varchar(160) NULL COMMENT '变更前名称' AFTER change_state,
    ADD COLUMN prior_category_id bigint(20) unsigned NULL COMMENT '变更前分类' AFTER prior_name,
    ADD COLUMN approval_version int unsigned NULL COMMENT '审核落档版本' AFTER prior_category_id,
    ADD COLUMN merged_into_id bigint(20) unsigned NULL COMMENT '合并目标物料' AFTER approval_version;
-- change_state 空为无申请，PENDING 待审，APPROVED 审核通过，REVOKED 已撤销。

CREATE TABLE material_item_barcode (
    id bigint(20) unsigned NOT NULL COMMENT '主键',
    material_id bigint(20) unsigned NOT NULL COMMENT '面辅料档案',
    color_code varchar(100) NOT NULL DEFAULT '' COMMENT '色号，无色号为空串',
    spec varchar(100) NOT NULL DEFAULT '' COMMENT '规格，无规格为空串',
    barcode varchar(64) NOT NULL COMMENT '物料规格条码',
    version int unsigned NOT NULL DEFAULT 0 COMMENT '版本号',
    deleted tinyint unsigned NOT NULL DEFAULT 0 COMMENT '逻辑删除',
    create_by bigint(20) NOT NULL DEFAULT 0 COMMENT '创建人',
    create_time datetime NOT NULL COMMENT '创建时间',
    update_by bigint(20) NOT NULL DEFAULT 0 COMMENT '更新人',
    update_time datetime DEFAULT NULL COMMENT '更新时间',
    PRIMARY KEY (id),
    UNIQUE KEY uk_material_sku (material_id,color_code,spec),
    UNIQUE KEY uk_material_barcode (barcode)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_as_cs COMMENT='物料领域·面辅料规格条码';
