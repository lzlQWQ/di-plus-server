-- V20261228.23 面辅料关联，升级前备份 material_item，停止档案写入。
-- 适用既有 material_item 且未创建以下列和关系表的库。原记录默认未关联，不授予任何角色。
-- 验收核对主档行数与历史值不变、关系表为空、成衣分类/科目/款号反查生效。
-- 若中断，核对两条 DDL 的执行状态后仅补未执行部分。回退先保全新关联，再恢复旧程序及备份。
ALTER TABLE material_item
    ADD COLUMN voucher_subject_id BIGINT(20) UNSIGNED DEFAULT NULL COMMENT '凭证科目' AFTER category_id,
    ADD COLUMN bind_item_id BIGINT(20) UNSIGNED DEFAULT NULL COMMENT '绑定款号' AFTER voucher_subject_id,
    ADD COLUMN clothing_category_id BIGINT(20) UNSIGNED DEFAULT NULL COMMENT '成衣分类' AFTER bind_item_id;

CREATE TABLE material_item_customer (
    id BIGINT(20) UNSIGNED NOT NULL COMMENT '主键',
    material_id BIGINT(20) UNSIGNED NOT NULL COMMENT '面辅料主档',
    customer_id BIGINT(20) UNSIGNED NOT NULL COMMENT '适用客户',
    sort_order INT UNSIGNED NOT NULL COMMENT '客户在本物料内的顺序',
    version INT UNSIGNED NOT NULL DEFAULT 0 COMMENT '乐观锁版本号',
    deleted TINYINT UNSIGNED NOT NULL DEFAULT 0 COMMENT '删除状态',
    create_by BIGINT(20) UNSIGNED NOT NULL DEFAULT 0 COMMENT '创建人',
    create_time DATETIME NOT NULL COMMENT '创建时间',
    update_by BIGINT(20) UNSIGNED NOT NULL DEFAULT 0 COMMENT '更新人',
    update_time DATETIME DEFAULT NULL COMMENT '更新时间',
    PRIMARY KEY (id),
    UNIQUE KEY uk_material_customer (material_id, customer_id, (IF(deleted = 0, 1, NULL))),
    KEY idx_customer_material (customer_id, deleted, material_id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_as_cs COMMENT='面辅料适用客户，继承物料权限和范围';
-- deleted：0 正常，1 删除。
