-- 基础档案供当前公司共享，版本只执行一次。升级前核实基本档案和地址结构，禁止在旧衣智执行。
ALTER TABLE basic_delivery_address
    ADD COLUMN default_flag TINYINT UNSIGNED NOT NULL DEFAULT 0 COMMENT '默认送货地址' AFTER disabled_flag,
    ADD UNIQUE KEY uk_active_default ((IF(deleted=0 AND default_flag=1,1,NULL)));

CREATE TABLE basic_freight (
    id BIGINT UNSIGNED NOT NULL COMMENT '档案主键',
    name VARCHAR(100) NOT NULL COMMENT '运价名称',
    supplier_id BIGINT UNSIGNED NOT NULL COMMENT '供应商',
    transport_id BIGINT UNSIGNED NOT NULL COMMENT '运输方式',
    depart VARCHAR(100) NOT NULL COMMENT '出发地',
    destination VARCHAR(100) NOT NULL COMMENT '目的地',
    begin_date DATE NOT NULL COMMENT '生效日期',
    end_date DATE NOT NULL COMMENT '截止日期',
    min_qty INT UNSIGNED NOT NULL COMMENT '起始数量',
    max_qty INT UNSIGNED NOT NULL COMMENT '截止数量',
    unit VARCHAR(20) NOT NULL COMMENT '计价单位',
    price DECIMAL(18,4) UNSIGNED NOT NULL COMMENT '单价',
    arrival_days INT UNSIGNED NULL COMMENT '运输天数',
    remark VARCHAR(500) NULL COMMENT '备注',
    approved_flag TINYINT UNSIGNED NOT NULL DEFAULT 0 COMMENT '已审核',
    disabled_flag TINYINT UNSIGNED NOT NULL DEFAULT 0 COMMENT '停用状态',
    version INT UNSIGNED NOT NULL DEFAULT 0 COMMENT '版本号',
    deleted TINYINT UNSIGNED NOT NULL DEFAULT 0 COMMENT '逻辑删除',
    create_by BIGINT(20) NOT NULL DEFAULT 0 COMMENT '创建人',
    create_time DATETIME NOT NULL COMMENT '创建时间',
    update_by BIGINT(20) NOT NULL DEFAULT 0 COMMENT '更新人',
    update_time DATETIME DEFAULT NULL COMMENT '更新时间',
    PRIMARY KEY (id),
    UNIQUE KEY uk_segment (supplier_id,transport_id,depart,destination,unit,begin_date,end_date,min_qty,max_qty,(IF(deleted=0,1,NULL))),
    KEY idx_transport (transport_id,deleted),
    KEY idx_created (deleted,create_time,id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_as_cs COMMENT='基础档案·分段运价';

CREATE TABLE basic_freight_history (
    id BIGINT UNSIGNED NOT NULL COMMENT '档案主键',
    name VARCHAR(100) NOT NULL COMMENT '运价名称',
    supplier_id BIGINT UNSIGNED NOT NULL COMMENT '供应商',
    transport_id BIGINT UNSIGNED NOT NULL COMMENT '运输方式',
    depart VARCHAR(100) NOT NULL COMMENT '出发地',
    destination VARCHAR(100) NOT NULL COMMENT '目的地',
    begin_date DATE NOT NULL COMMENT '生效日期',
    end_date DATE NOT NULL COMMENT '截止日期',
    min_qty INT UNSIGNED NOT NULL COMMENT '起始数量',
    max_qty INT UNSIGNED NOT NULL COMMENT '截止数量',
    unit VARCHAR(20) NOT NULL COMMENT '计价单位',
    price DECIMAL(18,4) UNSIGNED NOT NULL COMMENT '单价',
    arrival_days INT UNSIGNED NULL COMMENT '运输天数',
    remark VARCHAR(500) NULL COMMENT '备注',
    approved_flag TINYINT UNSIGNED NOT NULL DEFAULT 0 COMMENT '已审核',
    disabled_flag TINYINT UNSIGNED NOT NULL DEFAULT 0 COMMENT '停用状态',
    version INT UNSIGNED NOT NULL DEFAULT 0 COMMENT '版本号',
    deleted TINYINT UNSIGNED NOT NULL DEFAULT 0 COMMENT '逻辑删除',
    create_by BIGINT(20) NOT NULL DEFAULT 0 COMMENT '创建人',
    create_time DATETIME NOT NULL COMMENT '创建时间',
    update_by BIGINT(20) NOT NULL DEFAULT 0 COMMENT '更新人',
    update_time DATETIME DEFAULT NULL COMMENT '更新时间',
    PRIMARY KEY (id, version)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_as_cs COMMENT='基础档案·分段运价审核快照';

CREATE TABLE basic_trade (
    id BIGINT UNSIGNED NOT NULL COMMENT '档案主键',
    name VARCHAR(100) NOT NULL COMMENT '项目名称',
    trade_kind VARCHAR(20) NOT NULL COMMENT '项目类别',
    parent_id BIGINT UNSIGNED NULL COMMENT '上级项目',
    transport_id BIGINT UNSIGNED NULL COMMENT '运输方式',
    price DECIMAL(18,4) UNSIGNED NULL COMMENT '费用单价',
    unit VARCHAR(20) NULL COMMENT '计价单位',
    name_en VARCHAR(160) NULL COMMENT '英文名称',
    sort_order INT UNSIGNED NULL COMMENT '同级顺序',
    remark VARCHAR(500) NULL COMMENT '备注',
    disabled_flag TINYINT UNSIGNED NOT NULL DEFAULT 0 COMMENT '停用状态',
    version INT UNSIGNED NOT NULL DEFAULT 0 COMMENT '版本号',
    deleted TINYINT UNSIGNED NOT NULL DEFAULT 0 COMMENT '逻辑删除',
    create_by BIGINT(20) NOT NULL DEFAULT 0 COMMENT '创建人',
    create_time DATETIME NOT NULL COMMENT '创建时间',
    update_by BIGINT(20) NOT NULL DEFAULT 0 COMMENT '更新人',
    update_time DATETIME DEFAULT NULL COMMENT '更新时间',
    PRIMARY KEY (id),
    UNIQUE KEY uk_siblings (trade_kind,(IFNULL(parent_id,0)),name,(IFNULL(transport_id,0)),(IF(deleted=0,1,NULL))),
    KEY idx_parent (parent_id,deleted),
    KEY idx_transport (transport_id,deleted),
    KEY idx_sort (deleted,sort_order,create_time,id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_as_cs COMMENT='基础档案·港口与进出口费用';

-- 项目类别见 BasicTradeKindEnum，港口、港杂费、船东、运费、进口费用、出口费用及外贸费用。
