-- 年月周工作日历。全公司按日期唯一，不依赖服务器时区、周起始日和本地语言。
-- 转换规则由业务服务计算。无配置日期沿用自然日，不回写历史单据。
CREATE TABLE basic_workday (
    id BIGINT UNSIGNED NOT NULL COMMENT '主键',
    work_date DATE NOT NULL COMMENT '日历日期',
    kind VARCHAR(12) NOT NULL COMMENT '日期性质',
    remark VARCHAR(100) NOT NULL DEFAULT '' COMMENT '日期说明',
    version INT UNSIGNED NOT NULL DEFAULT 0 COMMENT '乐观锁版本',
    create_by BIGINT UNSIGNED NOT NULL DEFAULT 0 COMMENT '创建人',
    create_time DATETIME NOT NULL COMMENT '创建时间',
    update_by BIGINT UNSIGNED NOT NULL DEFAULT 0 COMMENT '更新人',
    update_time DATETIME DEFAULT NULL COMMENT '更新时间',
    PRIMARY KEY (id),
    UNIQUE KEY uk_workday_date (work_date),
    CONSTRAINT ck_workday_kind CHECK (kind IN ('WORK','REST','HOLIDAY','EXTRA'))
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_as_cs COMMENT='年月周工作日历';
-- kind：WORK 工作日，REST 休息日，HOLIDAY 节假日，EXTRA 调班上班。
