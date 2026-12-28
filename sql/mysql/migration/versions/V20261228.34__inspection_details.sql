-- 面料逐卷记录、面辅料缺陷及辅料抽检。不变更历史检验、额度和库存。
-- 依赖 V20261228.20；先备份，确认表和新列不存在。中途失败先核实 DDL，恢复副本，禁止重放。
ALTER TABLE supply_record
    ADD COLUMN sampling_level varchar(3) NULL COMMENT '抽样水平' AFTER sample_quantity,
    ADD COLUMN quality_level varchar(4) NULL COMMENT '接收质量限' AFTER sampling_level,
    ADD COLUMN aql_sample int unsigned NULL COMMENT '抽检样本量' AFTER quality_level,
    ADD COLUMN aql_ac int unsigned NULL COMMENT '接收数上限' AFTER aql_sample,
    ADD COLUMN aql_re int unsigned NULL COMMENT '拒收数下限' AFTER aql_ac,
    ADD CONSTRAINT chk_supply_aql_state CHECK (
        (sampling_level IS NULL AND quality_level IS NULL AND aql_sample IS NULL AND aql_ac IS NULL AND aql_re IS NULL)
        OR (kind='AccessoryQuality' AND inspection_type IS NOT NULL AND inspection_type='SAMPLE'
            AND sampling_level IS NOT NULL AND quality_level IS NOT NULL AND aql_sample IS NOT NULL
            AND aql_ac IS NOT NULL AND aql_re IS NOT NULL AND aql_re=aql_ac+1 AND aql_re<=aql_sample)
    );

