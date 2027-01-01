-- 计时工单归工资域。仅在 .39 后的停写窗口中核对表名及布局键为空再执行一次。
-- 不修改工资表、既有计时行、工票或人员资料。旧工资不回填。DDL 隐式提交。
CREATE TABLE workpay_hours (
    id bigint unsigned NOT NULL COMMENT '计时工单主键',
    number varchar(50) NOT NULL COMMENT 'TW 计时单号',
    department_id bigint unsigned NOT NULL COMMENT '建档部门',
    employee_id bigint unsigned NOT NULL COMMENT '业务员工',
    work_date date NOT NULL COMMENT '计时日期，归属自然月',
    plan_id bigint unsigned DEFAULT NULL COMMENT '实际裁剪计划，含派工工票所属计划',
    plan_number varchar(100) DEFAULT NULL COMMENT '裁剪计划号快照',
    operation_id bigint unsigned DEFAULT NULL COMMENT '制单工序或派工工序档案',
    dispatch_id bigint unsigned DEFAULT NULL COMMENT '已签收派工，按原生产员工计时',
    dispatch_number varchar(100) DEFAULT NULL COMMENT '派工号快照',
    task_name varchar(180) NOT NULL COMMENT '工序名快照或独立计时事项',
    quantity int unsigned DEFAULT NULL COMMENT '关联计时件数，按计划及工序累计占用',
    start_time char(5) DEFAULT NULL COMMENT '同一天的起始时间 HH:mm',
    end_time char(5) DEFAULT NULL COMMENT '同一天的结束时间 HH:mm',
    manual_hours decimal(10,8) unsigned DEFAULT NULL COMMENT '未按时段登记时手工填写的小时数',
    hours decimal(10,8) unsigned NOT NULL COMMENT '核定计时小时，按工资明细精度保留八位小数',
    price decimal(16,6) unsigned NOT NULL COMMENT '每小时核准价',
    amount decimal(20,2) unsigned NOT NULL COMMENT '本次计时金额，按行四舍五入到分',
    status varchar(16) NOT NULL COMMENT 'DRAFT 草稿、APPROVED 已审核、FINANCED 已财核、VOID 已作废',
    remark varchar(500) DEFAULT NULL COMMENT '计时说明',
    version int unsigned NOT NULL DEFAULT 0 COMMENT '乐观锁版本号',
    deleted tinyint unsigned NOT NULL DEFAULT 0 COMMENT '逻辑删除标志，0 正常，1 删除',
    create_by bigint unsigned NOT NULL DEFAULT 0 COMMENT '创建人',
    create_time datetime NOT NULL COMMENT '创建时间',
    update_by bigint unsigned NOT NULL DEFAULT 0 COMMENT '更新人',
    update_time datetime DEFAULT NULL COMMENT '更新时间',
    PRIMARY KEY (id),
    UNIQUE KEY uk_wh_number (number),
    KEY ix_wh_employee (employee_id, work_date, status, deleted),
    KEY ix_wh_plan_operation (plan_id, operation_id, status, deleted),
    KEY ix_wh_dispatch (dispatch_id, status, deleted),
    KEY ix_wh_department (department_id, work_date, id),
    KEY ix_wh_creator (create_by, work_date, id),
    CONSTRAINT ck_wh_status CHECK (status IN ('DRAFT','APPROVED','FINANCED','VOID')),
    CONSTRAINT ck_wh_quantity CHECK (
        (plan_id IS NULL AND operation_id IS NULL AND dispatch_id IS NULL AND quantity IS NULL)
        OR (plan_id IS NOT NULL AND operation_id IS NOT NULL AND quantity IS NOT NULL AND quantity > 0)),
    CONSTRAINT ck_wh_source CHECK ((plan_id IS NULL) = (plan_number IS NULL)
        AND (dispatch_id IS NULL) = (dispatch_number IS NULL)),
    CONSTRAINT ck_wh_clock CHECK (
        (manual_hours IS NOT NULL AND manual_hours = hours AND start_time IS NULL AND end_time IS NULL)
        OR (manual_hours IS NULL AND start_time IS NOT NULL AND end_time IS NOT NULL AND start_time < end_time)),
    CONSTRAINT ck_wh_amount CHECK (hours > 0 AND hours <= 24 AND price > 0 AND amount > 0 AND amount = ROUND(hours * price, 2))
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_as_cs COMMENT='工资核算 独立计时工单与计划工序用量';

START TRANSACTION;
SET @hours_design_id = (SELECT COALESCE(MAX(id),0) FROM support_page_design);
INSERT INTO support_page_design(id,resource_code,layout_text)
VALUES (@hours_design_id+1,'workHours','{"fields":[],"actions":[]}');
COMMIT;
