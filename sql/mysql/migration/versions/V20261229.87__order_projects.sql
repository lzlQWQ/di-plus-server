-- 仅用于未安装设计任务及项目的存量库，先备份并核对无同名异构表。
-- 只新建两张订单项目表，不迁移旧单据或修改授权。DDL 逐表提交，部分失败先核对已建表结构。
-- 空库如需恢复可恢复升级前备份，已产生业务数据不得删表。重复执行遇同名表报错停止，不得跳错重放。

CREATE TABLE order_project (
    id BIGINT NOT NULL COMMENT '主键',
    kind VARCHAR(12) NOT NULL COMMENT '业务入口',
    department_id BIGINT NOT NULL COMMENT '建档部门',
    number VARCHAR(18) NOT NULL COMMENT '单号',
    status VARCHAR(24) NOT NULL COMMENT '状态',
    name VARCHAR(160) NOT NULL COMMENT '名称',
    due_date DATE NOT NULL COMMENT '截止日期',
    employee_id BIGINT NOT NULL COMMENT '负责人',
    customer_id BIGINT NOT NULL COMMENT '客户',
    file_id BIGINT DEFAULT NULL COMMENT '项目附件',
    remark VARCHAR(500) DEFAULT NULL COMMENT '备注',
    opinion VARCHAR(500) DEFAULT NULL COMMENT '最近意见',
    passed TINYINT DEFAULT NULL COMMENT '结果',
    version INT NOT NULL DEFAULT 0 COMMENT '乐观锁版本',
    deleted TINYINT NOT NULL DEFAULT 0 COMMENT '逻辑删除',
    create_by BIGINT NOT NULL DEFAULT 0 COMMENT '创建人',
    create_time DATETIME NOT NULL COMMENT '创建时间',
    update_by BIGINT NOT NULL DEFAULT 0 COMMENT '更新人',
    update_time DATETIME DEFAULT NULL COMMENT '更新时间',
    PRIMARY KEY (id),
    UNIQUE KEY uk_project_number (number),
    KEY idx_project_creator (kind,deleted,create_by,create_time,id),
    KEY idx_project_department (kind,deleted,department_id,create_time,id),
    KEY idx_project_status (kind,deleted,status,create_time,id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_as_cs COMMENT='订单领域设计任务及招投标项目';

CREATE TABLE order_project_line (
    id BIGINT NOT NULL COMMENT '主键',
    document_id BIGINT NOT NULL COMMENT '项目单据',
    seq INT NOT NULL COMMENT '明细顺序',
    item_name VARCHAR(160) NOT NULL COMMENT '款名',
    style_id BIGINT DEFAULT NULL COMMENT '款号',
    color VARCHAR(100) DEFAULT NULL COMMENT '颜色',
    size VARCHAR(100) DEFAULT NULL COMMENT '尺码',
    quantity INT NOT NULL COMMENT '件数',
    material_id BIGINT DEFAULT NULL COMMENT '报价用料',
    consumption DECIMAL(24,6) DEFAULT NULL COMMENT '单件用量',
    price DECIMAL(24,6) DEFAULT NULL COMMENT '材料单价',
    bid_price DECIMAL(24,6) DEFAULT NULL COMMENT '投标单价',
    amount DECIMAL(24,6) DEFAULT NULL COMMENT '投标金额',
    line_remark VARCHAR(500) DEFAULT NULL COMMENT '要求',
    target_id BIGINT DEFAULT NULL COMMENT '关联单据',
    version INT NOT NULL DEFAULT 0 COMMENT '乐观锁版本',
    deleted TINYINT NOT NULL DEFAULT 0 COMMENT '逻辑删除',
    create_by BIGINT NOT NULL DEFAULT 0 COMMENT '创建人',
    create_time DATETIME NOT NULL COMMENT '创建时间',
    update_by BIGINT NOT NULL DEFAULT 0 COMMENT '更新人',
    update_time DATETIME DEFAULT NULL COMMENT '更新时间',
    PRIMARY KEY (id),
    UNIQUE KEY uk_project_target (target_id),
    KEY idx_project_line (document_id,deleted,seq),
    KEY idx_project_style (style_id,deleted)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_as_cs COMMENT='订单领域设计任务及招投标明细';
