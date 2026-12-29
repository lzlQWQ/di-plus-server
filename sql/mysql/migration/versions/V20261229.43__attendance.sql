-- 新建两张独立考勤表，执行前确认无同名异构表，已执行时禁止重放。
CREATE TABLE `attendance_rule` (
  `id` bigint(20) unsigned NOT NULL COMMENT '内部主键',
  `kind` varchar(24) NOT NULL COMMENT '规则类型',
  `name` varchar(80) NOT NULL COMMENT '规则名称',
  `start_minute` int unsigned NULL COMMENT '开始分钟',
  `end_minute` int unsigned NULL COMMENT '结束分钟',
  `break_minutes` int unsigned NULL COMMENT '休息分钟',
  `tolerance` int unsigned NULL COMMENT '迟到宽限分钟',
  `paid` tinyint unsigned NULL COMMENT '带薪',
  `disabled_flag` tinyint unsigned NOT NULL DEFAULT 0 COMMENT '停用',
  `remark` varchar(500) NULL COMMENT '备注',
  `version` int unsigned NOT NULL DEFAULT 0 COMMENT '乐观锁版本',
  `deleted` tinyint unsigned NOT NULL DEFAULT 0 COMMENT '逻辑删除',
  `create_by` bigint(20) NOT NULL DEFAULT 0 COMMENT '创建人',
  `create_time` datetime NOT NULL COMMENT '创建时间',
  `update_by` bigint(20) NOT NULL DEFAULT 0 COMMENT '修改人',
  `update_time` datetime DEFAULT NULL COMMENT '更新时间',
  PRIMARY KEY (`id`),
  UNIQUE KEY uk_attendance_rule (`kind`,`name`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_as_cs COMMENT='考勤管理 考勤规则';
-- RuleKind SHIFT 班次、LEAVE 假别、ROLL_CALL 点名计划

CREATE TABLE `attendance_record` (
  `id` bigint(20) unsigned NOT NULL COMMENT '内部主键',
  `kind` varchar(24) NOT NULL COMMENT '业务类型',
  `employee_id` bigint(20) unsigned NOT NULL COMMENT '员工',
  `day` date NOT NULL COMMENT '考勤日期',
  `rule_id` bigint(20) unsigned NULL COMMENT '考勤规则',
  `week_mask` int unsigned NULL COMMENT '排班工作日',
  `start_minute` int unsigned NULL COMMENT '起始分钟',
  `end_minute` int unsigned NULL COMMENT '结束分钟',
  `present` tinyint unsigned NULL COMMENT '到场',
  `position` varchar(80) NULL COMMENT '岗位或外出类别',
  `headcount` int unsigned NULL COMMENT '需求人数',
  `amount` decimal(12,2) unsigned NULL COMMENT '参保基数',
  `remark` varchar(500) NULL COMMENT '事由',
  `number` varchar(80) NOT NULL COMMENT '单号',
  `status` varchar(24) NOT NULL COMMENT '审批状态',
  `department_id` bigint(20) unsigned NOT NULL COMMENT '建单部门',
  `version` int unsigned NOT NULL DEFAULT 0 COMMENT '乐观锁版本',
  `deleted` tinyint unsigned NOT NULL DEFAULT 0 COMMENT '逻辑删除',
  `create_by` bigint(20) NOT NULL DEFAULT 0 COMMENT '创建人',
  `create_time` datetime NOT NULL COMMENT '创建时间',
  `update_by` bigint(20) NOT NULL DEFAULT 0 COMMENT '修改人',
  `update_time` datetime DEFAULT NULL COMMENT '更新时间',
  PRIMARY KEY (`id`),
  UNIQUE KEY uk_attendance_number (`number`),
  KEY idx_attendance_day (`employee_id`,`day`,`status`),
  KEY idx_attendance_rule (`rule_id`,`status`),
  KEY idx_attendance_owner (`create_by`,`create_time`),
  KEY idx_attendance_department (`department_id`,`create_time`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_as_cs COMMENT='考勤管理 考勤与人事';
-- RecordKind SCHEDULE 周排班、ADJUST 调班、CLOCK 打卡、CORRECTION 补卡、LEAVE 请假、OVERTIME 加班、ROLL_CALL 点名、APPLY 用工申请、INSURANCE 参保记录、OUTSIDE 外出登记
-- RecordStatus PENDING 待审、APPROVED 已审核、REJECTED 已驳回、CANCELLED 已作废、RESTORED 已归岗
