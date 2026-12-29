-- 公司共享的供应商规则与组织参数。版本 .118 后执行一次，.120 评分域联动后方可发布。
-- 升级前备份并确认表不存在。初始无任何已发布版本、人员授权、默认覆盖门槛及自动开关。
CREATE TABLE partner_srm_rule (
    id bigint(20) unsigned NOT NULL COMMENT '主键',
    name varchar(100) NOT NULL COMMENT '评分规则名称',
    scope varchar(16) NOT NULL COMMENT '规则范围',
    effective_date date NOT NULL COMMENT '最早生效日期',
    dev_weight decimal(5,2) unsigned NOT NULL COMMENT '开发中心权重百分比',
    supply_weight decimal(5,2) unsigned NOT NULL COMMENT '供应链中心权重百分比',
    min_coverage decimal(5,2) unsigned NOT NULL COMMENT '供应链已评最低权重百分比',
    items json NOT NULL COMMENT '本版本十个评分项目的标准与权重',
    grades json NOT NULL COMMENT '本版本六档三项下限',
    version_no int unsigned NOT NULL COMMENT '公司内不可复用的业务版本号',
    status varchar(16) NOT NULL COMMENT '发布状态',
    active_scope varchar(16) GENERATED ALWAYS AS (CASE WHEN status = 'ACTIVE' THEN scope ELSE NULL END) STORED COMMENT '当前版本适用范围',
    reason varchar(500) DEFAULT NULL COMMENT '发布审批依据',
    published_time datetime DEFAULT NULL COMMENT '实际生效时间',
    version int unsigned NOT NULL DEFAULT 0 COMMENT '并发版本',
    create_by bigint(20) NOT NULL DEFAULT 0 COMMENT '创建人',
    create_time datetime NOT NULL COMMENT '创建时间',
    update_by bigint(20) NOT NULL DEFAULT 0 COMMENT '更新人',
    update_time datetime DEFAULT NULL COMMENT '更新时间',
    PRIMARY KEY (id),
    UNIQUE KEY uk_rule_version_no (version_no),
    UNIQUE KEY uk_rule_active_scope (active_scope),
    KEY idx_rule_scope (scope, status),
    KEY idx_rule_created (create_time, version_no)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_as_cs COMMENT='往来单位供应商管理评分与等级规则版本';
-- scope: COMPANY 公司，FACTORY 加工厂角色，SUPPLIER 供应商角色，面料、辅料、加工厂为主分类。
-- status: DRAFT 未发布，ACTIVE 生效中，ARCHIVED 已替代。
-- items.center: DEV 开发，SUPPLY 供应链。grades.grade 按 S、A、B、C、D、E 从高至低判定。

CREATE TABLE partner_srm_settings (
    id bigint(20) unsigned NOT NULL COMMENT '主键',
    centers json NOT NULL COMMENT '评分授权中心、人员与周期条件',
    switches json NOT NULL COMMENT '分入口业务开关',
    reason varchar(500) NOT NULL COMMENT '配置审批依据或停用原因',
    version int unsigned NOT NULL COMMENT '公司内按次递增的配置版本',
    create_by bigint(20) NOT NULL DEFAULT 0 COMMENT '创建人',
    create_time datetime NOT NULL COMMENT '创建时间',
    update_by bigint(20) NOT NULL DEFAULT 0 COMMENT '更新人',
    update_time datetime DEFAULT NULL COMMENT '更新时间',
    PRIMARY KEY (id),
    UNIQUE KEY uk_settings_version (version)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_as_cs COMMENT='往来单位供应商管理公司组织及开关历史版本';
-- centers.reviewMode: HALF_YEAR 自然半年，DAYS_180 满180天；空值表示未设置周期。
-- 核验两表、唯一键及空初始数据。中断时先核实实表，禁止盲目重跑。回退应与后续评分历史一同备份恢复，禁止单独清空版本。
