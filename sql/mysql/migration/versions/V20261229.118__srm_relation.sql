-- 适用 .117 已完成的独立公司库。仅新增表，不授予角色权限，无自动投产开关。
-- 执行一次。中断须对照备份及已创建对象，禁止重放已建表。验证同档主项唯一、重复申请和审批版本唯一。
CREATE TABLE `partner_srm_relation` (
  `id` bigint(20) unsigned NOT NULL COMMENT '主键',
  `archive_id` bigint(20) unsigned NOT NULL COMMENT '往来单位',
  `category_id` bigint(20) unsigned NOT NULL COMMENT '供货分类',
  `primary_flag` tinyint unsigned NOT NULL COMMENT '主要分类',
  `cooperation_state` varchar(24) NOT NULL COMMENT '合作状态',
  `owner_id` bigint(20) unsigned NOT NULL COMMENT '维护人',
  `enabled` tinyint unsigned NOT NULL COMMENT '有效关联',
  `formal_round` int unsigned NOT NULL COMMENT '正式合作起次',
  `formal_time` datetime(6) DEFAULT NULL COMMENT '本次正式合作起始',
  `state_time` datetime(6) DEFAULT NULL COMMENT '本状态生效时间',
  `removed_time` datetime(6) DEFAULT NULL COMMENT '解除时间',
  `version` int unsigned NOT NULL DEFAULT 0 COMMENT '并发版本号',
  `primary_archive` bigint(20) unsigned GENERATED ALWAYS AS (IF(enabled = 1 AND primary_flag = 1, archive_id, NULL)) STORED COMMENT '有效主要分类的档案唯一占位',
  `create_by` bigint(20) NOT NULL DEFAULT 0 COMMENT '创建人',
  `create_time` datetime NOT NULL COMMENT '创建时间',
  `update_by` bigint(20) NOT NULL DEFAULT 0 COMMENT '更新人',
  `update_time` datetime DEFAULT NULL COMMENT '更新时间',
  PRIMARY KEY (`id`),
  UNIQUE KEY uk_archive_category (archive_id, category_id),
  UNIQUE KEY uk_primary (primary_archive),
  KEY idx_category (category_id, enabled, cooperation_state),
  KEY idx_owner (owner_id, enabled)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_as_cs COMMENT='往来单位·供货组合';
-- cooperation_state: OBSERVING 待考察，SAMPLING 打样中，TRIAL 试单中，FORMAL 正式，LIMITED 限制，PAUSED 暂停，ELIMINATED 淘汰。

CREATE TABLE `partner_srm_relation_change` (
  `id` bigint(20) unsigned NOT NULL COMMENT '主键',
  `archive_id` bigint(20) unsigned NOT NULL COMMENT '往来单位',
  `department_id` bigint(20) unsigned NOT NULL COMMENT '发起部门',
  `relation_id` bigint(20) unsigned DEFAULT NULL COMMENT '供货组合',
  `category_ids` json NOT NULL COMMENT '申请分类',
  `category_path` text NOT NULL COMMENT '供货路径',
  `action` varchar(24) NOT NULL COMMENT '变更类型',
  `status` varchar(24) NOT NULL COMMENT '申请状态',
  `previous_state` varchar(24) DEFAULT NULL COMMENT '原合作状态',
  `target_state` varchar(24) DEFAULT NULL COMMENT '申请状态值',
  `previous_owner_id` bigint(20) unsigned DEFAULT NULL COMMENT '原维护人',
  `target_owner_id` bigint(20) unsigned DEFAULT NULL COMMENT '新维护人',
  `replacement_id` bigint(20) unsigned DEFAULT NULL COMMENT '替代主要组合',
  `replacement_path` varchar(300) DEFAULT NULL COMMENT '替代分类路径',
  `reason` varchar(500) NOT NULL COMMENT '申请原因',
  `attachment_id` bigint(20) unsigned DEFAULT NULL COMMENT '申请附件',
  `opinion` varchar(500) DEFAULT NULL COMMENT '审批意见',
  `approver_id` bigint(20) unsigned DEFAULT NULL COMMENT '当前审批人',
  `impact` varchar(500) NOT NULL COMMENT '关联业务影响',
  `relation_version` int unsigned DEFAULT NULL COMMENT '申请时的组合版本',
  `route` json DEFAULT NULL COMMENT '审批节点人员',
  `stage` int unsigned NOT NULL COMMENT '当前节点序号',
  `primary_id` bigint(20) unsigned DEFAULT NULL COMMENT '申请时的主要组合',
  `primary_version` int unsigned DEFAULT NULL COMMENT '当前主要组合版本',
  `number` varchar(18) NOT NULL COMMENT '申请单号',
  `version` int unsigned NOT NULL DEFAULT 0 COMMENT '并发版本号',
  `pending_key` bigint(20) unsigned GENERATED ALWAYS AS (IF(status = 'PENDING', COALESCE(relation_id, archive_id), NULL)) STORED COMMENT '在审组合或追加申请的唯一占位',
  `create_by` bigint(20) NOT NULL DEFAULT 0 COMMENT '创建人',
  `create_time` datetime NOT NULL COMMENT '创建时间',
  `update_by` bigint(20) NOT NULL DEFAULT 0 COMMENT '更新人',
  `update_time` datetime DEFAULT NULL COMMENT '更新时间',
  PRIMARY KEY (`id`),
  UNIQUE KEY uk_pending (action, pending_key),
  UNIQUE KEY uk_number (number),
  KEY idx_assigned (approver_id, status),
  KEY idx_relation (relation_id, status),
  KEY idx_department (department_id, create_by)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_as_cs COMMENT='往来单位·供货组合变更及状态历史';
-- action: ADD 追加，PRIMARY 切主，REMOVE 解除，RESTORE 恢复，STATE 状态变更，TRANSFER 交接。
-- previous_state、target_state 同供货组合 cooperation_state。status: PENDING 在审，APPROVED 通过，REJECTED 驳回，RETURNED 退回，WITHDRAWN 撤回。

CREATE TABLE `partner_srm_relation_decision` (
  `id` bigint(20) unsigned NOT NULL COMMENT '主键',
  `change_id` bigint(20) unsigned NOT NULL COMMENT '变更单',
  `stage` int unsigned NOT NULL COMMENT '当前节点序号',
  `decision` varchar(24) NOT NULL COMMENT '审批结果',
  `opinion` varchar(500) DEFAULT NULL COMMENT '审批意见',
  `create_by` bigint(20) NOT NULL DEFAULT 0 COMMENT '创建人',
  `create_time` datetime NOT NULL COMMENT '创建时间',
  `update_by` bigint(20) NOT NULL DEFAULT 0 COMMENT '更新人',
  `update_time` datetime DEFAULT NULL COMMENT '更新时间',
  PRIMARY KEY (`id`),
  UNIQUE KEY uk_change_stage (change_id, stage)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_as_cs COMMENT='往来单位·供货组合审批节点意见';
-- decision: APPROVED 通过，REJECTED 驳回，RETURNED 退回，WITHDRAWN 撤回。