CREATE TABLE supply_inspection_detail (
    id bigint(20) unsigned NOT NULL COMMENT '主键',
    inspection_id bigint(20) unsigned NOT NULL COMMENT '检验单主键',
    rolls json NOT NULL COMMENT '逐卷实测明细',
    flaws json NOT NULL COMMENT '缺陷明细及本单图片引用',
    version int unsigned NOT NULL DEFAULT 0 COMMENT '版本号',
    deleted tinyint unsigned NOT NULL DEFAULT 0 COMMENT '删除标记',
    create_by bigint(20) NOT NULL DEFAULT 0 COMMENT '创建人',
    create_time datetime NOT NULL COMMENT '创建时间',
    update_by bigint(20) NOT NULL DEFAULT 0 COMMENT '更新人',
    update_time datetime DEFAULT NULL COMMENT '更新时间',
    PRIMARY KEY (id),
    UNIQUE KEY uk_supply_detail_inspection (inspection_id),
    CONSTRAINT chk_supply_inspection_details CHECK (JSON_TYPE(rolls)='ARRAY' AND JSON_LENGTH(rolls)<=200
        AND JSON_TYPE(flaws)='ARRAY' AND JSON_LENGTH(flaws)<=200)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_as_cs COMMENT='供应链检验单逐卷及缺陷明细';
-- deleted 为 0 正常、1 删除。主单作废或冲销后仍保留原明细。

CREATE TABLE supply_aql_band (
    id bigint(20) unsigned NOT NULL COMMENT '主键',
    sampling_level varchar(3) NOT NULL COMMENT '抽样水平',
    first_qty int unsigned NOT NULL COMMENT '批量起点',
    last_qty int unsigned NOT NULL COMMENT '批量终点',
    sample_code varchar(2) NOT NULL COMMENT '样本量字码',
    create_by bigint(20) NOT NULL DEFAULT 0 COMMENT '创建人',
    create_time datetime NOT NULL COMMENT '创建时间',
    update_by bigint(20) NOT NULL DEFAULT 0 COMMENT '更新人',
    update_time datetime DEFAULT NULL COMMENT '更新时间',
    PRIMARY KEY (id),
    UNIQUE KEY uk_supply_aql_size (sampling_level,first_qty),
    CONSTRAINT chk_supply_aql_range CHECK (first_qty>0 AND last_qty>=first_qty)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_as_cs COMMENT='供应链辅料抽检批量区间配置';
-- sampling_level 为 I、II、III，批量上下限均含端点。历史末档起点与上档重复，末档从 500001 起。

CREATE TABLE supply_aql_rule (
    id bigint(20) unsigned NOT NULL COMMENT '主键',
    sample_code varchar(2) NOT NULL COMMENT '样本量字码',
    quality_level varchar(4) NOT NULL COMMENT '接收质量限',
    sample_qty int unsigned NOT NULL COMMENT '抽检样本量',
    accept_limit int unsigned NOT NULL COMMENT '接收数上限',
    reject_limit int unsigned NOT NULL COMMENT '拒收数下限',
    create_by bigint(20) NOT NULL DEFAULT 0 COMMENT '创建人',
    create_time datetime NOT NULL COMMENT '创建时间',
    update_by bigint(20) NOT NULL DEFAULT 0 COMMENT '更新人',
    update_time datetime DEFAULT NULL COMMENT '更新时间',
    PRIMARY KEY (id),
    UNIQUE KEY uk_supply_aql_level (sample_code,quality_level),
    CONSTRAINT chk_supply_aql_limits CHECK (reject_limit=accept_limit+1 AND reject_limit<=sample_qty)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_as_cs COMMENT='供应链辅料抽检接收与拒收配置';
-- quality_level 初始值为 1.0、1.5、2.5、4.0、6.5、10。配置来源为旧版 ba_aql 和 ba_aql_level。
-- 规则表只存配置，无前端编辑入口，不关联任何用户、角色或业务数据。
START TRANSACTION;
SET @supply_aql_band_id = (SELECT COALESCE(MAX(id), 0) FROM supply_aql_band);
SET @supply_aql_band_id = @supply_aql_band_id + 1;
INSERT INTO supply_aql_band (id,sampling_level,first_qty,last_qty,sample_code,create_time) VALUES (@supply_aql_band_id,'I',2,8,'A',CURRENT_TIMESTAMP);
SET @supply_aql_band_id = @supply_aql_band_id + 1;
INSERT INTO supply_aql_band (id,sampling_level,first_qty,last_qty,sample_code,create_time) VALUES (@supply_aql_band_id,'II',2,8,'A',CURRENT_TIMESTAMP);
SET @supply_aql_band_id = @supply_aql_band_id + 1;
INSERT INTO supply_aql_band (id,sampling_level,first_qty,last_qty,sample_code,create_time) VALUES (@supply_aql_band_id,'III',2,8,'B',CURRENT_TIMESTAMP);
SET @supply_aql_band_id = @supply_aql_band_id + 1;
INSERT INTO supply_aql_band (id,sampling_level,first_qty,last_qty,sample_code,create_time) VALUES (@supply_aql_band_id,'I',9,15,'A',CURRENT_TIMESTAMP);
SET @supply_aql_band_id = @supply_aql_band_id + 1;
INSERT INTO supply_aql_band (id,sampling_level,first_qty,last_qty,sample_code,create_time) VALUES (@supply_aql_band_id,'II',9,15,'B',CURRENT_TIMESTAMP);
SET @supply_aql_band_id = @supply_aql_band_id + 1;
INSERT INTO supply_aql_band (id,sampling_level,first_qty,last_qty,sample_code,create_time) VALUES (@supply_aql_band_id,'III',9,15,'C',CURRENT_TIMESTAMP);
SET @supply_aql_band_id = @supply_aql_band_id + 1;
INSERT INTO supply_aql_band (id,sampling_level,first_qty,last_qty,sample_code,create_time) VALUES (@supply_aql_band_id,'I',16,25,'B',CURRENT_TIMESTAMP);
SET @supply_aql_band_id = @supply_aql_band_id + 1;
INSERT INTO supply_aql_band (id,sampling_level,first_qty,last_qty,sample_code,create_time) VALUES (@supply_aql_band_id,'II',16,25,'C',CURRENT_TIMESTAMP);
SET @supply_aql_band_id = @supply_aql_band_id + 1;
INSERT INTO supply_aql_band (id,sampling_level,first_qty,last_qty,sample_code,create_time) VALUES (@supply_aql_band_id,'III',16,25,'D',CURRENT_TIMESTAMP);
SET @supply_aql_band_id = @supply_aql_band_id + 1;
INSERT INTO supply_aql_band (id,sampling_level,first_qty,last_qty,sample_code,create_time) VALUES (@supply_aql_band_id,'I',26,50,'C',CURRENT_TIMESTAMP);
SET @supply_aql_band_id = @supply_aql_band_id + 1;
INSERT INTO supply_aql_band (id,sampling_level,first_qty,last_qty,sample_code,create_time) VALUES (@supply_aql_band_id,'II',26,50,'D',CURRENT_TIMESTAMP);
SET @supply_aql_band_id = @supply_aql_band_id + 1;
INSERT INTO supply_aql_band (id,sampling_level,first_qty,last_qty,sample_code,create_time) VALUES (@supply_aql_band_id,'III',26,50,'E',CURRENT_TIMESTAMP);
SET @supply_aql_band_id = @supply_aql_band_id + 1;
INSERT INTO supply_aql_band (id,sampling_level,first_qty,last_qty,sample_code,create_time) VALUES (@supply_aql_band_id,'I',51,90,'C',CURRENT_TIMESTAMP);
SET @supply_aql_band_id = @supply_aql_band_id + 1;
INSERT INTO supply_aql_band (id,sampling_level,first_qty,last_qty,sample_code,create_time) VALUES (@supply_aql_band_id,'II',51,90,'E',CURRENT_TIMESTAMP);
SET @supply_aql_band_id = @supply_aql_band_id + 1;
INSERT INTO supply_aql_band (id,sampling_level,first_qty,last_qty,sample_code,create_time) VALUES (@supply_aql_band_id,'III',51,90,'F',CURRENT_TIMESTAMP);
SET @supply_aql_band_id = @supply_aql_band_id + 1;
INSERT INTO supply_aql_band (id,sampling_level,first_qty,last_qty,sample_code,create_time) VALUES (@supply_aql_band_id,'I',91,150,'D',CURRENT_TIMESTAMP);
SET @supply_aql_band_id = @supply_aql_band_id + 1;
INSERT INTO supply_aql_band (id,sampling_level,first_qty,last_qty,sample_code,create_time) VALUES (@supply_aql_band_id,'II',91,150,'F',CURRENT_TIMESTAMP);
SET @supply_aql_band_id = @supply_aql_band_id + 1;
INSERT INTO supply_aql_band (id,sampling_level,first_qty,last_qty,sample_code,create_time) VALUES (@supply_aql_band_id,'III',91,150,'G',CURRENT_TIMESTAMP);
SET @supply_aql_band_id = @supply_aql_band_id + 1;
INSERT INTO supply_aql_band (id,sampling_level,first_qty,last_qty,sample_code,create_time) VALUES (@supply_aql_band_id,'I',151,280,'E',CURRENT_TIMESTAMP);
SET @supply_aql_band_id = @supply_aql_band_id + 1;
INSERT INTO supply_aql_band (id,sampling_level,first_qty,last_qty,sample_code,create_time) VALUES (@supply_aql_band_id,'II',151,280,'G',CURRENT_TIMESTAMP);
SET @supply_aql_band_id = @supply_aql_band_id + 1;
INSERT INTO supply_aql_band (id,sampling_level,first_qty,last_qty,sample_code,create_time) VALUES (@supply_aql_band_id,'III',151,280,'H',CURRENT_TIMESTAMP);
SET @supply_aql_band_id = @supply_aql_band_id + 1;
INSERT INTO supply_aql_band (id,sampling_level,first_qty,last_qty,sample_code,create_time) VALUES (@supply_aql_band_id,'I',281,500,'F',CURRENT_TIMESTAMP);
SET @supply_aql_band_id = @supply_aql_band_id + 1;
INSERT INTO supply_aql_band (id,sampling_level,first_qty,last_qty,sample_code,create_time) VALUES (@supply_aql_band_id,'II',281,500,'H',CURRENT_TIMESTAMP);
SET @supply_aql_band_id = @supply_aql_band_id + 1;
INSERT INTO supply_aql_band (id,sampling_level,first_qty,last_qty,sample_code,create_time) VALUES (@supply_aql_band_id,'III',281,500,'J',CURRENT_TIMESTAMP);
SET @supply_aql_band_id = @supply_aql_band_id + 1;
INSERT INTO supply_aql_band (id,sampling_level,first_qty,last_qty,sample_code,create_time) VALUES (@supply_aql_band_id,'I',501,1200,'G',CURRENT_TIMESTAMP);
SET @supply_aql_band_id = @supply_aql_band_id + 1;
INSERT INTO supply_aql_band (id,sampling_level,first_qty,last_qty,sample_code,create_time) VALUES (@supply_aql_band_id,'II',501,1200,'J',CURRENT_TIMESTAMP);
SET @supply_aql_band_id = @supply_aql_band_id + 1;
INSERT INTO supply_aql_band (id,sampling_level,first_qty,last_qty,sample_code,create_time) VALUES (@supply_aql_band_id,'III',501,1200,'K',CURRENT_TIMESTAMP);
SET @supply_aql_band_id = @supply_aql_band_id + 1;
INSERT INTO supply_aql_band (id,sampling_level,first_qty,last_qty,sample_code,create_time) VALUES (@supply_aql_band_id,'I',1201,3200,'H',CURRENT_TIMESTAMP);
SET @supply_aql_band_id = @supply_aql_band_id + 1;
INSERT INTO supply_aql_band (id,sampling_level,first_qty,last_qty,sample_code,create_time) VALUES (@supply_aql_band_id,'II',1201,3200,'K',CURRENT_TIMESTAMP);
SET @supply_aql_band_id = @supply_aql_band_id + 1;
INSERT INTO supply_aql_band (id,sampling_level,first_qty,last_qty,sample_code,create_time) VALUES (@supply_aql_band_id,'III',1201,3200,'L',CURRENT_TIMESTAMP);
SET @supply_aql_band_id = @supply_aql_band_id + 1;
INSERT INTO supply_aql_band (id,sampling_level,first_qty,last_qty,sample_code,create_time) VALUES (@supply_aql_band_id,'I',3201,10000,'J',CURRENT_TIMESTAMP);
SET @supply_aql_band_id = @supply_aql_band_id + 1;
INSERT INTO supply_aql_band (id,sampling_level,first_qty,last_qty,sample_code,create_time) VALUES (@supply_aql_band_id,'II',3201,10000,'L',CURRENT_TIMESTAMP);
SET @supply_aql_band_id = @supply_aql_band_id + 1;
INSERT INTO supply_aql_band (id,sampling_level,first_qty,last_qty,sample_code,create_time) VALUES (@supply_aql_band_id,'III',3201,10000,'M',CURRENT_TIMESTAMP);
SET @supply_aql_band_id = @supply_aql_band_id + 1;
INSERT INTO supply_aql_band (id,sampling_level,first_qty,last_qty,sample_code,create_time) VALUES (@supply_aql_band_id,'I',10001,35000,'K',CURRENT_TIMESTAMP);
SET @supply_aql_band_id = @supply_aql_band_id + 1;
INSERT INTO supply_aql_band (id,sampling_level,first_qty,last_qty,sample_code,create_time) VALUES (@supply_aql_band_id,'II',10001,35000,'M',CURRENT_TIMESTAMP);
SET @supply_aql_band_id = @supply_aql_band_id + 1;
INSERT INTO supply_aql_band (id,sampling_level,first_qty,last_qty,sample_code,create_time) VALUES (@supply_aql_band_id,'III',10001,35000,'N',CURRENT_TIMESTAMP);
SET @supply_aql_band_id = @supply_aql_band_id + 1;
INSERT INTO supply_aql_band (id,sampling_level,first_qty,last_qty,sample_code,create_time) VALUES (@supply_aql_band_id,'I',35001,150000,'L',CURRENT_TIMESTAMP);
SET @supply_aql_band_id = @supply_aql_band_id + 1;
INSERT INTO supply_aql_band (id,sampling_level,first_qty,last_qty,sample_code,create_time) VALUES (@supply_aql_band_id,'II',35001,150000,'N',CURRENT_TIMESTAMP);
SET @supply_aql_band_id = @supply_aql_band_id + 1;
INSERT INTO supply_aql_band (id,sampling_level,first_qty,last_qty,sample_code,create_time) VALUES (@supply_aql_band_id,'III',35001,150000,'P',CURRENT_TIMESTAMP);
SET @supply_aql_band_id = @supply_aql_band_id + 1;
INSERT INTO supply_aql_band (id,sampling_level,first_qty,last_qty,sample_code,create_time) VALUES (@supply_aql_band_id,'I',150001,500000,'M',CURRENT_TIMESTAMP);
SET @supply_aql_band_id = @supply_aql_band_id + 1;
INSERT INTO supply_aql_band (id,sampling_level,first_qty,last_qty,sample_code,create_time) VALUES (@supply_aql_band_id,'II',150001,500000,'P',CURRENT_TIMESTAMP);
SET @supply_aql_band_id = @supply_aql_band_id + 1;
INSERT INTO supply_aql_band (id,sampling_level,first_qty,last_qty,sample_code,create_time) VALUES (@supply_aql_band_id,'III',150001,500000,'Q',CURRENT_TIMESTAMP);
SET @supply_aql_band_id = @supply_aql_band_id + 1;
INSERT INTO supply_aql_band (id,sampling_level,first_qty,last_qty,sample_code,create_time) VALUES (@supply_aql_band_id,'I',500001,99999999,'N',CURRENT_TIMESTAMP);
SET @supply_aql_band_id = @supply_aql_band_id + 1;
INSERT INTO supply_aql_band (id,sampling_level,first_qty,last_qty,sample_code,create_time) VALUES (@supply_aql_band_id,'II',500001,99999999,'Q',CURRENT_TIMESTAMP);
SET @supply_aql_band_id = @supply_aql_band_id + 1;
INSERT INTO supply_aql_band (id,sampling_level,first_qty,last_qty,sample_code,create_time) VALUES (@supply_aql_band_id,'III',500001,99999999,'R',CURRENT_TIMESTAMP);
SET @supply_aql_rule_id = (SELECT COALESCE(MAX(id), 0) FROM supply_aql_rule);
SET @supply_aql_rule_id = @supply_aql_rule_id + 1;
INSERT INTO supply_aql_rule (id,sample_code,quality_level,sample_qty,accept_limit,reject_limit,create_time) VALUES (@supply_aql_rule_id,'A','1.0',2,0,1,CURRENT_TIMESTAMP);
SET @supply_aql_rule_id = @supply_aql_rule_id + 1;
INSERT INTO supply_aql_rule (id,sample_code,quality_level,sample_qty,accept_limit,reject_limit,create_time) VALUES (@supply_aql_rule_id,'A','1.5',2,0,1,CURRENT_TIMESTAMP);
SET @supply_aql_rule_id = @supply_aql_rule_id + 1;
INSERT INTO supply_aql_rule (id,sample_code,quality_level,sample_qty,accept_limit,reject_limit,create_time) VALUES (@supply_aql_rule_id,'A','2.5',2,0,1,CURRENT_TIMESTAMP);
SET @supply_aql_rule_id = @supply_aql_rule_id + 1;
INSERT INTO supply_aql_rule (id,sample_code,quality_level,sample_qty,accept_limit,reject_limit,create_time) VALUES (@supply_aql_rule_id,'A','4.0',2,0,1,CURRENT_TIMESTAMP);
SET @supply_aql_rule_id = @supply_aql_rule_id + 1;
INSERT INTO supply_aql_rule (id,sample_code,quality_level,sample_qty,accept_limit,reject_limit,create_time) VALUES (@supply_aql_rule_id,'A','6.5',2,0,1,CURRENT_TIMESTAMP);
SET @supply_aql_rule_id = @supply_aql_rule_id + 1;
INSERT INTO supply_aql_rule (id,sample_code,quality_level,sample_qty,accept_limit,reject_limit,create_time) VALUES (@supply_aql_rule_id,'A','10',2,0,1,CURRENT_TIMESTAMP);
SET @supply_aql_rule_id = @supply_aql_rule_id + 1;
INSERT INTO supply_aql_rule (id,sample_code,quality_level,sample_qty,accept_limit,reject_limit,create_time) VALUES (@supply_aql_rule_id,'B','1.0',3,0,1,CURRENT_TIMESTAMP);
SET @supply_aql_rule_id = @supply_aql_rule_id + 1;
INSERT INTO supply_aql_rule (id,sample_code,quality_level,sample_qty,accept_limit,reject_limit,create_time) VALUES (@supply_aql_rule_id,'B','1.5',3,0,1,CURRENT_TIMESTAMP);
SET @supply_aql_rule_id = @supply_aql_rule_id + 1;
INSERT INTO supply_aql_rule (id,sample_code,quality_level,sample_qty,accept_limit,reject_limit,create_time) VALUES (@supply_aql_rule_id,'B','2.5',3,0,1,CURRENT_TIMESTAMP);
SET @supply_aql_rule_id = @supply_aql_rule_id + 1;
INSERT INTO supply_aql_rule (id,sample_code,quality_level,sample_qty,accept_limit,reject_limit,create_time) VALUES (@supply_aql_rule_id,'B','4.0',3,0,1,CURRENT_TIMESTAMP);
SET @supply_aql_rule_id = @supply_aql_rule_id + 1;
INSERT INTO supply_aql_rule (id,sample_code,quality_level,sample_qty,accept_limit,reject_limit,create_time) VALUES (@supply_aql_rule_id,'B','6.5',3,0,1,CURRENT_TIMESTAMP);
SET @supply_aql_rule_id = @supply_aql_rule_id + 1;
INSERT INTO supply_aql_rule (id,sample_code,quality_level,sample_qty,accept_limit,reject_limit,create_time) VALUES (@supply_aql_rule_id,'B','10',3,0,1,CURRENT_TIMESTAMP);
SET @supply_aql_rule_id = @supply_aql_rule_id + 1;
INSERT INTO supply_aql_rule (id,sample_code,quality_level,sample_qty,accept_limit,reject_limit,create_time) VALUES (@supply_aql_rule_id,'C','1.0',5,0,1,CURRENT_TIMESTAMP);
SET @supply_aql_rule_id = @supply_aql_rule_id + 1;
INSERT INTO supply_aql_rule (id,sample_code,quality_level,sample_qty,accept_limit,reject_limit,create_time) VALUES (@supply_aql_rule_id,'C','1.5',5,0,1,CURRENT_TIMESTAMP);
SET @supply_aql_rule_id = @supply_aql_rule_id + 1;
INSERT INTO supply_aql_rule (id,sample_code,quality_level,sample_qty,accept_limit,reject_limit,create_time) VALUES (@supply_aql_rule_id,'C','2.5',5,0,1,CURRENT_TIMESTAMP);
SET @supply_aql_rule_id = @supply_aql_rule_id + 1;
INSERT INTO supply_aql_rule (id,sample_code,quality_level,sample_qty,accept_limit,reject_limit,create_time) VALUES (@supply_aql_rule_id,'C','4.0',5,0,1,CURRENT_TIMESTAMP);
SET @supply_aql_rule_id = @supply_aql_rule_id + 1;
INSERT INTO supply_aql_rule (id,sample_code,quality_level,sample_qty,accept_limit,reject_limit,create_time) VALUES (@supply_aql_rule_id,'C','6.5',5,0,1,CURRENT_TIMESTAMP);
SET @supply_aql_rule_id = @supply_aql_rule_id + 1;
INSERT INTO supply_aql_rule (id,sample_code,quality_level,sample_qty,accept_limit,reject_limit,create_time) VALUES (@supply_aql_rule_id,'C','10',5,1,2,CURRENT_TIMESTAMP);
SET @supply_aql_rule_id = @supply_aql_rule_id + 1;
INSERT INTO supply_aql_rule (id,sample_code,quality_level,sample_qty,accept_limit,reject_limit,create_time) VALUES (@supply_aql_rule_id,'D','1.0',8,0,1,CURRENT_TIMESTAMP);
SET @supply_aql_rule_id = @supply_aql_rule_id + 1;
INSERT INTO supply_aql_rule (id,sample_code,quality_level,sample_qty,accept_limit,reject_limit,create_time) VALUES (@supply_aql_rule_id,'D','1.5',8,0,1,CURRENT_TIMESTAMP);
SET @supply_aql_rule_id = @supply_aql_rule_id + 1;
INSERT INTO supply_aql_rule (id,sample_code,quality_level,sample_qty,accept_limit,reject_limit,create_time) VALUES (@supply_aql_rule_id,'D','2.5',8,0,1,CURRENT_TIMESTAMP);
SET @supply_aql_rule_id = @supply_aql_rule_id + 1;
INSERT INTO supply_aql_rule (id,sample_code,quality_level,sample_qty,accept_limit,reject_limit,create_time) VALUES (@supply_aql_rule_id,'D','4.0',8,0,1,CURRENT_TIMESTAMP);
SET @supply_aql_rule_id = @supply_aql_rule_id + 1;
INSERT INTO supply_aql_rule (id,sample_code,quality_level,sample_qty,accept_limit,reject_limit,create_time) VALUES (@supply_aql_rule_id,'D','6.5',8,1,2,CURRENT_TIMESTAMP);
SET @supply_aql_rule_id = @supply_aql_rule_id + 1;
INSERT INTO supply_aql_rule (id,sample_code,quality_level,sample_qty,accept_limit,reject_limit,create_time) VALUES (@supply_aql_rule_id,'D','10',5,2,3,CURRENT_TIMESTAMP);
SET @supply_aql_rule_id = @supply_aql_rule_id + 1;
INSERT INTO supply_aql_rule (id,sample_code,quality_level,sample_qty,accept_limit,reject_limit,create_time) VALUES (@supply_aql_rule_id,'E','1.0',13,0,1,CURRENT_TIMESTAMP);
SET @supply_aql_rule_id = @supply_aql_rule_id + 1;
INSERT INTO supply_aql_rule (id,sample_code,quality_level,sample_qty,accept_limit,reject_limit,create_time) VALUES (@supply_aql_rule_id,'E','1.5',13,0,1,CURRENT_TIMESTAMP);
SET @supply_aql_rule_id = @supply_aql_rule_id + 1;
INSERT INTO supply_aql_rule (id,sample_code,quality_level,sample_qty,accept_limit,reject_limit,create_time) VALUES (@supply_aql_rule_id,'E','2.5',13,0,1,CURRENT_TIMESTAMP);
SET @supply_aql_rule_id = @supply_aql_rule_id + 1;
INSERT INTO supply_aql_rule (id,sample_code,quality_level,sample_qty,accept_limit,reject_limit,create_time) VALUES (@supply_aql_rule_id,'E','4.0',13,1,2,CURRENT_TIMESTAMP);
SET @supply_aql_rule_id = @supply_aql_rule_id + 1;
INSERT INTO supply_aql_rule (id,sample_code,quality_level,sample_qty,accept_limit,reject_limit,create_time) VALUES (@supply_aql_rule_id,'E','6.5',13,2,3,CURRENT_TIMESTAMP);
SET @supply_aql_rule_id = @supply_aql_rule_id + 1;
INSERT INTO supply_aql_rule (id,sample_code,quality_level,sample_qty,accept_limit,reject_limit,create_time) VALUES (@supply_aql_rule_id,'E','10',13,3,4,CURRENT_TIMESTAMP);
SET @supply_aql_rule_id = @supply_aql_rule_id + 1;
INSERT INTO supply_aql_rule (id,sample_code,quality_level,sample_qty,accept_limit,reject_limit,create_time) VALUES (@supply_aql_rule_id,'F','1.0',20,0,1,CURRENT_TIMESTAMP);
SET @supply_aql_rule_id = @supply_aql_rule_id + 1;
INSERT INTO supply_aql_rule (id,sample_code,quality_level,sample_qty,accept_limit,reject_limit,create_time) VALUES (@supply_aql_rule_id,'F','1.5',20,0,1,CURRENT_TIMESTAMP);
SET @supply_aql_rule_id = @supply_aql_rule_id + 1;
INSERT INTO supply_aql_rule (id,sample_code,quality_level,sample_qty,accept_limit,reject_limit,create_time) VALUES (@supply_aql_rule_id,'F','2.5',20,1,2,CURRENT_TIMESTAMP);
SET @supply_aql_rule_id = @supply_aql_rule_id + 1;
INSERT INTO supply_aql_rule (id,sample_code,quality_level,sample_qty,accept_limit,reject_limit,create_time) VALUES (@supply_aql_rule_id,'F','4.0',20,2,3,CURRENT_TIMESTAMP);
SET @supply_aql_rule_id = @supply_aql_rule_id + 1;
INSERT INTO supply_aql_rule (id,sample_code,quality_level,sample_qty,accept_limit,reject_limit,create_time) VALUES (@supply_aql_rule_id,'F','6.5',20,3,4,CURRENT_TIMESTAMP);
SET @supply_aql_rule_id = @supply_aql_rule_id + 1;
INSERT INTO supply_aql_rule (id,sample_code,quality_level,sample_qty,accept_limit,reject_limit,create_time) VALUES (@supply_aql_rule_id,'F','10',20,5,6,CURRENT_TIMESTAMP);
SET @supply_aql_rule_id = @supply_aql_rule_id + 1;
INSERT INTO supply_aql_rule (id,sample_code,quality_level,sample_qty,accept_limit,reject_limit,create_time) VALUES (@supply_aql_rule_id,'G','1.0',32,0,1,CURRENT_TIMESTAMP);
SET @supply_aql_rule_id = @supply_aql_rule_id + 1;
INSERT INTO supply_aql_rule (id,sample_code,quality_level,sample_qty,accept_limit,reject_limit,create_time) VALUES (@supply_aql_rule_id,'G','1.5',32,1,2,CURRENT_TIMESTAMP);
SET @supply_aql_rule_id = @supply_aql_rule_id + 1;
INSERT INTO supply_aql_rule (id,sample_code,quality_level,sample_qty,accept_limit,reject_limit,create_time) VALUES (@supply_aql_rule_id,'G','2.5',32,2,3,CURRENT_TIMESTAMP);
SET @supply_aql_rule_id = @supply_aql_rule_id + 1;
INSERT INTO supply_aql_rule (id,sample_code,quality_level,sample_qty,accept_limit,reject_limit,create_time) VALUES (@supply_aql_rule_id,'G','4.0',32,3,4,CURRENT_TIMESTAMP);
SET @supply_aql_rule_id = @supply_aql_rule_id + 1;
INSERT INTO supply_aql_rule (id,sample_code,quality_level,sample_qty,accept_limit,reject_limit,create_time) VALUES (@supply_aql_rule_id,'G','6.5',32,5,6,CURRENT_TIMESTAMP);
SET @supply_aql_rule_id = @supply_aql_rule_id + 1;
INSERT INTO supply_aql_rule (id,sample_code,quality_level,sample_qty,accept_limit,reject_limit,create_time) VALUES (@supply_aql_rule_id,'G','10',32,7,8,CURRENT_TIMESTAMP);
SET @supply_aql_rule_id = @supply_aql_rule_id + 1;
INSERT INTO supply_aql_rule (id,sample_code,quality_level,sample_qty,accept_limit,reject_limit,create_time) VALUES (@supply_aql_rule_id,'H','1.0',50,1,2,CURRENT_TIMESTAMP);
SET @supply_aql_rule_id = @supply_aql_rule_id + 1;
INSERT INTO supply_aql_rule (id,sample_code,quality_level,sample_qty,accept_limit,reject_limit,create_time) VALUES (@supply_aql_rule_id,'H','1.5',50,2,3,CURRENT_TIMESTAMP);
SET @supply_aql_rule_id = @supply_aql_rule_id + 1;
INSERT INTO supply_aql_rule (id,sample_code,quality_level,sample_qty,accept_limit,reject_limit,create_time) VALUES (@supply_aql_rule_id,'H','2.5',50,3,4,CURRENT_TIMESTAMP);
SET @supply_aql_rule_id = @supply_aql_rule_id + 1;
INSERT INTO supply_aql_rule (id,sample_code,quality_level,sample_qty,accept_limit,reject_limit,create_time) VALUES (@supply_aql_rule_id,'H','4.0',50,5,6,CURRENT_TIMESTAMP);
SET @supply_aql_rule_id = @supply_aql_rule_id + 1;
INSERT INTO supply_aql_rule (id,sample_code,quality_level,sample_qty,accept_limit,reject_limit,create_time) VALUES (@supply_aql_rule_id,'H','6.5',50,7,8,CURRENT_TIMESTAMP);
SET @supply_aql_rule_id = @supply_aql_rule_id + 1;
INSERT INTO supply_aql_rule (id,sample_code,quality_level,sample_qty,accept_limit,reject_limit,create_time) VALUES (@supply_aql_rule_id,'H','10',50,10,11,CURRENT_TIMESTAMP);
SET @supply_aql_rule_id = @supply_aql_rule_id + 1;
INSERT INTO supply_aql_rule (id,sample_code,quality_level,sample_qty,accept_limit,reject_limit,create_time) VALUES (@supply_aql_rule_id,'J','1.0',80,2,3,CURRENT_TIMESTAMP);
SET @supply_aql_rule_id = @supply_aql_rule_id + 1;
INSERT INTO supply_aql_rule (id,sample_code,quality_level,sample_qty,accept_limit,reject_limit,create_time) VALUES (@supply_aql_rule_id,'J','1.5',80,3,4,CURRENT_TIMESTAMP);
SET @supply_aql_rule_id = @supply_aql_rule_id + 1;
INSERT INTO supply_aql_rule (id,sample_code,quality_level,sample_qty,accept_limit,reject_limit,create_time) VALUES (@supply_aql_rule_id,'J','2.5',80,5,6,CURRENT_TIMESTAMP);
SET @supply_aql_rule_id = @supply_aql_rule_id + 1;
INSERT INTO supply_aql_rule (id,sample_code,quality_level,sample_qty,accept_limit,reject_limit,create_time) VALUES (@supply_aql_rule_id,'J','4.0',80,7,8,CURRENT_TIMESTAMP);
SET @supply_aql_rule_id = @supply_aql_rule_id + 1;
INSERT INTO supply_aql_rule (id,sample_code,quality_level,sample_qty,accept_limit,reject_limit,create_time) VALUES (@supply_aql_rule_id,'J','6.5',80,10,11,CURRENT_TIMESTAMP);
SET @supply_aql_rule_id = @supply_aql_rule_id + 1;
INSERT INTO supply_aql_rule (id,sample_code,quality_level,sample_qty,accept_limit,reject_limit,create_time) VALUES (@supply_aql_rule_id,'J','10',80,14,15,CURRENT_TIMESTAMP);
SET @supply_aql_rule_id = @supply_aql_rule_id + 1;
INSERT INTO supply_aql_rule (id,sample_code,quality_level,sample_qty,accept_limit,reject_limit,create_time) VALUES (@supply_aql_rule_id,'K','1.0',125,3,4,CURRENT_TIMESTAMP);
SET @supply_aql_rule_id = @supply_aql_rule_id + 1;
INSERT INTO supply_aql_rule (id,sample_code,quality_level,sample_qty,accept_limit,reject_limit,create_time) VALUES (@supply_aql_rule_id,'K','1.5',125,5,6,CURRENT_TIMESTAMP);
SET @supply_aql_rule_id = @supply_aql_rule_id + 1;
INSERT INTO supply_aql_rule (id,sample_code,quality_level,sample_qty,accept_limit,reject_limit,create_time) VALUES (@supply_aql_rule_id,'K','2.5',125,7,8,CURRENT_TIMESTAMP);
SET @supply_aql_rule_id = @supply_aql_rule_id + 1;
INSERT INTO supply_aql_rule (id,sample_code,quality_level,sample_qty,accept_limit,reject_limit,create_time) VALUES (@supply_aql_rule_id,'K','4.0',125,10,11,CURRENT_TIMESTAMP);
SET @supply_aql_rule_id = @supply_aql_rule_id + 1;
INSERT INTO supply_aql_rule (id,sample_code,quality_level,sample_qty,accept_limit,reject_limit,create_time) VALUES (@supply_aql_rule_id,'K','6.5',125,14,15,CURRENT_TIMESTAMP);
SET @supply_aql_rule_id = @supply_aql_rule_id + 1;
INSERT INTO supply_aql_rule (id,sample_code,quality_level,sample_qty,accept_limit,reject_limit,create_time) VALUES (@supply_aql_rule_id,'K','10',125,21,22,CURRENT_TIMESTAMP);
SET @supply_aql_rule_id = @supply_aql_rule_id + 1;
INSERT INTO supply_aql_rule (id,sample_code,quality_level,sample_qty,accept_limit,reject_limit,create_time) VALUES (@supply_aql_rule_id,'L','1.0',200,5,6,CURRENT_TIMESTAMP);
SET @supply_aql_rule_id = @supply_aql_rule_id + 1;
INSERT INTO supply_aql_rule (id,sample_code,quality_level,sample_qty,accept_limit,reject_limit,create_time) VALUES (@supply_aql_rule_id,'L','1.5',200,7,8,CURRENT_TIMESTAMP);
SET @supply_aql_rule_id = @supply_aql_rule_id + 1;
INSERT INTO supply_aql_rule (id,sample_code,quality_level,sample_qty,accept_limit,reject_limit,create_time) VALUES (@supply_aql_rule_id,'L','2.5',200,10,11,CURRENT_TIMESTAMP);
SET @supply_aql_rule_id = @supply_aql_rule_id + 1;
INSERT INTO supply_aql_rule (id,sample_code,quality_level,sample_qty,accept_limit,reject_limit,create_time) VALUES (@supply_aql_rule_id,'L','4.0',200,14,15,CURRENT_TIMESTAMP);
SET @supply_aql_rule_id = @supply_aql_rule_id + 1;
INSERT INTO supply_aql_rule (id,sample_code,quality_level,sample_qty,accept_limit,reject_limit,create_time) VALUES (@supply_aql_rule_id,'L','6.5',200,21,22,CURRENT_TIMESTAMP);
SET @supply_aql_rule_id = @supply_aql_rule_id + 1;
INSERT INTO supply_aql_rule (id,sample_code,quality_level,sample_qty,accept_limit,reject_limit,create_time) VALUES (@supply_aql_rule_id,'L','10',200,21,22,CURRENT_TIMESTAMP);
SET @supply_aql_rule_id = @supply_aql_rule_id + 1;
INSERT INTO supply_aql_rule (id,sample_code,quality_level,sample_qty,accept_limit,reject_limit,create_time) VALUES (@supply_aql_rule_id,'M','1.0',315,7,8,CURRENT_TIMESTAMP);
SET @supply_aql_rule_id = @supply_aql_rule_id + 1;
INSERT INTO supply_aql_rule (id,sample_code,quality_level,sample_qty,accept_limit,reject_limit,create_time) VALUES (@supply_aql_rule_id,'M','1.5',315,10,11,CURRENT_TIMESTAMP);
SET @supply_aql_rule_id = @supply_aql_rule_id + 1;
INSERT INTO supply_aql_rule (id,sample_code,quality_level,sample_qty,accept_limit,reject_limit,create_time) VALUES (@supply_aql_rule_id,'M','2.5',315,14,15,CURRENT_TIMESTAMP);
SET @supply_aql_rule_id = @supply_aql_rule_id + 1;
INSERT INTO supply_aql_rule (id,sample_code,quality_level,sample_qty,accept_limit,reject_limit,create_time) VALUES (@supply_aql_rule_id,'M','4.0',315,21,22,CURRENT_TIMESTAMP);
SET @supply_aql_rule_id = @supply_aql_rule_id + 1;
INSERT INTO supply_aql_rule (id,sample_code,quality_level,sample_qty,accept_limit,reject_limit,create_time) VALUES (@supply_aql_rule_id,'M','6.5',315,21,22,CURRENT_TIMESTAMP);
SET @supply_aql_rule_id = @supply_aql_rule_id + 1;
INSERT INTO supply_aql_rule (id,sample_code,quality_level,sample_qty,accept_limit,reject_limit,create_time) VALUES (@supply_aql_rule_id,'M','10',315,21,22,CURRENT_TIMESTAMP);
SET @supply_aql_rule_id = @supply_aql_rule_id + 1;
INSERT INTO supply_aql_rule (id,sample_code,quality_level,sample_qty,accept_limit,reject_limit,create_time) VALUES (@supply_aql_rule_id,'N','1.0',500,10,11,CURRENT_TIMESTAMP);
SET @supply_aql_rule_id = @supply_aql_rule_id + 1;
INSERT INTO supply_aql_rule (id,sample_code,quality_level,sample_qty,accept_limit,reject_limit,create_time) VALUES (@supply_aql_rule_id,'N','1.5',500,14,15,CURRENT_TIMESTAMP);
SET @supply_aql_rule_id = @supply_aql_rule_id + 1;
INSERT INTO supply_aql_rule (id,sample_code,quality_level,sample_qty,accept_limit,reject_limit,create_time) VALUES (@supply_aql_rule_id,'N','2.5',500,21,22,CURRENT_TIMESTAMP);
SET @supply_aql_rule_id = @supply_aql_rule_id + 1;
INSERT INTO supply_aql_rule (id,sample_code,quality_level,sample_qty,accept_limit,reject_limit,create_time) VALUES (@supply_aql_rule_id,'N','4.0',500,21,22,CURRENT_TIMESTAMP);
SET @supply_aql_rule_id = @supply_aql_rule_id + 1;
INSERT INTO supply_aql_rule (id,sample_code,quality_level,sample_qty,accept_limit,reject_limit,create_time) VALUES (@supply_aql_rule_id,'N','6.5',500,21,22,CURRENT_TIMESTAMP);
SET @supply_aql_rule_id = @supply_aql_rule_id + 1;
INSERT INTO supply_aql_rule (id,sample_code,quality_level,sample_qty,accept_limit,reject_limit,create_time) VALUES (@supply_aql_rule_id,'N','10',500,21,22,CURRENT_TIMESTAMP);
SET @supply_aql_rule_id = @supply_aql_rule_id + 1;
INSERT INTO supply_aql_rule (id,sample_code,quality_level,sample_qty,accept_limit,reject_limit,create_time) VALUES (@supply_aql_rule_id,'P','1.0',800,14,15,CURRENT_TIMESTAMP);
SET @supply_aql_rule_id = @supply_aql_rule_id + 1;
INSERT INTO supply_aql_rule (id,sample_code,quality_level,sample_qty,accept_limit,reject_limit,create_time) VALUES (@supply_aql_rule_id,'P','1.5',800,21,22,CURRENT_TIMESTAMP);
SET @supply_aql_rule_id = @supply_aql_rule_id + 1;
INSERT INTO supply_aql_rule (id,sample_code,quality_level,sample_qty,accept_limit,reject_limit,create_time) VALUES (@supply_aql_rule_id,'P','2.5',800,21,22,CURRENT_TIMESTAMP);
SET @supply_aql_rule_id = @supply_aql_rule_id + 1;
INSERT INTO supply_aql_rule (id,sample_code,quality_level,sample_qty,accept_limit,reject_limit,create_time) VALUES (@supply_aql_rule_id,'P','4.0',800,21,22,CURRENT_TIMESTAMP);
SET @supply_aql_rule_id = @supply_aql_rule_id + 1;
INSERT INTO supply_aql_rule (id,sample_code,quality_level,sample_qty,accept_limit,reject_limit,create_time) VALUES (@supply_aql_rule_id,'P','6.5',800,21,22,CURRENT_TIMESTAMP);
SET @supply_aql_rule_id = @supply_aql_rule_id + 1;
INSERT INTO supply_aql_rule (id,sample_code,quality_level,sample_qty,accept_limit,reject_limit,create_time) VALUES (@supply_aql_rule_id,'P','10',800,21,22,CURRENT_TIMESTAMP);
SET @supply_aql_rule_id = @supply_aql_rule_id + 1;
INSERT INTO supply_aql_rule (id,sample_code,quality_level,sample_qty,accept_limit,reject_limit,create_time) VALUES (@supply_aql_rule_id,'Q','1.0',1250,21,22,CURRENT_TIMESTAMP);
SET @supply_aql_rule_id = @supply_aql_rule_id + 1;
INSERT INTO supply_aql_rule (id,sample_code,quality_level,sample_qty,accept_limit,reject_limit,create_time) VALUES (@supply_aql_rule_id,'Q','1.5',1250,21,22,CURRENT_TIMESTAMP);
SET @supply_aql_rule_id = @supply_aql_rule_id + 1;
INSERT INTO supply_aql_rule (id,sample_code,quality_level,sample_qty,accept_limit,reject_limit,create_time) VALUES (@supply_aql_rule_id,'Q','2.5',1250,21,22,CURRENT_TIMESTAMP);
SET @supply_aql_rule_id = @supply_aql_rule_id + 1;
INSERT INTO supply_aql_rule (id,sample_code,quality_level,sample_qty,accept_limit,reject_limit,create_time) VALUES (@supply_aql_rule_id,'Q','4.0',1250,21,22,CURRENT_TIMESTAMP);
SET @supply_aql_rule_id = @supply_aql_rule_id + 1;
INSERT INTO supply_aql_rule (id,sample_code,quality_level,sample_qty,accept_limit,reject_limit,create_time) VALUES (@supply_aql_rule_id,'Q','6.5',1250,21,22,CURRENT_TIMESTAMP);
SET @supply_aql_rule_id = @supply_aql_rule_id + 1;
INSERT INTO supply_aql_rule (id,sample_code,quality_level,sample_qty,accept_limit,reject_limit,create_time) VALUES (@supply_aql_rule_id,'Q','10',1250,21,22,CURRENT_TIMESTAMP);
SET @supply_aql_rule_id = @supply_aql_rule_id + 1;
INSERT INTO supply_aql_rule (id,sample_code,quality_level,sample_qty,accept_limit,reject_limit,create_time) VALUES (@supply_aql_rule_id,'R','1.0',2000,14,15,CURRENT_TIMESTAMP);
SET @supply_aql_rule_id = @supply_aql_rule_id + 1;
INSERT INTO supply_aql_rule (id,sample_code,quality_level,sample_qty,accept_limit,reject_limit,create_time) VALUES (@supply_aql_rule_id,'R','1.5',2000,21,22,CURRENT_TIMESTAMP);
SET @supply_aql_rule_id = @supply_aql_rule_id + 1;
INSERT INTO supply_aql_rule (id,sample_code,quality_level,sample_qty,accept_limit,reject_limit,create_time) VALUES (@supply_aql_rule_id,'R','2.5',2000,21,22,CURRENT_TIMESTAMP);
SET @supply_aql_rule_id = @supply_aql_rule_id + 1;
INSERT INTO supply_aql_rule (id,sample_code,quality_level,sample_qty,accept_limit,reject_limit,create_time) VALUES (@supply_aql_rule_id,'R','4.0',2000,21,22,CURRENT_TIMESTAMP);
SET @supply_aql_rule_id = @supply_aql_rule_id + 1;
INSERT INTO supply_aql_rule (id,sample_code,quality_level,sample_qty,accept_limit,reject_limit,create_time) VALUES (@supply_aql_rule_id,'R','6.5',2000,21,22,CURRENT_TIMESTAMP);
SET @supply_aql_rule_id = @supply_aql_rule_id + 1;
INSERT INTO supply_aql_rule (id,sample_code,quality_level,sample_qty,accept_limit,reject_limit,create_time) VALUES (@supply_aql_rule_id,'R','10',2000,21,22,CURRENT_TIMESTAMP);
COMMIT;
