-- 依赖 V20261229.43。旧班次不填第二、第三段，保留原有连续班次口径。
ALTER TABLE `attendance_rule`
  ADD COLUMN `second_start_minute` int unsigned DEFAULT NULL COMMENT '第二段开始分钟' AFTER `end_minute`,
  ADD COLUMN `second_end_minute` int unsigned DEFAULT NULL COMMENT '第二段结束分钟' AFTER `second_start_minute`,
  ADD COLUMN `third_start_minute` int unsigned DEFAULT NULL COMMENT '第三段开始分钟' AFTER `second_end_minute`,
  ADD COLUMN `third_end_minute` int unsigned DEFAULT NULL COMMENT '第三段结束分钟' AFTER `third_start_minute`;

CREATE TABLE `attendance_freeze` (
  `id` bigint(20) unsigned NOT NULL COMMENT '内部主键',
  `employee_id` bigint(20) unsigned NOT NULL COMMENT '业务员工',
  `period` varchar(10) NOT NULL COMMENT '冻结所属自然月或考勤日',
  `frozen` tinyint unsigned NOT NULL DEFAULT 0 COMMENT '是否冻结',
  `version` int unsigned NOT NULL DEFAULT 0 COMMENT '乐观锁版本',
  `create_by` bigint(20) NOT NULL DEFAULT 0 COMMENT '创建人',
  `create_time` datetime NOT NULL COMMENT '创建时间',
  `update_by` bigint(20) NOT NULL DEFAULT 0 COMMENT '更新人',
  `update_time` datetime DEFAULT NULL COMMENT '更新时间',
  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_attendance_freeze` (`employee_id`, `period`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_as_cs COMMENT='考勤管理 员工日月考勤冻结状态';
