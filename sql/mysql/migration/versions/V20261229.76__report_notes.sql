-- 单独记录可追溯的报表行，字段值沿用 support_page_value。无来源单写入或默认授权。
-- 前置为已有 support_page_design 与 support_page_value，配套 .91 注册资源。停写备份后核实无同名表，单次执行。
-- 失败后核对版本与 SHOW CREATE TABLE report_note，禁止盲目重放。保持停写，必要时整库恢复到升级前备份。
CREATE TABLE report_note (
    id BIGINT(20) UNSIGNED NOT NULL COMMENT '备注主键',
    resource_code VARCHAR(64) NOT NULL COMMENT '备注设计资源',
    business_key VARCHAR(255) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_bin NOT NULL COMMENT '业务服务确认的稳定行键',
    version INT UNSIGNED NOT NULL DEFAULT 1 COMMENT '独立备注版本，首版为一',
    create_by BIGINT(20) NOT NULL DEFAULT 0 COMMENT '创建人',
    create_time DATETIME NOT NULL COMMENT '创建时间',
    update_by BIGINT(20) NOT NULL DEFAULT 0 COMMENT '更新人',
    update_time DATETIME DEFAULT NULL COMMENT '更新时间',
    PRIMARY KEY (id),
    UNIQUE KEY uk_report_note_record (resource_code, business_key)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_as_cs COMMENT='报表行扩展备注，权限继承原业务行';
