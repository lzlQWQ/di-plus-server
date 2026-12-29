-- 依赖 .122 的不可变选商事件。按业务库隔离公司。封存不改变原单、供货组合或实时选商口径。
CREATE TABLE `partner_srm_selection_edition` (
    `id` bigint(20) unsigned NOT NULL COMMENT '报表版本主键',
    `open_account` bigint(20) unsigned NOT NULL DEFAULT 0 COMMENT '开放平台专属账号，网页为零',
    `report` varchar(24) NOT NULL COMMENT '报表种类',
    `scene` varchar(24) NOT NULL DEFAULT '' COMMENT '物料或采购场景',
    `group_level` varchar(16) DEFAULT NULL COMMENT '比例分组层级',
    `start_date` date DEFAULT NULL COMMENT '业务发生起日',
    `end_date` date DEFAULT NULL COMMENT '业务发生止日',
    `basis` json NOT NULL COMMENT '入选事件主键或当时的供货组合与等级',
    `create_by` bigint(20) unsigned NOT NULL DEFAULT 0 COMMENT '创建人',
    `create_time` datetime NOT NULL COMMENT '创建时间',
    `update_by` bigint(20) unsigned NOT NULL DEFAULT 0 COMMENT '更新人',
    `update_time` datetime DEFAULT NULL COMMENT '更新时间',
    PRIMARY KEY (`id`),
    UNIQUE KEY `uk_srm_edition_time` (`create_by`,`open_account`,`report`,`scene`,`create_time`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_as_cs COMMENT='往来单位供应商管理选商报表封存版本';
-- report DETAIL 未选明细、RATIO 采购比例、DISTRIBUTION 等级分布。
-- scene MATERIAL 物料、PURCHASE 采购；分布为空串。group_level TOTAL 总计、FIRST 一级、CATEGORY 二级。
-- 同一操作人及入口的同类报表每秒保留一份。只追加，不允许覆盖、回写或删除。
