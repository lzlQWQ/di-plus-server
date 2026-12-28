-- 品质管理 · 版本化客户检验要求与 AQL 档位。依赖 .34 的基础抽检字码表，不变更任何历史阈值。
-- 仅在表不存在、已备份且无业务写入时安装；中断时先核实对象定义，再从副本恢复，禁止重放。
CREATE TABLE quality_plan (
    id bigint(20) unsigned NOT NULL COMMENT '主键',
    name varchar(80) NOT NULL COMMENT '方案名称',
    kind varchar(16) NOT NULL COMMENT '适用类型',
    effective_date date NOT NULL COMMENT '生效日',
    customer_id bigint(20) unsigned DEFAULT NULL COMMENT '适用客户主键',
    requirement varchar(500) DEFAULT NULL COMMENT '检验要求',
    tolerance decimal(14,6) unsigned DEFAULT NULL COMMENT '色差容限',
    sampling_level varchar(3) DEFAULT NULL COMMENT '抽样水平',
    quality_level varchar(4) DEFAULT NULL COMMENT '接收质量限',
    first_qty int unsigned DEFAULT NULL COMMENT '批量起点',
    last_qty int unsigned DEFAULT NULL COMMENT '批量终点',
    sample_qty int unsigned DEFAULT NULL COMMENT '应抽数量',
    accept_limit int unsigned DEFAULT NULL COMMENT '接收上限',
    reject_limit int unsigned DEFAULT NULL COMMENT '拒收下限',
    published tinyint unsigned NOT NULL DEFAULT 0 COMMENT '发布状态',
    deleted tinyint unsigned NOT NULL DEFAULT 0 COMMENT '删除标记',
    version int unsigned NOT NULL DEFAULT 0 COMMENT '乐观锁版本',
    create_by bigint(20) unsigned NOT NULL DEFAULT 0 COMMENT '创建人',
    create_time datetime NOT NULL COMMENT '创建时间',
    update_by bigint(20) unsigned NOT NULL DEFAULT 0 COMMENT '更新人',
    update_time datetime DEFAULT NULL COMMENT '更新时间',
    PRIMARY KEY (id),
    KEY idx_quality_plan_customer (customer_id,kind,published,deleted,effective_date),
    KEY idx_quality_plan_sampling (kind,sampling_level,quality_level,published,deleted,effective_date),
    UNIQUE KEY uk_quality_plan_day (kind,effective_date,(IF(published=1,IFNULL(customer_id,0),NULL)),
        (IF(kind='AQL',sampling_level,'')),(IF(kind='AQL',quality_level,'')),(IFNULL(first_qty,0))),
    CONSTRAINT chk_quality_plan_state CHECK (published IN (0,1) AND deleted IN (0,1)),
    CONSTRAINT chk_quality_plan_levels CHECK (
        (sampling_level IS NULL AND quality_level IS NULL) OR
        (sampling_level IS NOT NULL AND sampling_level IN ('I','II','III') AND
         quality_level IS NOT NULL AND quality_level IN ('1.0','1.5','2.5','4.0','6.5','10'))),
    CONSTRAINT chk_quality_plan_rule CHECK (
        (kind IN ('FABRIC','ACCESSORY','FINISHED') AND requirement IS NOT NULL AND CHAR_LENGTH(TRIM(requirement))>0
         AND first_qty IS NULL AND last_qty IS NULL AND sample_qty IS NULL AND accept_limit IS NULL AND reject_limit IS NULL)
        OR (kind='AQL' AND customer_id IS NULL AND tolerance IS NULL AND sampling_level IS NOT NULL
         AND first_qty IS NOT NULL AND last_qty IS NOT NULL AND sample_qty IS NOT NULL
         AND accept_limit IS NOT NULL AND reject_limit IS NOT NULL
         AND first_qty>=2 AND last_qty BETWEEN first_qty AND 99999999
         AND sample_qty<=first_qty AND reject_limit=accept_limit+1 AND reject_limit<=sample_qty))
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_as_cs COMMENT='品质管理·客户检验方案及抽检档位版本';
-- kind 为 FABRIC 面料、ACCESSORY 辅料、FINISHED 成品、AQL 抽检档位。客户为空适用于全公司。
-- published 0 草稿、1 发布，deleted 0 正常、1 删除。抽样水平 I、II、III，接收质量限沿用原档位字串。
-- 唯一键约束相同生效日与起点。发布 AQL 时还在事务内按水平锁定基础档位，复查同日闭区间交集。
