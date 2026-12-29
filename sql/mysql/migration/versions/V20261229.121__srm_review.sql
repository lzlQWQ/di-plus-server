-- 供应商管理。依赖 .116 至 .120，按公司独立数据库隔离。执行前备份，首次升级执行一次。
CREATE TABLE partner_srm_review (
    id BIGINT UNSIGNED NOT NULL COMMENT '任务主键',
    relation_id BIGINT UNSIGNED NOT NULL COMMENT '供货组合',
    archive_id BIGINT UNSIGNED NOT NULL COMMENT '往来单位',
    archive_type INT UNSIGNED NOT NULL COMMENT '档案身份',
    archive_name VARCHAR(512) NOT NULL COMMENT '建单时供方名称',
    category_path VARCHAR(255) NOT NULL COMMENT '建单时分类路径',
    formal_round INT UNSIGNED NOT NULL COMMENT '正式合作起次',
    kind VARCHAR(16) NOT NULL COMMENT '任务类型',
    center VARCHAR(16) NOT NULL COMMENT '评分中心',
    period_start DATE NOT NULL COMMENT '评估期起日',
    due_date DATE NULL COMMENT '本期截止日期',
    status VARCHAR(16) NOT NULL COMMENT '任务状态',
    owner_id BIGINT UNSIGNED NULL COMMENT '维护人',
    receiver_id BIGINT UNSIGNED NULL COMMENT '提醒接收人',
    score_version INT UNSIGNED NULL COMMENT '建单时本中心评分版本',
    notice_stage TINYINT UNSIGNED NOT NULL DEFAULT 0 COMMENT '当前接收人已送达阶段',
    notice_failed TINYINT UNSIGNED NOT NULL DEFAULT 0 COMMENT '站内信发送失败',
    version INT UNSIGNED NOT NULL DEFAULT 0 COMMENT '任务版本',
    create_by bigint(20) NOT NULL DEFAULT 0 COMMENT '创建人',
    create_time DATETIME NOT NULL COMMENT '创建时间',
    update_by bigint(20) NOT NULL DEFAULT 0 COMMENT '更新人',
    update_time DATETIME DEFAULT NULL COMMENT '更新时间',
    PRIMARY KEY (id),
    UNIQUE KEY uk_review_period (relation_id, formal_round, period_start, center),
    KEY idx_review_open (relation_id, status, center),
    KEY idx_review_owner (owner_id, status, create_time),
    KEY idx_review_receiver (receiver_id, status, create_time),
    KEY idx_review_center (center, status, create_time)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_as_cs COMMENT='往来单位供应商管理：双中心评估与站内提醒待办';
-- archive_type: 1 供应商、2 加工厂。kind: FIRST 首评、PERIOD 周期复评。center: DEV 开发、SUPPLY 供应链。
-- status: PENDING 待评、APPROVED 评分批准、KEPT 保持原分、FROZEN 冻结、CANCELLED 终止。
-- notice_stage: 0 未发、1 已提醒、2 已提醒逾期。notice_failed: 0 正常、1 发送失败。

CREATE TABLE partner_srm_review_result (
    id BIGINT UNSIGNED NOT NULL COMMENT '完成记录主键',
    review_id BIGINT UNSIGNED NOT NULL COMMENT '中心任务',
    application_id BIGINT UNSIGNED NULL COMMENT '生效的评分申请',
    score_version INT UNSIGNED NOT NULL COMMENT '生效的本中心评分版本',
    reason VARCHAR(500) NULL COMMENT '保持依据',
    completed_time DATETIME NOT NULL COMMENT '完成时间',
    completed_by BIGINT UNSIGNED NULL COMMENT '本次确认人',
    create_by bigint(20) NOT NULL DEFAULT 0 COMMENT '创建人',
    create_time DATETIME NOT NULL COMMENT '创建时间',
    update_by bigint(20) NOT NULL DEFAULT 0 COMMENT '更新人',
    update_time DATETIME DEFAULT NULL COMMENT '更新时间',
    PRIMARY KEY (id),
    UNIQUE KEY uk_review_result_task (review_id),
    UNIQUE KEY uk_review_result_application (application_id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_as_cs COMMENT='往来单位供应商管理：中心评估完成凭据';
