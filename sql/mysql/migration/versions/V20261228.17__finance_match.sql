-- 异常费用挂账与预收核销均挂在已过账单据下，不重复生成入账流水。
CREATE TABLE `finance_match` (
    `id` bigint(20) unsigned NOT NULL COMMENT '主键',
    `source_id` bigint(20) unsigned NOT NULL COMMENT '预收款或应付异常费用单',
    `target_id` bigint(20) unsigned NOT NULL COMMENT '被匹配的期初或调账单',
    `amount` decimal(17,2) unsigned NOT NULL COMMENT '原币匹配金额',
    `remark` varchar(500) DEFAULT NULL COMMENT '核销备注',
    `status` varchar(16) NOT NULL COMMENT '核销状态',
    `version` int unsigned NOT NULL DEFAULT 0 COMMENT '乐观锁版本',
    `create_by` bigint(20) unsigned NOT NULL DEFAULT 0 COMMENT '创建人',
    `create_time` datetime NOT NULL COMMENT '创建时间',
    `update_by` bigint(20) unsigned NOT NULL DEFAULT 0 COMMENT '更新人',
    `update_time` datetime DEFAULT NULL COMMENT '更新时间',
    PRIMARY KEY (`id`),
    KEY idx_finance_match_source (source_id,status),
    KEY idx_finance_match_target (target_id,status)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_as_cs COMMENT='财务往来·异常费用挂账与预收核销';
-- status：DRAFT 草稿预占、CONFIRMED 确认生效、WITHDRAWN 撤回释放、VOID 作废释放。
