-- 适用条件：已安装款号及款号用料表，两个新表均不存在。执行前备份，不自动填充历史款号及角色授权。
-- 验收：四组按款号独立递增版本，旧版本提交被拒绝。中断时核对表及写入量，按备份恢复后重试。
CREATE TABLE `product_item_tech_line` (
    `id` bigint(20) unsigned NOT NULL COMMENT '主键',
    `item_id` bigint(20) unsigned NOT NULL COMMENT '所属款号',
    `group_code` varchar(20) NOT NULL COMMENT '技术资料分组',
    `sort_order` int unsigned NOT NULL DEFAULT 0 COMMENT '组内顺序',
    `scheme_name` varchar(120) DEFAULT NULL COMMENT '配色方案',
    `material_line_id` bigint(20) unsigned DEFAULT NULL COMMENT '款号用料行',
    `style_color` varchar(80) DEFAULT NULL COMMENT '款色编码',
    `style_size` varchar(80) DEFAULT NULL COMMENT '款码编码',
    `color_number` varchar(160) DEFAULT NULL COMMENT '物料色号',
    `spec_name` varchar(100) DEFAULT NULL COMMENT '物料规格',
    `quantity` decimal(20,8) unsigned DEFAULT NULL COMMENT '单耗',
    `loss_rate` decimal(11,8) unsigned DEFAULT NULL COMMENT '损耗率（%）',
    `price` decimal(18,4) unsigned DEFAULT NULL COMMENT '用料单价或费用金额（元）',
    `name` varchar(120) DEFAULT NULL COMMENT '名称',
    `code` varchar(80) DEFAULT NULL COMMENT '洗唛编码',
    `country` varchar(100) DEFAULT NULL COMMENT '国家地区',
    `picture` varchar(19) DEFAULT NULL COMMENT '图片文件',
    `remark` varchar(300) DEFAULT NULL COMMENT '备注',
    `deleted` tinyint unsigned NOT NULL DEFAULT 0 COMMENT '删除标志',
    `create_by` bigint(20) unsigned NOT NULL DEFAULT 0 COMMENT '创建人',
    `create_time` datetime NOT NULL COMMENT '创建时间',
    `update_by` bigint(20) unsigned NOT NULL DEFAULT 0 COMMENT '更新人',
    `update_time` datetime DEFAULT NULL COMMENT '更新时间',
    PRIMARY KEY (`id`),
    KEY idx_tech_item_group (item_id, deleted, group_code, sort_order, id),
    KEY idx_tech_material (material_line_id, deleted),
    CONSTRAINT chk_tech_line_group CHECK (group_code IN ('consumption','pack','wash','fee')),
    CONSTRAINT chk_tech_line_source CHECK ((
        group_code='consumption' AND material_line_id IS NOT NULL AND (style_color IS NOT NULL OR style_size IS NOT NULL)
    ) OR (group_code<>'consumption' AND material_line_id IS NULL AND name IS NOT NULL)),
    CONSTRAINT chk_tech_line_value CHECK ((quantity IS NULL OR quantity > 0)
        AND (loss_rate IS NULL OR loss_rate <= 100) AND (group_code <> 'fee' OR price IS NOT NULL))
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_as_cs COMMENT='款号技术资料明细';
-- group_code：consumption 配色分码，pack 包装，wash 洗唛，fee 其他费用。deleted：0 正常，1 删除。

CREATE TABLE `product_item_tech_version` (
    `id` bigint(20) unsigned NOT NULL COMMENT '主键',
    `item_id` bigint(20) unsigned NOT NULL COMMENT '所属款号',
    `group_code` varchar(20) NOT NULL COMMENT '对应款号技术资料分组',
    `version` int unsigned NOT NULL DEFAULT 0 COMMENT '分组保存版本，清空后保留',
    `create_by` bigint(20) unsigned NOT NULL DEFAULT 0 COMMENT '创建人',
    `create_time` datetime NOT NULL COMMENT '创建时间',
    `update_by` bigint(20) unsigned NOT NULL DEFAULT 0 COMMENT '更新人',
    `update_time` datetime DEFAULT NULL COMMENT '更新时间',
    PRIMARY KEY (`id`),
    UNIQUE KEY uk_tech_version_item_group (item_id, group_code),
    CONSTRAINT chk_tech_version_group CHECK (group_code IN ('consumption','pack','wash','fee'))
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_as_cs COMMENT='款号技术资料分组版本';
-- group_code：consumption 配色分码，pack 包装，wash 洗唛，fee 其他费用。
