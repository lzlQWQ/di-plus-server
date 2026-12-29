-- 仅适用未安装独立理化模块的主库。DDL 自动提交，重复执行应在首句停止，已建表时先核对结构。
-- 应用停写后备份并演练。从 information_schema 核对表、列和索引，失败时确认库表是否已创建，
-- 未创建且原因排除后仅重试本版本。结构不完整或已有记录时保持停写，从版本前备份恢复并核对上游。
CREATE TABLE quality_physical (
    id bigint(20) unsigned NOT NULL COMMENT '理化单主键',
    number varchar(60) NOT NULL COMMENT '理化单号',
    department_id bigint(20) unsigned NOT NULL COMMENT '建档部门',
    source_type varchar(30) NOT NULL COMMENT '送检来源类型',
    source_id bigint(20) unsigned NOT NULL COMMENT '供货记录或制单配码行',
    source_version int unsigned NOT NULL COMMENT '送检时来源版本',
    source_number varchar(1200) NOT NULL COMMENT '来源单号和制单款色码',
    status varchar(20) NOT NULL COMMENT '理化单状态',
    tests json NOT NULL COMMENT '带稳定行键的检测项目及报告图片引用',
    passed tinyint unsigned DEFAULT NULL COMMENT '实测是否合格',
    remark varchar(500) NOT NULL DEFAULT '' COMMENT '送检说明',
    count_id bigint(20) unsigned DEFAULT NULL COMMENT '预缩盘点单主键',
    active_source bigint(20) unsigned GENERATED ALWAYS AS (IF(status='VOID',NULL,source_id)) STORED COMMENT '非作废来源占用键',
    version int unsigned NOT NULL DEFAULT 0 COMMENT '乐观锁版本',
    create_by bigint(20) NOT NULL DEFAULT 0 COMMENT '创建人',
    create_time datetime NOT NULL COMMENT '创建时间',
    update_by bigint(20) NOT NULL DEFAULT 0 COMMENT '更新人',
    update_time datetime DEFAULT NULL COMMENT '更新时间',
    PRIMARY KEY (id),
    UNIQUE KEY uk_physical_number (number),
    UNIQUE KEY uk_physical_source (source_type,active_source),
    UNIQUE KEY uk_physical_count (count_id),
    KEY ix_physical_source (source_id,source_type,status),
    KEY ix_physical_status (status,create_time)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_as_cs COMMENT='品质管理：面辅料和成品理化送检、待转与物测报告';
-- source_type: FabricDelivery 面料送货、AccessoryDelivery 辅料送货、FabricQuality 面料检验、AccessoryQuality 辅料检验、Inbound 采购入库、MpsLine 成品制单配码。
-- status: WAIT 待转、RETURNED 退回、CLOSED 关闭、DRAFT 草稿、SUBMITTED 已提交、APPROVED 已审核、VOID 作废。
-- passed: NULL 未测完、0 不合格、1 合格。
