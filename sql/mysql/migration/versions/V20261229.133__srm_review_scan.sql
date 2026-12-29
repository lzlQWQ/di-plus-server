-- 依赖 .121。评估补扫的组合级结果，不保存堆栈、人员姓名、消息正文或原档案。
-- 在已有供货组合的主键上逐一登记，未补扫的组合不预填。只执行一次。
CREATE TABLE partner_srm_review_scan (
    relation_id BIGINT UNSIGNED NOT NULL COMMENT '供货组合主键',
    failed TINYINT UNSIGNED NOT NULL COMMENT '本次补扫是否失败',
    attempt_time DATETIME(6) NOT NULL COMMENT '补扫发起时间',
    create_by BIGINT(20) NOT NULL DEFAULT 0 COMMENT '创建人',
    create_time DATETIME NOT NULL COMMENT '创建时间',
    update_by BIGINT(20) NOT NULL DEFAULT 0 COMMENT '更新人',
    update_time DATETIME DEFAULT NULL COMMENT '更新时间',
    PRIMARY KEY (relation_id),
    KEY idx_srm_scan_failure (failed, relation_id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_as_cs COMMENT='往来单位供应商管理：每个供货组合最近一次评估补扫结果';
-- failed：0 成功，1 失败。提醒投递失败另由 partner_srm_review.notice_failed 记录。
