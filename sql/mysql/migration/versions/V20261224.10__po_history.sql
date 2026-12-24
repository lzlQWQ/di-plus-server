-- V20261224.10，前置 .09。生产订单 PO 审批逐行追加，原单历次申请值已被覆盖，不能据现值推测旧版本。
-- 验收：同单申请、驳回、再申请、通过后，按单据和版本分别查到各次变更。
-- 中断时检查迁移记录和表结构，恢复升级前备份后重试。
CREATE TABLE trade_order_adjustment_history (
    id BIGINT UNSIGNED NOT NULL COMMENT '主键',
    order_id BIGINT UNSIGNED NOT NULL COMMENT '生产订单主键，继承单头范围',
    order_version INT UNSIGNED NOT NULL COMMENT '操作前的单头版本',
    line_id BIGINT UNSIGNED NOT NULL COMMENT '调整时的明细主键',
    position_no INT UNSIGNED NOT NULL COMMENT '调整时的行号',
    operation VARCHAR(24) NOT NULL COMMENT '申请调整、通过调整或驳回调整',
    operator_name VARCHAR(200) NULL COMMENT '操作人姓名快照',
    old_po VARCHAR(120) NULL COMMENT '原 PO',
    new_po VARCHAR(120) NULL COMMENT '申请 PO，未调整为空',
    old_quantity DECIMAL(20,8) NULL COMMENT '原件数',
    new_quantity DECIMAL(20,8) NULL COMMENT '申请件数，未调整为空',
    reason VARCHAR(500) NOT NULL COMMENT '申请原因',
    reply VARCHAR(500) NULL COMMENT '驳回说明',
    create_by BIGINT UNSIGNED NOT NULL COMMENT '操作人',
    create_time DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '操作时间',
    update_by BIGINT UNSIGNED NOT NULL DEFAULT 0 COMMENT '更新人',
    update_time DATETIME NULL COMMENT '更新时间',
    PRIMARY KEY (id),
    UNIQUE KEY uk_adjustment_line (order_id, order_version, line_id),
    KEY idx_adjustment_history (order_id, order_version DESC, position_no)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_as_cs COMMENT='生产订单 PO 调整轨迹';
