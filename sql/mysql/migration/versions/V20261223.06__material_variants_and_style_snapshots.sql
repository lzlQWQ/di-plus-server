-- 仅面辅料档案拥有的明细，关联随主档授权及版本控制。
CREATE TABLE `material_item_spec` (
  `id` bigint(20) unsigned NOT NULL COMMENT '主键',
  `item_id` bigint(20) unsigned NOT NULL COMMENT '面辅料档案 ID',
  `sort_order` int unsigned NOT NULL COMMENT '显示顺序',
  `name` varchar(100) DEFAULT NULL COMMENT '规格名称',
  `code` varchar(80) DEFAULT NULL COMMENT '规格编码',
  `remark` varchar(300) DEFAULT NULL COMMENT '规格说明',
  `version` int unsigned NOT NULL DEFAULT 0 COMMENT '版本号',
  `deleted` tinyint unsigned NOT NULL DEFAULT 0 COMMENT '逻辑删除',
  `create_by` bigint(20) unsigned NOT NULL DEFAULT 0 COMMENT '创建人',
  `create_time` datetime NOT NULL COMMENT '创建时间',
  `update_by` bigint(20) unsigned NOT NULL DEFAULT 0 COMMENT '更新人',
  `update_time` datetime DEFAULT NULL COMMENT '更新时间',
  PRIMARY KEY (`id`),
  KEY `idx_item_order` (item_id,deleted,sort_order)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_as_cs COMMENT='物料领域·规格明细';

CREATE TABLE `material_item_unit` (
  `id` bigint(20) unsigned NOT NULL COMMENT '主键',
  `item_id` bigint(20) unsigned NOT NULL COMMENT '面辅料档案 ID',
  `sort_order` int unsigned NOT NULL COMMENT '显示顺序',
  `unit_id` bigint(20) unsigned NOT NULL COMMENT '辅助单位',
  `purchase_qty` decimal(20,8) unsigned NOT NULL COMMENT '采购单位基数',
  `unit_qty` decimal(20,8) unsigned NOT NULL COMMENT '辅助单位基数',
  `remark` varchar(300) DEFAULT NULL COMMENT '用途说明',
  `version` int unsigned NOT NULL DEFAULT 0 COMMENT '版本号',
  `deleted` tinyint unsigned NOT NULL DEFAULT 0 COMMENT '逻辑删除',
  `create_by` bigint(20) unsigned NOT NULL DEFAULT 0 COMMENT '创建人',
  `create_time` datetime NOT NULL COMMENT '创建时间',
  `update_by` bigint(20) unsigned NOT NULL DEFAULT 0 COMMENT '更新人',
  `update_time` datetime DEFAULT NULL COMMENT '更新时间',
  PRIMARY KEY (`id`),
  KEY `idx_item_order` (item_id,deleted,sort_order)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_as_cs COMMENT='物料领域·多单位';

CREATE TABLE `material_item_season` (
  `id` bigint(20) unsigned NOT NULL COMMENT '主键',
  `item_id` bigint(20) unsigned NOT NULL COMMENT '面辅料档案 ID',
  `sort_order` int unsigned NOT NULL COMMENT '显示顺序',
  `year_id` bigint(20) unsigned NOT NULL COMMENT '年份',
  `season_id` bigint(20) unsigned NOT NULL COMMENT '季节',
  `version` int unsigned NOT NULL DEFAULT 0 COMMENT '版本号',
  `deleted` tinyint unsigned NOT NULL DEFAULT 0 COMMENT '逻辑删除',
  `create_by` bigint(20) unsigned NOT NULL DEFAULT 0 COMMENT '创建人',
  `create_time` datetime NOT NULL COMMENT '创建时间',
  `update_by` bigint(20) unsigned NOT NULL DEFAULT 0 COMMENT '更新人',
  `update_time` datetime DEFAULT NULL COMMENT '更新时间',
  PRIMARY KEY (`id`),
  KEY `idx_item_order` (item_id,deleted,sort_order)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_as_cs COMMENT='物料领域·适用年份季节';


CREATE TABLE `product_item_material` (
  `id` bigint(20) unsigned NOT NULL COMMENT '主键',
  `item_id` bigint(20) unsigned NOT NULL COMMENT '款号 ID',
  `material_id` bigint(20) unsigned NOT NULL COMMENT '来源面辅料 ID',
  `source_version` int unsigned NOT NULL COMMENT '采纳的来源版本',
  `primary_flag` tinyint unsigned NOT NULL DEFAULT 0 COMMENT '款号主面料',
  `snapshot` json NOT NULL COMMENT '服务器复制的来源快照',
  `usage_name` varchar(120) DEFAULT NULL COMMENT '使用部位',
  `quantity` decimal(20,8) unsigned DEFAULT NULL COMMENT '工艺单位用量',
  `remark` varchar(300) DEFAULT NULL COMMENT '款号用料说明',
  `sort_order` int unsigned NOT NULL COMMENT '显示顺序',
  `version` int unsigned NOT NULL DEFAULT 0 COMMENT '版本号',
  `deleted` tinyint unsigned NOT NULL DEFAULT 0 COMMENT '逻辑删除',
  `create_by` bigint(20) unsigned NOT NULL DEFAULT 0 COMMENT '创建人',
  `create_time` datetime NOT NULL COMMENT '创建时间',
  `update_by` bigint(20) unsigned NOT NULL DEFAULT 0 COMMENT '更新人',
  `update_time` datetime DEFAULT NULL COMMENT '更新时间',
  PRIMARY KEY (`id`),
  KEY `idx_item_order` (item_id,deleted,sort_order),
  KEY `idx_material_item` (material_id,deleted,item_id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_as_cs COMMENT='产品领域·款号面辅料快照';

-- 已有多值规格按原顺序拆行，保留主档规格摘要。
SET @spec_base = COALESCE((SELECT MAX(id) FROM material_item_spec),0);
INSERT INTO material_item_spec (id,item_id,sort_order,name,create_by,create_time,update_by,update_time)
SELECT @spec_base + ROW_NUMBER() OVER (ORDER BY m.id, s.pos), m.id,s.pos-1,s.label,m.create_by,m.create_time,m.update_by,m.update_time
  FROM material_item m JOIN JSON_TABLE(COALESCE(m.specifications,JSON_ARRAY()), '$[*]'
       COLUMNS(pos FOR ORDINALITY,label varchar(100) PATH '$')) s
 WHERE m.deleted=0;

-- 沿用款号季节字典，未配置季节时补齐基础选项，保留已有自定义取值。
SET @season_id = (SELECT id FROM dict WHERE dict_code='product_season' AND deleted=0);
SET @data_id = (SELECT MAX(id) FROM dict_data);
INSERT INTO dict_data (id,dict_id,data_value,data_label,sort_order)
SELECT @data_id + n,@season_id,label,label,5-n
FROM (SELECT 1 n,'春季' label UNION ALL SELECT 2,'夏季' UNION ALL SELECT 3,'秋季' UNION ALL SELECT 4,'冬季') seed
WHERE NOT EXISTS (SELECT 1 FROM dict_data WHERE dict_id=@season_id AND deleted=0);

SET @color = (SELECT MAX(id)+1 FROM dict);
SET @yr = @color + 1;
INSERT INTO dict (id,dict_name,dict_code,remark) VALUES
(@color,'面辅料颜色色号','material_color','字典项值为色号，显示名称为颜色'),
(@yr,'年份','material_year','面辅料适用年份');
SET @data_id = (SELECT MAX(id) FROM dict_data);
INSERT INTO dict_data (id,dict_id,data_value,data_label,sort_order)
SELECT @data_id + ROW_NUMBER() OVER (ORDER BY v),@color,v,v,0 FROM (
  SELECT DISTINCT s.v COLLATE utf8mb4_0900_as_cs AS v
    FROM material_item m JOIN JSON_TABLE(COALESCE(m.colors,JSON_ARRAY()), '$[*]'
         COLUMNS(v varchar(100) CHARACTER SET utf8mb4 PATH '$')) s WHERE m.deleted=0
  UNION SELECT '黑色' UNION SELECT '白色' UNION SELECT '本色'
) colors;
SET @data_id = (SELECT MAX(id) FROM dict_data);
INSERT INTO dict_data (id,dict_id,data_value,data_label,sort_order)
WITH RECURSIVE years AS (SELECT 2000 AS y UNION ALL SELECT y+1 FROM years WHERE y<2040)
SELECT @data_id + y-1999,@yr,y,y,y FROM years;

SET @biz_page = (SELECT id FROM menu WHERE menu_no='MATERIAL_ITEM' AND deleted=0);
SET @menu_id = (SELECT MAX(id) FROM menu);

SET @menu_id = @menu_id + 1;
INSERT INTO `menu` (`id`, `menu_no`, `menu_name`, `menu_type`, `parent_id`, `sort`, `path`, `component`, `perms_type`, `api_perms`, `web_perms`, `icon`, `context_menu_id`, `frame_flag`, `frame_url`, `cache_flag`, `visible_flag`, `disabled_flag`, `remark`, `deleted`, `create_by`, `create_time`, `update_by`, `update_time`)
VALUES (@menu_id, '', '导出', 3, @biz_page, 91, NULL, NULL, 1, 'material:item:export', 'material:item:export', NULL, @biz_page, 0, NULL, 0, 1, 0, NULL, 0, 1, CURRENT_TIMESTAMP, 1, CURRENT_TIMESTAMP);

SET @menu_id = @menu_id + 1;
INSERT INTO `menu` (`id`, `menu_no`, `menu_name`, `menu_type`, `parent_id`, `sort`, `path`, `component`, `perms_type`, `api_perms`, `web_perms`, `icon`, `context_menu_id`, `frame_flag`, `frame_url`, `cache_flag`, `visible_flag`, `disabled_flag`, `remark`, `deleted`, `create_by`, `create_time`, `update_by`, `update_time`)
VALUES (@menu_id, '', '批量移动分类', 3, @biz_page, 92, NULL, NULL, 1, 'material:item:move', 'material:item:move', NULL, @biz_page, 0, NULL, 0, 1, 0, NULL, 0, 1, CURRENT_TIMESTAMP, 1, CURRENT_TIMESTAMP);
