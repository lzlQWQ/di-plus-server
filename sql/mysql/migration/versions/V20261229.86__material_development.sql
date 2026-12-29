-- 仅在未建面料开发单表的新系统主库部署。先停写、备份并在隔离副本验证。
-- DDL 自动提交，重复执行应因表已存在停止。核对建表结果和索引后决定是否继续后续版本。
-- 遇到结构差异或已有业务记录时禁止删表重跑，保留现场并从升级前备份恢复。
CREATE TABLE material_development (
    id bigint unsigned NOT NULL COMMENT '开发单主键',
    department_id bigint unsigned NOT NULL COMMENT '建单部门',
    name varchar(120) NOT NULL COMMENT '开发面料',
    fill_date date NOT NULL COMMENT '开单日期',
    material_id bigint unsigned DEFAULT NULL COMMENT '关联面料',
    composition varchar(200) DEFAULT NULL COMMENT '材质成分',
    spec varchar(100) DEFAULT NULL COMMENT '规格',
    yarn_count varchar(80) DEFAULT NULL COMMENT '纱支',
    density varchar(80) DEFAULT NULL COMMENT '密度',
    weight varchar(80) DEFAULT NULL COMMENT '克重说明',
    technique varchar(500) DEFAULT NULL COMMENT '工艺要求',
    demand varchar(500) DEFAULT NULL COMMENT '开发需求',
    remark varchar(500) DEFAULT NULL COMMENT '备注',
    number varchar(18) NOT NULL COMMENT '开发单号',
    status varchar(12) NOT NULL COMMENT '状态',
    create_by bigint(20) NOT NULL DEFAULT 0 COMMENT '创建人',
    create_time datetime NOT NULL COMMENT '创建时间',
    update_by bigint(20) NOT NULL DEFAULT 0 COMMENT '更新人',
    update_time datetime DEFAULT NULL COMMENT '更新时间',
    version int unsigned NOT NULL DEFAULT 0 COMMENT '并发版本',
    PRIMARY KEY (id),
    UNIQUE KEY uk_development_number (number),
    KEY ix_development_material (material_id, status),
    KEY ix_development_department (department_id, create_time, id),
    KEY ix_development_self (create_by, create_time, id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_as_cs COMMENT='物料管理 面料开发单';
-- status 为 DRAFT 待审核，APPROVED 已审核，CLOSED 已结案。
