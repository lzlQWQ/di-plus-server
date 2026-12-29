-- 依赖 V20261229.10。停写备份 material_pricing 后单次执行，失败先核对 SHOW CREATE TABLE 再恢复备份。
-- SUBMITTED 已提交，REVIEWED 已审待财审，WAIT_SYNC 已审待同步，FIN_WAIT 已财审待同步，FINANCED 已财审生效。
-- 活动采购价含普通审核生效与财审生效两种，待办状态不进入匹配，也不占用有效价唯一键。
ALTER TABLE material_pricing
    ADD COLUMN supplier_color_code VARCHAR(100) NULL COMMENT '供应商色号' AFTER color_code,
    ADD COLUMN supplier_color VARCHAR(180) NULL COMMENT '供应商颜色' AFTER supplier_color_code,
    ADD CONSTRAINT ck_pricing_supplier_color CHECK (price IS NOT NULL OR (supplier_color IS NULL AND supplier_color_code IS NULL)),
    DROP CHECK ck_pricing_status,
    ADD CONSTRAINT ck_pricing_review_status CHECK (
        status IN ('DRAFT','APPROVED','DISABLED')
        OR (price IS NOT NULL AND status IN ('SUBMITTED','REVIEWED','WAIT_SYNC','FIN_WAIT','FINANCED'))),
    DROP INDEX uk_pricing_active,
    ADD UNIQUE KEY uk_pricing_active (((IF(category_id IS NULL,material_id,0))), ((IFNULL(category_id,0))),
        unit_name, spec, color_code, min_qty, valid_from,
        ((IF(status IN ('APPROVED','FINANCED'),IFNULL(supplier_id,0),NULL))), ((IFNULL(currency_id,0))));

-- 面纱、底纱、加工、其他四类分项归属唯一报价行，继承其版本与可见范围。
CREATE TABLE material_pricing_part (
    id BIGINT(20) UNSIGNED NOT NULL COMMENT '分项主键',
    pricing_id BIGINT(20) UNSIGNED NOT NULL COMMENT '报价规则',
    position_no INT UNSIGNED NOT NULL COMMENT '分项顺序',
    kind VARCHAR(12) NOT NULL COMMENT '分项种类',
    code VARCHAR(100) NULL COMMENT '纱线编码',
    name VARCHAR(180) NULL COMMENT '纱线名称或其他项目',
    process_id BIGINT(20) UNSIGNED NULL COMMENT '外发工序',
    factory_id BIGINT(20) UNSIGNED NULL COMMENT '加工厂',
    quantity DECIMAL(20,8) UNSIGNED NULL COMMENT '用纱量',
    price DECIMAL(20,8) UNSIGNED NOT NULL COMMENT '纱价、加工单价或其他费用',
    material_cost DECIMAL(20,8) UNSIGNED NULL COMMENT '材料费',
    loss_rate DECIMAL(20,8) UNSIGNED NULL COMMENT '损耗率百分数',
    remark VARCHAR(300) NULL COMMENT '备注',
    deleted TINYINT UNSIGNED NOT NULL DEFAULT 0 COMMENT '逻辑删除',
    create_by BIGINT(20) NOT NULL DEFAULT 0 COMMENT '创建人',
    create_time DATETIME NOT NULL COMMENT '创建时间',
    update_by BIGINT(20) NOT NULL DEFAULT 0 COMMENT '更新人',
    update_time DATETIME DEFAULT NULL COMMENT '更新时间',
    PRIMARY KEY (id),
    KEY idx_pricing_part (pricing_id, deleted, position_no),
    KEY idx_pricing_process (process_id),
    KEY idx_pricing_factory (factory_id),
    CONSTRAINT ck_pricing_part_kind CHECK (
        (kind IN ('FACE','BACK') AND quantity IS NOT NULL AND quantity>0 AND name IS NOT NULL)
        OR (kind='WORK' AND process_id IS NOT NULL)
        OR (kind='OTHER' AND name IS NOT NULL))
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_as_cs COMMENT='物料管理-供应商采购报价分项';
-- kind 分项种类。FACE 面纱，BACK 底纱，WORK 加工，OTHER 其他。
