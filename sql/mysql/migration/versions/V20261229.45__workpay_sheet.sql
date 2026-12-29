-- P08 仅适用于无同名表的新升级。无 DML 和授权，重复执行前核对三张表及唯一键。
-- DDL 隐式提交。中断后只补缺失对象，已产生单据时须保留历史并按备份恢复。

CREATE TABLE workpay_sheet (
  id bigint(20) NOT NULL COMMENT '主键',
  `number` varchar(32) NOT NULL COMMENT '工资单号',
  `department_id` bigint(20) NOT NULL COMMENT '工资建档部门',
  `employee_id` bigint(20) NOT NULL COMMENT '工资归属',
  `month` varchar(7) NOT NULL COMMENT '工资月份',
  `status` varchar(32) NOT NULL COMMENT '单据状态',
  `include_reward` tinyint(1) NOT NULL COMMENT '计入绩效',
  `remark` varchar(500) NULL COMMENT '备注',
  `base_amount` decimal(28,2) NOT NULL COMMENT '工票小计',
  `reward` decimal(28,2) NOT NULL COMMENT '绩效金额',
  `amount` decimal(28,2) NOT NULL COMMENT '应结金额',
  version int NOT NULL DEFAULT 0 COMMENT '并发版本',
  deleted tinyint(1) NOT NULL DEFAULT 0 COMMENT '删除标识',
  create_by bigint(20) NOT NULL DEFAULT 0 COMMENT '创建人',
  create_time datetime NOT NULL COMMENT '创建时间',
  update_by bigint(20) NOT NULL DEFAULT 0 COMMENT '更新人',
  update_time datetime DEFAULT NULL COMMENT '更新时间',
  active_month varchar(7) GENERATED ALWAYS AS (IF(status <> 'VOID' AND deleted = 0, `month`, NULL)) STORED COMMENT '非作废工资单独占的员工月份',
  UNIQUE KEY uk_workpay_employee_month(employee_id, active_month),
  UNIQUE KEY uk_workpay_number(number),
  KEY ix_workpay_scope(department_id,create_by),
  KEY ix_workpay_month(`month`,status),
  PRIMARY KEY(id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_as_cs COMMENT='生产管理·员工月工资';
-- status 工资状态 DRAFT 草稿，APPROVED 已审核，POSTED 已月结，VOID 已作废

CREATE TABLE workpay_item (
  id bigint(20) NOT NULL COMMENT '主键',
  `sheet_id` bigint(20) NOT NULL COMMENT '所属工资单',
  `kind` varchar(32) NOT NULL COMMENT '工资来源',
  `source_id` bigint(20) NULL COMMENT '来源工票',
  `active_source_id` bigint(20) NULL COMMENT '未作废的独占计件来源',
  `source_number` varchar(100) NULL COMMENT '已授权的工票号',
  `process_name` varchar(180) NOT NULL COMMENT '工序名称',
  `quantity` decimal(26,8) NOT NULL COMMENT '件数或工时',
  `price` decimal(26,8) NOT NULL COMMENT '核准单价',
  `item_amount` decimal(28,2) NOT NULL COMMENT '计件金额',
  version int NOT NULL DEFAULT 0 COMMENT '并发版本',
  deleted tinyint(1) NOT NULL DEFAULT 0 COMMENT '删除标识',
  create_by bigint(20) NOT NULL DEFAULT 0 COMMENT '创建人',
  create_time datetime NOT NULL COMMENT '创建时间',
  update_by bigint(20) NOT NULL DEFAULT 0 COMMENT '更新人',
  update_time datetime DEFAULT NULL COMMENT '更新时间',
  UNIQUE KEY uk_workpay_source(kind,active_source_id),
  KEY ix_workpay_items(sheet_id,deleted),
  PRIMARY KEY(id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_as_cs COMMENT='生产管理·工票计件与工时';
-- kind 来源 CUT 裁床，DISPATCH 派工，QUALITY 质检，TEMP 临时工序，HOURS 工时

CREATE TABLE workpay_event (
  id bigint(20) NOT NULL COMMENT '主键',
  `sheet_id` bigint(20) NOT NULL COMMENT '所属工资单',
  `sheet_version` int NOT NULL COMMENT '变更后工资单版本',
  `action` varchar(32) NOT NULL COMMENT '工资动作',
  `item_id` bigint(20) NULL COMMENT '目标工票',
  `previous_price` decimal(26,8) NULL COMMENT '调价前原价',
  `price` decimal(26,8) NULL COMMENT '核准单价',
  `amount` decimal(28,2) NULL COMMENT '应结金额',
  `reason` varchar(300) NULL COMMENT '调价说明',
  version int NOT NULL DEFAULT 0 COMMENT '并发版本',
  deleted tinyint(1) NOT NULL DEFAULT 0 COMMENT '删除标识',
  create_by bigint(20) NOT NULL DEFAULT 0 COMMENT '创建人',
  create_time datetime NOT NULL COMMENT '创建时间',
  update_by bigint(20) NOT NULL DEFAULT 0 COMMENT '更新人',
  update_time datetime DEFAULT NULL COMMENT '更新时间',
  UNIQUE KEY uk_workpay_event(sheet_id,sheet_version),
  PRIMARY KEY(id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_as_cs COMMENT='生产管理·调价与月结冲销流水';
-- action 动作 ADD 新建，UPDATE 修改，ADJUST 调价，APPROVE 审核，REVOKE 撤审，POST 月结，REVERSE 冲销月结，VOID 作废
