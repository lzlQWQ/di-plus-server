-- 往来单位领域：档案-加工厂分类、档案-供应商分类共用 1 张表。
-- 作者：lzl
-- 目标库 di_plus，MySQL 8.0.16 及以上。建表前核对库名和同名表，不可重复执行。

CREATE TABLE `partner_category` (
  `id` bigint(20) unsigned NOT NULL COMMENT '主键 ID',
  `category_type` tinyint unsigned NOT NULL COMMENT '分类类型',
  `parent_id` bigint(20) unsigned DEFAULT NULL COMMENT '上级分类 ID，一级分类为空',
  `code` varchar(64) NOT NULL COMMENT '分类编码',
  `name` varchar(160) NOT NULL COMMENT '分类名称',
  `name_en` varchar(500) DEFAULT NULL COMMENT '英文名',
  `name_tw` varchar(500) DEFAULT NULL COMMENT '繁体中文名',
  `name_vi` varchar(500) DEFAULT NULL COMMENT '越南语名',
  `name_ja` varchar(500) DEFAULT NULL COMMENT '日文名',
  `erp_mapping_id` varchar(50) DEFAULT NULL COMMENT '外部 ERP 系统的分类标识',
  `sort_order` int unsigned NOT NULL DEFAULT 0 COMMENT '同级排序号',
  `version` int unsigned NOT NULL DEFAULT 0 COMMENT '乐观锁版本号',
  `deleted` tinyint unsigned NOT NULL DEFAULT 0 COMMENT '删除状态',
  `create_by` bigint(20) NOT NULL DEFAULT 0 COMMENT '创建人',
  `create_time` datetime NOT NULL COMMENT '创建时间',
  `update_by` bigint(20) NOT NULL DEFAULT 0 COMMENT '更新人',
  `update_time` datetime DEFAULT NULL COMMENT '更新时间',
  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_type_code` (`category_type`, `code`),
  KEY `idx_type_parent_sort` (`category_type`, `deleted`, `parent_id`, `sort_order`, `create_time` DESC, `id` DESC),
  CONSTRAINT `ck_partner_category_type` CHECK (`category_type` IN (1, 2)),
  CONSTRAINT `ck_partner_category_parent` CHECK (`parent_id` IS NULL OR (`parent_id` > 0 AND `parent_id` <> `id`)),
  CONSTRAINT `ck_partner_category_code` CHECK (CHAR_LENGTH(TRIM(`code`)) > 0),
  CONSTRAINT `ck_partner_category_name` CHECK (CHAR_LENGTH(TRIM(`name`)) > 0),
  CONSTRAINT `ck_partner_category_deleted` CHECK (`deleted` IN (0, 1))
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_as_cs COMMENT='往来单位分类模块：加工厂分类和供应商分类';
-- category_type：1 供应商分类，2 加工厂分类。
-- deleted：0 有效，1 已删除。
