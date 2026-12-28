-- V20261228.66。仅新增安全库存转采购关联，旧采购按仓库、物料及单位参与抵扣，不追填转单历史。
-- 升级前备份。核验采购主键唯一，草稿删除或作废保留历史。中断后核对版本及表结构，恢复升级前备份再执行。
CREATE TABLE stock_warning_purchase (
    id BIGINT(20) UNSIGNED NOT NULL COMMENT '主键，与转出的采购单主键相同',
    safety_line_id BIGINT UNSIGNED NOT NULL COMMENT '生效安全库存明细主键',
    warehouse_id BIGINT UNSIGNED NOT NULL COMMENT '转出时的目标仓库主键，仓库改名仍参与抵扣',
    line_id BIGINT UNSIGNED NOT NULL COMMENT '转出采购明细主键',
    create_by BIGINT UNSIGNED NOT NULL COMMENT '转单人',
    create_time DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '转单时间',
    update_by BIGINT UNSIGNED NOT NULL DEFAULT 0 COMMENT '更新人',
    update_time DATETIME NULL COMMENT '更新时间',
    PRIMARY KEY (id),
    KEY idx_warning_rule (safety_line_id, create_time DESC, id DESC),
    KEY idx_warning_warehouse (warehouse_id, line_id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_as_cs COMMENT='库存管理-库存预警转采购关联，随采购单和安全库存授权';
