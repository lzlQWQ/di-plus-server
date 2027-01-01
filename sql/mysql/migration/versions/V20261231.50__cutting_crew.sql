-- .49 完成后停写裁剪计划、工票及业务员工。只执行一次。历史裁剪计划不生成责任人。
-- 一人可承担多岗，每岗按用户选择顺序排列。只登记人员关联，不产生工序或薪资分配。
CREATE TABLE cutting_crew (
    id bigint(20) unsigned NOT NULL COMMENT '岗位登记主键',
    plan_id bigint(20) unsigned NOT NULL COMMENT '裁剪计划',
    duty varchar(10) NOT NULL COMMENT 'LOOSEN 松布 SPREAD 拉布 CUT 裁剪 BIND 绑菲',
    seq int(10) unsigned NOT NULL COMMENT '本岗顺序',
    employee_id bigint(20) unsigned NOT NULL COMMENT '业务员工',
    create_by bigint(20) NOT NULL DEFAULT 0 COMMENT '创建人',
    create_time datetime NOT NULL COMMENT '创建时间',
    update_by bigint(20) NOT NULL DEFAULT 0 COMMENT '更新人',
    update_time datetime DEFAULT NULL COMMENT '更新时间',
    PRIMARY KEY (id),
    UNIQUE KEY uk_cc_employee (plan_id,duty,employee_id),
    UNIQUE KEY uk_cc_seq (plan_id,duty,seq),
    KEY ix_cc_employee (employee_id),
    CONSTRAINT ck_cc_duty CHECK (duty IN ('LOOSEN','SPREAD','CUT','BIND')),
    CONSTRAINT ck_cc_seq CHECK (seq > 0)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_as_cs COMMENT='裁剪计划 · 四岗责任人';
