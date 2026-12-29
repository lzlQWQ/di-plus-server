-- 仅用于一次性空库 srm_review_it。评估及完成凭据表由正式增量创建。
-- 其余表仅保留本场景所用来源列，员工 3 为当前维护人，6 为引入人。
CREATE TABLE `user` (id BIGINT UNSIGNED PRIMARY KEY, deleted BOOLEAN, disabled_flag BOOLEAN)
    ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_as_cs COMMENT='评估测试员工';
CREATE TABLE partner_archive (id BIGINT UNSIGNED PRIMARY KEY, archive_type INT UNSIGNED,
    name VARCHAR(64), status INT UNSIGNED, deleted BOOLEAN)
    ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_as_cs COMMENT='评估测试供方';
CREATE TABLE partner_srm_profile (archive_id BIGINT UNSIGNED PRIMARY KEY, introducer_id BIGINT UNSIGNED)
    ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_as_cs COMMENT='评估测试引入人';
CREATE TABLE partner_srm_category (id BIGINT UNSIGNED PRIMARY KEY, main_name VARCHAR(32),
    first_name VARCHAR(32), name VARCHAR(32), enabled BOOLEAN)
    ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_as_cs COMMENT='评估测试供货分类';
CREATE TABLE partner_srm_relation (id BIGINT UNSIGNED PRIMARY KEY, archive_id BIGINT UNSIGNED,
    category_id BIGINT UNSIGNED, formal_round INT UNSIGNED, formal_time DATETIME, cooperation_state VARCHAR(32),
    owner_id BIGINT UNSIGNED, enabled BOOLEAN)
    ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_as_cs COMMENT='评估测试供货组合';
CREATE TABLE partner_srm_score (relation_id BIGINT UNSIGNED PRIMARY KEY, dev_manual BOOLEAN,
    supply_manual BOOLEAN, dev_version INT UNSIGNED, supply_version INT UNSIGNED,
    dev_score DECIMAL(4,1), supply_score DECIMAL(4,1))
    ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_as_cs COMMENT='评估测试人工评分';
CREATE TABLE partner_srm_score_application (relation_id BIGINT UNSIGNED, center VARCHAR(16),
    status VARCHAR(16), PRIMARY KEY (relation_id, center))
    ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_as_cs COMMENT='评估测试在审申请';
INSERT INTO `user` VALUES (3,0,0),(6,0,0);
INSERT INTO partner_archive VALUES (2,1,'跨期模拟供方',1,0);
INSERT INTO partner_srm_profile VALUES (2,6);
INSERT INTO partner_srm_category VALUES (1,'面料','针织','棉布',1);
INSERT INTO partner_srm_relation VALUES (7,2,1,1,'2026-06-30 12:00:00','FORMAL',3,1);
INSERT INTO partner_srm_score VALUES (7,1,1,2,3,8.0,7.9);
