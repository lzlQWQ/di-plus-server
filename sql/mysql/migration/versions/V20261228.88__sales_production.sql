-- V20261228.88。升级前备份，升级后核对唯一键；恢复时先停用销售审核联动并恢复升级前备份。
-- 历史生产订单不按外部单号猜测关联。目标作废或删除仍保留来源，重新审核以来源单头版本隔离。
CREATE TABLE sales_production (
    id BIGINT(20) UNSIGNED NOT NULL COMMENT '生产订单行主键',
    production_id BIGINT UNSIGNED NOT NULL COMMENT '生产订单主键',
    sales_id BIGINT UNSIGNED NOT NULL COMMENT '销售订单主键',
    sales_line_id BIGINT UNSIGNED NOT NULL COMMENT '销售行主键',
    sales_version INT UNSIGNED NOT NULL COMMENT '转产时审核版本',
    create_by BIGINT UNSIGNED NOT NULL COMMENT '转单人',
    create_time DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '转单时间',
    update_by BIGINT UNSIGNED NOT NULL DEFAULT 0 COMMENT '更新人',
    update_time DATETIME NULL COMMENT '更新时间',
    PRIMARY KEY (id),
    UNIQUE KEY uk_sales_production_line (sales_id, sales_version, sales_line_id),
    KEY idx_sales_production_order (production_id, id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_as_cs COMMENT='销售管理-销售转生产明细关联，继承两端单据权限';
