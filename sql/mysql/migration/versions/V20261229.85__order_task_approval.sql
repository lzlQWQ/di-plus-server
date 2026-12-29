-- 前置检查 trade_order_task、trade_order 存在且未执行本版。备份后按顺序执行一次。
-- 旧任务默认无关联仓库。DDL 分段提交，中断时检查已创建的对象，仅补缺失部分。
CREATE TABLE trade_order_approval (
    id bigint(20) unsigned NOT NULL COMMENT '审批事件主键',
    order_id bigint(20) unsigned NOT NULL COMMENT '原单主键',
    order_version int unsigned NOT NULL COMMENT '动作完成后的原单版本',
    revision int unsigned NOT NULL COMMENT '原单审批事件序号',
    action varchar(16) NOT NULL COMMENT '审批动作',
    opinion varchar(500) DEFAULT NULL COMMENT '审批意见',
    copy_user_id bigint(20) unsigned DEFAULT NULL COMMENT '抄送人员',
    create_by bigint(20) NOT NULL DEFAULT 0 COMMENT '创建人',
    create_time datetime NOT NULL COMMENT '创建时间',
    update_by bigint(20) NOT NULL DEFAULT 0 COMMENT '更新人',
    update_time datetime DEFAULT NULL COMMENT '更新时间',
    PRIMARY KEY (id),
    UNIQUE KEY uk_approval_order_revision (order_id, revision),
    UNIQUE KEY uk_approval_copy (copy_user_id, order_id, order_version)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_as_cs COMMENT='订单任务与审批待办的原单审批事件';
-- action 为 APPROVE 同意、REJECT 驳回、RESTART 重启、RETRY 重试成功、FAILED 写回失败、COPY 抄送。

ALTER TABLE trade_order_task
    ADD COLUMN warehouse_id bigint(20) unsigned DEFAULT NULL COMMENT '任务默认办理仓库' AFTER production_no;
