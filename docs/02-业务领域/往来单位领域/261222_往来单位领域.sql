-- 往来单位领域：档案、分类及下发 4 张，加工厂 4 张，供应商 3 张，账户与银行 2 张，协议 7 张，变更及附件 6 张，共 26 张。
-- 作者：lzl
-- di_plus，MySQL 8.0.16 及以上。新建审阅稿；先确认目标库与同名表。不是升级或重复执行脚本。
-- 按企业隔离数据；同一档案必须且只能有一条与身份匹配的扩展行，共享主键，在同一事务内维护。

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
  `source_tenant_id` varchar(64) DEFAULT NULL COMMENT '来源企业标识',
  `source_id` varchar(100) DEFAULT NULL COMMENT '来源分类标识',
  `sort_order` int unsigned NOT NULL DEFAULT 0 COMMENT '同级排序号',
  `active_code` varchar(64) GENERATED ALWAYS AS (IF(deleted = 0, code, NULL)) STORED COMMENT '有效编码',
  `version` int unsigned NOT NULL DEFAULT 0 COMMENT '乐观锁版本号',
  `deleted` tinyint unsigned NOT NULL DEFAULT 0 COMMENT '删除状态',
  `create_by` bigint(20) unsigned NOT NULL DEFAULT 0 COMMENT '创建人',
  `create_time` datetime NOT NULL COMMENT '创建时间',
  `update_by` bigint(20) unsigned NOT NULL DEFAULT 0 COMMENT '更新人',
  `update_time` datetime DEFAULT NULL COMMENT '更新时间',
  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_type_code` (`category_type`, `active_code`),
  KEY `idx_type_parent_sort` (`category_type`, `deleted`, `parent_id`, `sort_order`, `create_time` DESC, `id` DESC)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_as_cs COMMENT='往来单位分类模块：加工厂分类和供应商分类';
-- category_type：1 供应商分类，2 加工厂分类。
-- deleted：0 有效，1 已删除。

CREATE TABLE `partner_archive` (
  `id` bigint(20) unsigned NOT NULL COMMENT '主键 ID',
  `archive_type` tinyint unsigned NOT NULL COMMENT '档案类型',
  `code` varchar(64) NOT NULL COMMENT '编码',
  `external_code` varchar(100) DEFAULT NULL COMMENT '外部编码',
  `erp_id` varchar(100) DEFAULT NULL COMMENT '外部系统 ID',
  `erp_subsidiary_id` varchar(100) DEFAULT NULL COMMENT '外部系统子公司标识',
  `source_tenant_id` varchar(64) DEFAULT NULL COMMENT '来源企业标识',
  `source_id` varchar(100) DEFAULT NULL COMMENT '来源档案标识',
  `name` varchar(160) NOT NULL COMMENT '名称',
  `short_name` varchar(100) DEFAULT NULL COMMENT '简称',
  `email` varchar(255) DEFAULT NULL COMMENT '邮箱地址',
  `contact_name` varchar(100) DEFAULT NULL COMMENT '主联系人姓名',
  `contact_phone` varchar(64) DEFAULT NULL COMMENT '主联系人电话',
  `contact_email` varchar(255) DEFAULT NULL COMMENT '主联系人邮箱',
  `contact_position` varchar(100) DEFAULT NULL COMMENT '主联系人职务',
  `contact_remark` varchar(500) DEFAULT NULL COMMENT '主联系人备注',
  `other_contacts` json NOT NULL DEFAULT (JSON_ARRAY()) COMMENT '其他联系人',
  `address` varchar(500) DEFAULT NULL COMMENT '联系地址',
  `other_address` varchar(255) DEFAULT NULL COMMENT '其他地址',
  `wechat` varchar(100) DEFAULT NULL COMMENT '微信',
  `qq` varchar(50) DEFAULT NULL COMMENT 'QQ',
  `credit_code` varchar(64) DEFAULT NULL COMMENT '信用代码',
  `fax` varchar(64) DEFAULT NULL COMMENT '传真',
  `payee` varchar(160) DEFAULT NULL COMMENT '档案收款人',
  `pay_type_name` varchar(100) DEFAULT NULL COMMENT '未匹配字典的付款方式原名',
  `pay_type_id` bigint(20) unsigned DEFAULT NULL COMMENT '档案默认付款方式字典项 ID',
  `discount_rate` decimal(10,4) unsigned DEFAULT NULL COMMENT '折扣率百分数',
  `bank_name_1` varchar(160) DEFAULT NULL COMMENT '开户银行（加工厂第一组）',
  `bank_account_1` varchar(100) DEFAULT NULL COMMENT '银行账号一',
  `bank_account_2` varchar(100) DEFAULT NULL COMMENT '银行账号二',
  `invoice_type_id` bigint(20) unsigned DEFAULT NULL COMMENT '发票类型字典项 ID',
  `invoice_tax` decimal(10,4) unsigned DEFAULT NULL COMMENT '票点百分数',
  `alipay_account` varchar(100) DEFAULT NULL COMMENT '支付宝账号',
  `covenant_id` bigint(20) unsigned DEFAULT NULL COMMENT '合同条款 ID',
  `country_id` bigint(20) unsigned DEFAULT NULL COMMENT '国家地区 ID',
  `trade` varchar(200) DEFAULT NULL COMMENT '贸易条件',
  `pay_tax_type` varchar(50) DEFAULT NULL COMMENT '纳税类型',
  `vat_reg_number` varchar(50) DEFAULT NULL COMMENT '增值税登记号',
  `is_invoice` tinyint unsigned NOT NULL DEFAULT 0 COMMENT '是否开票',
  `currency_id` bigint(20) unsigned DEFAULT NULL COMMENT '币种 ID',
  `currency_name` varchar(100) DEFAULT NULL COMMENT '登记币种名称',
  `tax_rate` decimal(10,4) unsigned DEFAULT NULL COMMENT '税率百分数',
  `exchange_rate` decimal(16,6) unsigned DEFAULT NULL COMMENT '汇率',
  `order_company_ids` json NOT NULL DEFAULT (JSON_ARRAY()) COMMENT '接单公司 ID 列表',
  `image_file_id_1` bigint(20) unsigned DEFAULT NULL COMMENT '图片一文件 ID',
  `image_file_id_2` bigint(20) unsigned DEFAULT NULL COMMENT '图片二文件 ID',
  `image_file_id_3` bigint(20) unsigned DEFAULT NULL COMMENT '图片三文件 ID',
  `pc_role_ids` json NOT NULL DEFAULT (JSON_ARRAY()) COMMENT 'PC 角色 ID 列表',
  `mobile_role_ids` json NOT NULL DEFAULT (JSON_ARRAY()) COMMENT '移动角色 ID 列表',
  `extend_str1` varchar(255) DEFAULT NULL COMMENT '备用字段1',
  `extend_str2` varchar(255) DEFAULT NULL COMMENT '备用字段2',
  `extend_str3` varchar(255) DEFAULT NULL COMMENT '备用字段3',
  `remark` varchar(500) DEFAULT NULL COMMENT '备注',
  `status` tinyint unsigned NOT NULL DEFAULT 1 COMMENT '启停状态',
  `active_code` varchar(64) GENERATED ALWAYS AS (IF(deleted = 0, code, NULL)) STORED COMMENT '有效编码',
  `version` int unsigned NOT NULL DEFAULT 0 COMMENT '乐观锁版本号',
  `deleted` tinyint unsigned NOT NULL DEFAULT 0 COMMENT '删除状态',
  `create_by` bigint(20) unsigned NOT NULL DEFAULT 0 COMMENT '创建人',
  `create_time` datetime NOT NULL COMMENT '创建时间',
  `update_by` bigint(20) unsigned NOT NULL DEFAULT 0 COMMENT '更新人',
  `update_time` datetime DEFAULT NULL COMMENT '更新时间',
  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_type_code` (`archive_type`, `active_code`),
  KEY `idx_list` (`archive_type`, `deleted`, `status`, `create_time`),
  KEY `idx_external_code` (`archive_type`, `external_code`, `deleted`),
  UNIQUE KEY `uk_source` (`archive_type`, `source_tenant_id`, `source_id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_as_cs COMMENT='往来单位模块：往来单位档案';
-- archive_type：1供应商、2加工厂。
-- is_invoice：0否、1是。
-- status：0停用、1启用。
-- deleted：0有效、1已删除。

CREATE TABLE `partner_factory` (
  `id` bigint(20) unsigned NOT NULL COMMENT '往来单位档案 ID',
  `handover_point` tinyint unsigned DEFAULT NULL COMMENT '交接点',
  `produce_efficiency` decimal(8,2) unsigned DEFAULT NULL COMMENT '生产效率',
  `schedule_count` int unsigned DEFAULT NULL COMMENT '排产人数',
  `is_auto_aps` tinyint unsigned NOT NULL DEFAULT 0 COMMENT '是否参与自动排产',
  `aps_idx` int unsigned NOT NULL DEFAULT 0 COMMENT '排产顺序',
  `process_ids` json NOT NULL DEFAULT (JSON_ARRAY()) COMMENT '外发工序 ID 列表',
  `bank_name_2` varchar(160) DEFAULT NULL COMMENT '开户银行二',
  `tax_number` varchar(100) DEFAULT NULL COMMENT '税号',
  `country_region` varchar(200) DEFAULT NULL COMMENT '国家地区',
  `out_tenant_id` varchar(64) DEFAULT NULL COMMENT '外发企业标识',
  `pay_company_id` bigint(20) unsigned DEFAULT NULL COMMENT '付款公司 ID',
  `delivery_port_id` bigint(20) unsigned DEFAULT NULL COMMENT '送货港口 ID',
  `is_gen_customer` tinyint unsigned NOT NULL DEFAULT 0 COMMENT '是否生成客户',
  `customer_id` bigint(20) unsigned DEFAULT NULL COMMENT '关联客户 ID',
  `send_refuse` tinyint unsigned NOT NULL DEFAULT 0 COMMENT '发出超期拒收',
  `return_refuse` tinyint unsigned NOT NULL DEFAULT 0 COMMENT '返工超期拒收',
  `daily_qty` int unsigned DEFAULT NULL COMMENT '日产量',
  `produce_unit` varchar(50) DEFAULT NULL COMMENT '生产单位',
  `cpm` decimal(16,4) unsigned DEFAULT NULL COMMENT 'CPM',
  `outsource_type` tinyint unsigned DEFAULT NULL COMMENT '外发模式',
  `is_material` tinyint unsigned DEFAULT NULL COMMENT '是否向总部买料',
  `certification_require` json NOT NULL DEFAULT (JSON_ARRAY()) COMMENT '认证要求',
  `quality_requirement` json NOT NULL DEFAULT (JSON_ARRAY()) COMMENT '品质情况',
  `work_line_qty` int unsigned DEFAULT NULL COMMENT '生产线数量',
  `lathe_operator_qty` int unsigned DEFAULT NULL COMMENT '车工人数',
  `other_staff_qty` int unsigned DEFAULT NULL COMMENT '其他人员数量',
  `total_staff_qty` int unsigned DEFAULT NULL COMMENT '总人数',
  `is_group_schedule` tinyint unsigned DEFAULT NULL COMMENT '是否集团排产工厂',
  `is_factory_schedule` tinyint unsigned DEFAULT NULL COMMENT '是否工厂排产',
  `version` int unsigned NOT NULL DEFAULT 0 COMMENT '乐观锁版本号',
  `deleted` tinyint unsigned NOT NULL DEFAULT 0 COMMENT '删除状态',
  `create_by` bigint(20) unsigned NOT NULL DEFAULT 0 COMMENT '创建人',
  `create_time` datetime NOT NULL COMMENT '创建时间',
  `update_by` bigint(20) unsigned NOT NULL DEFAULT 0 COMMENT '更新人',
  `update_time` datetime DEFAULT NULL COMMENT '更新时间',
  PRIMARY KEY (`id`),
  KEY `idx_customer` (`customer_id`, `deleted`),
  KEY `idx_aps` (`is_auto_aps`, `deleted`, `aps_idx`, `id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_as_cs COMMENT='往来单位模块：加工厂扩展资料';
-- handover_point：1裁床、2裁片加工、3车缝、4外发加工、5尾部、7洗水、8成衣外购；新选限 2、4、7、8，1、3、5 可保留旧导入或历史值，显示名可配置。
-- is_auto_aps：0不参与、1参与。
-- is_gen_customer、send_refuse、return_refuse、is_material、is_group_schedule、is_factory_schedule：0否、1是。
-- outsource_type：0 CMT、1 FOB。
-- deleted：0有效、1已删除。

CREATE TABLE `partner_supplier` (
  `id` bigint(20) unsigned NOT NULL COMMENT '往来单位档案 ID',
  `supplier_type` tinyint unsigned DEFAULT NULL COMMENT '供应商类型',
  `supplier_category` varchar(100) DEFAULT NULL COMMENT '供应商分类字典值',
  `sort_order` int unsigned DEFAULT NULL COMMENT '档案排序号',
  `name_en` varchar(500) DEFAULT NULL COMMENT '英文名',
  `name_tw` varchar(500) DEFAULT NULL COMMENT '繁体中文名',
  `name_vi` varchar(500) DEFAULT NULL COMMENT '越南语名',
  `name_ja` varchar(500) DEFAULT NULL COMMENT '日文名',
  `purchase_period` decimal(8,2) unsigned DEFAULT NULL COMMENT '购置期',
  `delivery_type` varchar(100) DEFAULT NULL COMMENT '交货方式',
  `delivery_cycle` varchar(50) DEFAULT NULL COMMENT '交货周期',
  `minimum_order_quantity` varchar(50) DEFAULT NULL COMMENT '起订量',
  `place_origin` varchar(150) DEFAULT NULL COMMENT '产地',
  `merchandiser_user_code` varchar(50) DEFAULT NULL COMMENT '跟单人工号',
  `merchandiser_nick_name` varchar(100) DEFAULT NULL COMMENT '跟单人昵称',
  `is_specified` tinyint unsigned NOT NULL DEFAULT 0 COMMENT '指定供应商标志',
  `is_provider_barcode` tinyint unsigned NOT NULL DEFAULT 0 COMMENT '供应商条码绑定标志',
  `bind_type` tinyint unsigned DEFAULT 1 COMMENT '条码绑定方向',
  `voucher_subject_id` bigint(20) unsigned DEFAULT NULL COMMENT '凭证科目 ID',
  `pay_unit` varchar(100) DEFAULT NULL COMMENT '付款方',
  `bank_code` varchar(50) DEFAULT NULL COMMENT '银行代码',
  `bank_number` varchar(50) DEFAULT NULL COMMENT '开户行行号',
  `enterprise_tax_number` varchar(100) DEFAULT NULL COMMENT '企业税号',
  `taxpayer_number` varchar(100) DEFAULT NULL COMMENT '纳税人识别号',
  `tax_credit_evaluation` varchar(2) DEFAULT NULL COMMENT '纳税信用评估',
  `csp_vs_ps_consistency` tinyint unsigned NOT NULL DEFAULT 0 COMMENT '合同签约主体与生产场地是否一致',
  `is_specify` varchar(50) DEFAULT NULL COMMENT '是否指定评估字典值',
  `development_capability` varchar(50) DEFAULT NULL COMMENT '开发能力',
  `cooperation_degree` varchar(50) DEFAULT NULL COMMENT '配合度',
  `quality_grade` json NOT NULL DEFAULT (JSON_ARRAY()) COMMENT '品质等级',
  `price_tier` json NOT NULL DEFAULT (JSON_ARRAY()) COMMENT '价格档位',
  `score` decimal(10,2) unsigned DEFAULT NULL COMMENT '评分',
  `grade` varchar(50) DEFAULT NULL COMMENT '等级',
  `attachment_file_id` bigint(20) unsigned DEFAULT NULL COMMENT '基本信息附件文件 ID',
  `check_state` tinyint unsigned NOT NULL DEFAULT 0 COMMENT '档案审核状态',
  `check_by` bigint(20) unsigned DEFAULT NULL COMMENT '审核人 ID',
  `check_time` datetime DEFAULT NULL COMMENT '审核时间',
  `finance_state` tinyint unsigned NOT NULL DEFAULT 0 COMMENT '财务审核状态',
  `finance_name` varchar(100) DEFAULT NULL COMMENT '财务审核人姓名',
  `finance_time` datetime DEFAULT NULL COMMENT '财务审核时间',
  `files_state` tinyint unsigned NOT NULL DEFAULT 0 COMMENT '附件列表审核状态',
  `files_name` varchar(100) DEFAULT NULL COMMENT '附件列表审核人姓名',
  `files_time` datetime DEFAULT NULL COMMENT '附件列表审核时间',
  `extend_str4` varchar(100) DEFAULT NULL COMMENT '文本备用字段4',
  `extend_str5` varchar(100) DEFAULT NULL COMMENT '文本备用字段5',
  `extend_str6` varchar(100) DEFAULT NULL COMMENT '文本备用字段6',
  `extend_str7` varchar(100) DEFAULT NULL COMMENT '文本备用字段7',
  `extend_str8` varchar(100) DEFAULT NULL COMMENT '文本备用字段8',
  `extend_str9` varchar(100) DEFAULT NULL COMMENT '文本备用字段9',
  `extend_str10` varchar(100) DEFAULT NULL COMMENT '文本备用字段10',
  `extend_str11` varchar(100) DEFAULT NULL COMMENT '文本备用字段11',
  `extend_str12` varchar(100) DEFAULT NULL COMMENT '文本备用字段12',
  `extend_str13` varchar(100) DEFAULT NULL COMMENT '文本备用字段13',
  `extend_str14` varchar(100) DEFAULT NULL COMMENT '文本备用字段14',
  `extend_str15` varchar(100) DEFAULT NULL COMMENT '文本备用字段15',
  `extend_num1` decimal(16,4) DEFAULT NULL COMMENT '数字备用字段1',
  `extend_num2` decimal(16,4) DEFAULT NULL COMMENT '数字备用字段2',
  `extend_num3` decimal(16,4) DEFAULT NULL COMMENT '数字备用字段3',
  `extend_num4` decimal(16,4) DEFAULT NULL COMMENT '数字备用字段4',
  `extend_num5` decimal(16,4) DEFAULT NULL COMMENT '数字备用字段5',
  `extend_num6` decimal(16,4) DEFAULT NULL COMMENT '数字备用字段6',
  `extend_num7` decimal(16,4) DEFAULT NULL COMMENT '数字备用字段7',
  `extend_num8` decimal(16,4) DEFAULT NULL COMMENT '数字备用字段8',
  `extend_num9` decimal(16,4) DEFAULT NULL COMMENT '数字备用字段9',
  `extend_num10` decimal(16,4) DEFAULT NULL COMMENT '数字备用字段10',
  `extend_date1` date DEFAULT NULL COMMENT '日期备用字段1',
  `extend_date2` date DEFAULT NULL COMMENT '日期备用字段2',
  `extend_date3` date DEFAULT NULL COMMENT '日期备用字段3',
  `extend_date4` date DEFAULT NULL COMMENT '日期备用字段4',
  `extend_date5` date DEFAULT NULL COMMENT '日期备用字段5',
  `active_tax_number` varchar(100) GENERATED ALWAYS AS (IF(deleted = 0, NULLIF(TRIM(enterprise_tax_number), ''), NULL)) STORED COMMENT '有效企业税号',
  `version` int unsigned NOT NULL DEFAULT 0 COMMENT '乐观锁版本号',
  `deleted` tinyint unsigned NOT NULL DEFAULT 0 COMMENT '删除状态',
  `create_by` bigint(20) unsigned NOT NULL DEFAULT 0 COMMENT '创建人',
  `create_time` datetime NOT NULL COMMENT '创建时间',
  `update_by` bigint(20) unsigned NOT NULL DEFAULT 0 COMMENT '更新人',
  `update_time` datetime DEFAULT NULL COMMENT '更新时间',
  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_tax_number` (`active_tax_number`),
  KEY `idx_supplier_type` (`supplier_type`, `deleted`, `supplier_category`),
  KEY `idx_review` (`check_state`, `finance_state`, `deleted`, `sort_order`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_as_cs COMMENT='往来单位模块：供应商扩展资料';
-- supplier_type：1面料、2辅料、3全部；新建必填。
-- is_specified、is_provider_barcode、csp_vs_ps_consistency：0否、1是。
-- bind_type：1入库、2出库。
-- tax_credit_evaluation：A、B、C、D、E、M，按页面等级代码保存。
-- check_state、finance_state、files_state：0未审核、1已审核。
-- deleted：0有效、1已删除。

CREATE TABLE `partner_archive_category` (
  `id` bigint(20) unsigned NOT NULL COMMENT '主键 ID',
  `archive_id` bigint(20) unsigned NOT NULL COMMENT '档案 ID',
  `category_id` bigint(20) unsigned NOT NULL COMMENT '分类 ID',
  `sort_order` int unsigned NOT NULL COMMENT '选择顺序',
  `version` int unsigned NOT NULL DEFAULT 0 COMMENT '乐观锁版本号',
  `deleted` tinyint unsigned NOT NULL DEFAULT 0 COMMENT '删除状态',
  `create_by` bigint(20) unsigned NOT NULL DEFAULT 0 COMMENT '创建人',
  `create_time` datetime NOT NULL COMMENT '创建时间',
  `update_by` bigint(20) unsigned NOT NULL DEFAULT 0 COMMENT '更新人',
  `update_time` datetime DEFAULT NULL COMMENT '更新时间',
  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_archive_category` (`archive_id`, `category_id`),
  KEY `idx_category` (`category_id`, `deleted`, `archive_id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_as_cs COMMENT='往来单位模块：档案分类关系';
-- deleted：0有效、1已删除。

CREATE TABLE `partner_factory_type` (
  `id` bigint(20) unsigned NOT NULL COMMENT '主键 ID',
  `factory_id` bigint(20) unsigned NOT NULL COMMENT '加工厂 ID',
  `type_id` bigint(20) unsigned NOT NULL COMMENT '加工类型字典项 ID',
  `sort_order` int unsigned NOT NULL COMMENT '选择顺序',
  `version` int unsigned NOT NULL DEFAULT 0 COMMENT '乐观锁版本号',
  `deleted` tinyint unsigned NOT NULL DEFAULT 0 COMMENT '删除状态',
  `create_by` bigint(20) unsigned NOT NULL DEFAULT 0 COMMENT '创建人',
  `create_time` datetime NOT NULL COMMENT '创建时间',
  `update_by` bigint(20) unsigned NOT NULL DEFAULT 0 COMMENT '更新人',
  `update_time` datetime DEFAULT NULL COMMENT '更新时间',
  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_factory_type` (`factory_id`, `type_id`),
  KEY `idx_type` (`type_id`, `deleted`, `factory_id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_as_cs COMMENT='往来单位模块：加工厂加工类型关系';
-- deleted：0有效、1已删除。

CREATE TABLE `partner_factory_node` (
  `id` bigint(20) unsigned NOT NULL COMMENT '主键 ID',
  `factory_id` bigint(20) unsigned NOT NULL COMMENT '加工厂 ID',
  `node_id` bigint(20) unsigned NOT NULL COMMENT '生产节点 ID',
  `version` int unsigned NOT NULL DEFAULT 0 COMMENT '乐观锁版本号',
  `deleted` tinyint unsigned NOT NULL DEFAULT 0 COMMENT '删除状态',
  `create_by` bigint(20) unsigned NOT NULL DEFAULT 0 COMMENT '创建人',
  `create_time` datetime NOT NULL COMMENT '创建时间',
  `update_by` bigint(20) unsigned NOT NULL DEFAULT 0 COMMENT '更新人',
  `update_time` datetime DEFAULT NULL COMMENT '更新时间',
  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_factory_node` (`factory_id`, `node_id`),
  KEY `idx_node` (`node_id`, `deleted`, `factory_id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_as_cs COMMENT='往来单位模块：加工厂生产节点关系';
-- deleted：0有效、1已删除。

CREATE TABLE `partner_factory_line` (
  `id` bigint(20) unsigned NOT NULL COMMENT '主键 ID',
  `factory_id` bigint(20) unsigned NOT NULL COMMENT '加工厂 ID',
  `sort_order` int unsigned DEFAULT NULL COMMENT '序号',
  `factory_premises` varchar(100) NOT NULL COMMENT '厂区',
  `group_name` varchar(100) NOT NULL COMMENT '组别',
  `people_qty` int unsigned DEFAULT NULL COMMENT '人数',
  `default_working_hours` decimal(16,2) unsigned DEFAULT NULL COMMENT '默认工时',
  `default_days` decimal(16,2) unsigned DEFAULT NULL COMMENT '默认天数',
  `default_attendance_rate` decimal(16,2) unsigned DEFAULT NULL COMMENT '默认出勤率',
  `average_efficiency` decimal(16,2) unsigned DEFAULT NULL COMMENT '平均效率',
  `remark` varchar(500) DEFAULT NULL COMMENT '备注',
  `version` int unsigned NOT NULL DEFAULT 0 COMMENT '乐观锁版本号',
  `deleted` tinyint unsigned NOT NULL DEFAULT 0 COMMENT '删除状态',
  `create_by` bigint(20) unsigned NOT NULL DEFAULT 0 COMMENT '创建人',
  `create_time` datetime NOT NULL COMMENT '创建时间',
  `update_by` bigint(20) unsigned NOT NULL DEFAULT 0 COMMENT '更新人',
  `update_time` datetime DEFAULT NULL COMMENT '更新时间',
  PRIMARY KEY (`id`),
  KEY `idx_factory_sort` (`factory_id`, `deleted`, `sort_order`, `create_time` DESC)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_as_cs COMMENT='往来单位模块：加工厂生产线';
-- deleted：0有效、1已删除。

CREATE TABLE `partner_supplier_pay_type` (
  `id` bigint(20) unsigned NOT NULL COMMENT '主键 ID',
  `supplier_id` bigint(20) unsigned NOT NULL COMMENT '供应商 ID',
  `sort_order` int unsigned DEFAULT NULL COMMENT '序号',
  `name` varchar(100) NOT NULL COMMENT '付款方式名称',
  `is_default` tinyint unsigned NOT NULL DEFAULT 0 COMMENT '默认标志',
  `remark` varchar(500) DEFAULT NULL COMMENT '付款备注',
  `version` int unsigned NOT NULL DEFAULT 0 COMMENT '乐观锁版本号',
  `deleted` tinyint unsigned NOT NULL DEFAULT 0 COMMENT '删除状态',
  `create_by` bigint(20) unsigned NOT NULL DEFAULT 0 COMMENT '创建人',
  `create_time` datetime NOT NULL COMMENT '创建时间',
  `update_by` bigint(20) unsigned NOT NULL DEFAULT 0 COMMENT '更新人',
  `update_time` datetime DEFAULT NULL COMMENT '更新时间',
  PRIMARY KEY (`id`),
  KEY `idx_supplier_sort` (`supplier_id`, `deleted`, `sort_order`, `create_time` DESC),
  KEY `idx_supplier_name` (`supplier_id`, `deleted`, `name`, `is_default` DESC, `sort_order`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_as_cs COMMENT='往来单位模块：供应商付款方式明细';
-- is_default：0非默认、1默认。
-- deleted：0有效、1已删除。

CREATE TABLE `partner_supplier_certificate` (
  `id` bigint(20) unsigned NOT NULL COMMENT '主键 ID',
  `supplier_id` bigint(20) unsigned NOT NULL COMMENT '供应商 ID',
  `certificate` varchar(255) NOT NULL COMMENT '证书选项值',
  `sort_order` int unsigned NOT NULL COMMENT '选择顺序',
  `version` int unsigned NOT NULL DEFAULT 0 COMMENT '乐观锁版本号',
  `deleted` tinyint unsigned NOT NULL DEFAULT 0 COMMENT '删除状态',
  `create_by` bigint(20) unsigned NOT NULL DEFAULT 0 COMMENT '创建人',
  `create_time` datetime NOT NULL COMMENT '创建时间',
  `update_by` bigint(20) unsigned NOT NULL DEFAULT 0 COMMENT '更新人',
  `update_time` datetime DEFAULT NULL COMMENT '更新时间',
  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_supplier_certificate` (`supplier_id`, `certificate`),
  KEY `idx_certificate` (`certificate`, `deleted`, `supplier_id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_as_cs COMMENT='往来单位模块：供应商证书关联';
-- deleted：0有效、1已删除。

CREATE TABLE `partner_dispatch` (
  `id` bigint(20) unsigned NOT NULL COMMENT '主键 ID',
  `archive_id` bigint(20) unsigned NOT NULL COMMENT '发送方档案 ID',
  `target_tenant_id` varchar(100) NOT NULL COMMENT '接收企业标识',
  `target_tenant_name` varchar(160) DEFAULT NULL COMMENT '接收企业名称',
  `send_time` datetime NOT NULL COMMENT '下发时间',
  `send_by` bigint(20) unsigned DEFAULT NULL COMMENT '下发人 ID',
  `send_name` varchar(100) DEFAULT NULL COMMENT '下发人姓名',
  `send_state` tinyint unsigned NOT NULL COMMENT '下发结果',
  `remark` text DEFAULT NULL COMMENT '下发说明',
  `version` int unsigned NOT NULL DEFAULT 0 COMMENT '乐观锁版本号',
  `deleted` tinyint unsigned NOT NULL DEFAULT 0 COMMENT '删除状态',
  `create_by` bigint(20) unsigned NOT NULL DEFAULT 0 COMMENT '创建人',
  `create_time` datetime NOT NULL COMMENT '创建时间',
  `update_by` bigint(20) unsigned NOT NULL DEFAULT 0 COMMENT '更新人',
  `update_time` datetime DEFAULT NULL COMMENT '更新时间',
  PRIMARY KEY (`id`),
  KEY `idx_archive_history` (`archive_id`, `deleted`, `send_time` DESC, `id` DESC),
  KEY `idx_target` (`archive_id`, `target_tenant_id`, `deleted`, `send_state`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_as_cs COMMENT='往来单位模块：档案下发历史';
-- send_state：0未下发、1成功、2失败。
-- deleted：0有效、1已删除。

CREATE TABLE `partner_bank` (
  `id` bigint(20) unsigned NOT NULL COMMENT '主键 ID',
  `bank_name` varchar(160) NOT NULL COMMENT '开户银行名称',
  `bank_code` varchar(50) DEFAULT NULL COMMENT '银行代码',
  `bank_number` varchar(50) DEFAULT NULL COMMENT '开户行行号',
  `version` int unsigned NOT NULL DEFAULT 0 COMMENT '乐观锁版本号',
  `deleted` tinyint unsigned NOT NULL DEFAULT 0 COMMENT '删除状态',
  `create_by` bigint(20) unsigned NOT NULL DEFAULT 0 COMMENT '创建人',
  `create_time` datetime NOT NULL COMMENT '创建时间',
  `update_by` bigint(20) unsigned NOT NULL DEFAULT 0 COMMENT '更新人',
  `update_time` datetime DEFAULT NULL COMMENT '更新时间',
  PRIMARY KEY (`id`),
  KEY `idx_code` (`bank_code`, `bank_number`),
  KEY `idx_name` (`bank_name`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_as_cs COMMENT='往来单位模块：银行目录';
-- deleted：0有效、1已删除。

CREATE TABLE `partner_account` (
  `id` bigint(20) unsigned NOT NULL COMMENT '主键 ID',
  `archive_id` bigint(20) unsigned NOT NULL COMMENT '档案 ID',
  `payee` varchar(160) NOT NULL COMMENT '收款方名称',
  `bank_id` bigint(20) unsigned DEFAULT NULL COMMENT '所选银行目录 ID',
  `bank_name` varchar(160) NOT NULL COMMENT '开户银行',
  `bank_code` varchar(50) DEFAULT NULL COMMENT '银行代码',
  `bank_number` varchar(50) DEFAULT NULL COMMENT '开户行行号',
  `bank_account` varchar(100) NOT NULL COMMENT '银行账号',
  `account_type` tinyint unsigned NOT NULL COMMENT '账户性质',
  `status` tinyint unsigned NOT NULL DEFAULT 0 COMMENT '账户状态',
  `taxpayer_number` varchar(100) DEFAULT NULL COMMENT '纳税人识别号',
  `address` varchar(255) DEFAULT NULL COMMENT '开票地址',
  `phone` varchar(64) DEFAULT NULL COMMENT '开票电话',
  `swift_code` varchar(50) DEFAULT NULL COMMENT '银行国际交易代码',
  `remark` varchar(500) DEFAULT NULL COMMENT '备注',
  `erp_id` varchar(100) DEFAULT NULL COMMENT '外部系统 ID',
  `source_tenant_id` varchar(64) DEFAULT NULL COMMENT '来源企业标识',
  `source_id` varchar(100) DEFAULT NULL COMMENT '来源记录标识',
  `external_sync` tinyint unsigned NOT NULL DEFAULT 0 COMMENT '外部同步标志',
  `version` int unsigned NOT NULL DEFAULT 0 COMMENT '乐观锁版本号',
  `deleted` tinyint unsigned NOT NULL DEFAULT 0 COMMENT '删除状态',
  `create_by` bigint(20) unsigned NOT NULL DEFAULT 0 COMMENT '创建人',
  `create_time` datetime NOT NULL COMMENT '创建时间',
  `update_by` bigint(20) unsigned NOT NULL DEFAULT 0 COMMENT '更新人',
  `update_time` datetime DEFAULT NULL COMMENT '更新时间',
  PRIMARY KEY (`id`),
  KEY `idx_archive` (`archive_id`, `deleted`, `status`, `create_time`),
  KEY `idx_bank` (`bank_id`, `deleted`),
  KEY `idx_account` (`archive_id`, `bank_account`),
  UNIQUE KEY `uk_source` (`source_tenant_id`, `source_id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_as_cs COMMENT='往来单位模块：收款账户';
-- account_type：1私账、2公账。
-- status：0停用、1启用。
-- external_sync：0本地维护、1外部同步。
-- deleted：0有效、1已删除。

CREATE TABLE `partner_signatory` (
  `id` bigint(20) unsigned NOT NULL COMMENT '主键 ID',
  `code` varchar(64) NOT NULL COMMENT '编码',
  `name` varchar(160) NOT NULL COMMENT '甲方公司名称',
  `short_name` varchar(100) NOT NULL COMMENT '甲方公司简称',
  `address` varchar(500) DEFAULT NULL COMMENT '公司地址',
  `oa_factory_id` varchar(50) DEFAULT NULL COMMENT '框架协议 OA 工厂标识',
  `tenant_codes` json NOT NULL DEFAULT (JSON_ARRAY()) COMMENT '协议下发目标企业编码列表',
  `contact_name` varchar(100) DEFAULT NULL COMMENT '联系人',
  `phone` varchar(64) DEFAULT NULL COMMENT '联系电话',
  `status` tinyint unsigned NOT NULL DEFAULT 1 COMMENT '启停状态',
  `version` int unsigned NOT NULL DEFAULT 0 COMMENT '乐观锁版本号',
  `deleted` tinyint unsigned NOT NULL DEFAULT 0 COMMENT '删除状态',
  `create_by` bigint(20) unsigned NOT NULL DEFAULT 0 COMMENT '创建人',
  `create_time` datetime NOT NULL COMMENT '创建时间',
  `update_by` bigint(20) unsigned NOT NULL DEFAULT 0 COMMENT '更新人',
  `update_time` datetime DEFAULT NULL COMMENT '更新时间',
  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_code` (`code`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_as_cs COMMENT='往来单位模块：签约主体';
-- status：0停用、1启用。
-- deleted：0有效、1已删除。

CREATE TABLE `partner_agreement_layout` (
  `id` bigint(20) unsigned NOT NULL COMMENT '主键 ID',
  `code` varchar(64) NOT NULL COMMENT '编码',
  `revision` int unsigned NOT NULL COMMENT '版次',
  `name` varchar(160) NOT NULL COMMENT '版式名称',
  `design_content` mediumtext NOT NULL COMMENT '打印版式内容',
  `status` tinyint unsigned NOT NULL DEFAULT 1 COMMENT '启停状态',
  `version` int unsigned NOT NULL DEFAULT 0 COMMENT '乐观锁版本号',
  `deleted` tinyint unsigned NOT NULL DEFAULT 0 COMMENT '删除状态',
  `create_by` bigint(20) unsigned NOT NULL DEFAULT 0 COMMENT '创建人',
  `create_time` datetime NOT NULL COMMENT '创建时间',
  `update_by` bigint(20) unsigned NOT NULL DEFAULT 0 COMMENT '更新人',
  `update_time` datetime DEFAULT NULL COMMENT '更新时间',
  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_revision` (`code`, `revision`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_as_cs COMMENT='往来单位模块：协议打印版式';
-- status：0停用、1启用。
-- deleted：0有效、1已删除。

CREATE TABLE `partner_agreement_rule` (
  `id` bigint(20) unsigned NOT NULL COMMENT '主键 ID',
  `agreement_type` varchar(100) NOT NULL COMMENT '协议类型',
  `pay_type_id` bigint(20) unsigned NOT NULL COMMENT '付款方式字典项 ID',
  `status` tinyint unsigned NOT NULL DEFAULT 1 COMMENT '启停状态',
  `source_tenant_id` varchar(64) DEFAULT NULL COMMENT '来源企业标识',
  `source_id` varchar(100) DEFAULT NULL COMMENT '来源记录标识',
  `version` int unsigned NOT NULL DEFAULT 0 COMMENT '乐观锁版本号',
  `deleted` tinyint unsigned NOT NULL DEFAULT 0 COMMENT '删除状态',
  `create_by` bigint(20) unsigned NOT NULL DEFAULT 0 COMMENT '创建人',
  `create_time` datetime NOT NULL COMMENT '创建时间',
  `update_by` bigint(20) unsigned NOT NULL DEFAULT 0 COMMENT '更新人',
  `update_time` datetime DEFAULT NULL COMMENT '更新时间',
  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_type_pay` (`agreement_type`, `pay_type_id`),
  UNIQUE KEY `uk_source` (`source_tenant_id`, `source_id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_as_cs COMMENT='往来单位模块：框架协议规则';
-- agreement_type：KWTJG委托加工、KCLCG材料采购、KSBCG设备采购、KMJJG模具加工。
-- status：0停用、1启用。
-- deleted：0有效、1已删除。

CREATE TABLE `partner_clause` (
  `id` bigint(20) unsigned NOT NULL COMMENT '主键 ID',
  `rule_id` bigint(20) unsigned DEFAULT NULL COMMENT '所属规则 ID',
  `agreement_id` bigint(20) unsigned DEFAULT NULL COMMENT '所属协议 ID',
  `sort_order` int unsigned NOT NULL DEFAULT 0 COMMENT '排序号',
  `title` varchar(255) NOT NULL COMMENT '前标题',
  `input_type` varchar(16) NOT NULL COMMENT '输入类型',
  `input_value` varchar(1000) DEFAULT NULL COMMENT '条款值',
  `suffix` varchar(255) DEFAULT NULL COMMENT '后标题',
  `source_id` varchar(100) DEFAULT NULL COMMENT '来源明细行标识',
  `active_sort_order` int unsigned GENERATED ALWAYS AS (IF(deleted = 0, sort_order, NULL)) STORED COMMENT '有效条款序号',
  `version` int unsigned NOT NULL DEFAULT 0 COMMENT '乐观锁版本号',
  `deleted` tinyint unsigned NOT NULL DEFAULT 0 COMMENT '删除状态',
  `create_by` bigint(20) unsigned NOT NULL DEFAULT 0 COMMENT '创建人',
  `create_time` datetime NOT NULL COMMENT '创建时间',
  `update_by` bigint(20) unsigned NOT NULL DEFAULT 0 COMMENT '更新人',
  `update_time` datetime DEFAULT NULL COMMENT '更新时间',
  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_rule_order` (`rule_id`, `active_sort_order`),
  UNIQUE KEY `uk_agreement_order` (`agreement_id`, `active_sort_order`),
  UNIQUE KEY `uk_rule_source` (`rule_id`, `source_id`),
  UNIQUE KEY `uk_agreement_source` (`agreement_id`, `source_id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_as_cs COMMENT='往来单位模块：规则及协议条款';
-- input_type：text文本、date日期。
-- deleted：0有效、1已删除。

CREATE TABLE `partner_rule_layout` (
  `id` bigint(20) unsigned NOT NULL COMMENT '主键 ID',
  `rule_id` bigint(20) unsigned NOT NULL COMMENT '协议规则 ID',
  `layout_id` bigint(20) unsigned NOT NULL COMMENT '版式版本 ID',
  `version` int unsigned NOT NULL DEFAULT 0 COMMENT '乐观锁版本号',
  `deleted` tinyint unsigned NOT NULL DEFAULT 0 COMMENT '删除状态',
  `create_by` bigint(20) unsigned NOT NULL DEFAULT 0 COMMENT '创建人',
  `create_time` datetime NOT NULL COMMENT '创建时间',
  `update_by` bigint(20) unsigned NOT NULL DEFAULT 0 COMMENT '更新人',
  `update_time` datetime DEFAULT NULL COMMENT '更新时间',
  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_rule_layout` (`rule_id`, `layout_id`),
  KEY `idx_layout` (`layout_id`, `deleted`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_as_cs COMMENT='往来单位模块：规则可用版式';
-- deleted：0有效、1已删除。

CREATE TABLE `partner_agreement` (
  `id` bigint(20) unsigned NOT NULL COMMENT '主键 ID',
  `archive_id` bigint(20) unsigned NOT NULL COMMENT '档案 ID',
  `code` varchar(100) NOT NULL COMMENT '协议编号',
  `name` varchar(160) DEFAULT NULL COMMENT '协议名称',
  `agreement_type` varchar(100) NOT NULL COMMENT '签约协议类型',
  `pay_type_id` bigint(20) unsigned NOT NULL COMMENT '签约付款方式字典项 ID',
  `mate_type` tinyint unsigned DEFAULT NULL COMMENT '协议适用物料类型',
  `rule_id` bigint(20) unsigned DEFAULT NULL COMMENT '采用的协议规则 ID',
  `layout_id` bigint(20) unsigned NOT NULL COMMENT '选用的打印版式版本 ID',
  `begin_date` datetime DEFAULT NULL COMMENT '协议开始日期',
  `end_date` datetime DEFAULT NULL COMMENT '协议结束日期',
  `status` tinyint unsigned NOT NULL DEFAULT 0 COMMENT '协议状态',
  `oa_bill_no` varchar(100) DEFAULT NULL COMMENT 'OA 单号',
  `erp_id` varchar(100) DEFAULT NULL COMMENT '外部系统 ID',
  `check_by` bigint(20) unsigned DEFAULT NULL COMMENT '业务审核人 ID',
  `check_time` datetime DEFAULT NULL COMMENT '业务审核时间',
  `finance_time` datetime DEFAULT NULL COMMENT '财审时间',
  `finance_remark` varchar(500) DEFAULT NULL COMMENT '财审意见',
  `source_tenant_id` varchar(64) DEFAULT NULL COMMENT '来源企业标识',
  `source_id` varchar(100) DEFAULT NULL COMMENT '来源记录标识',
  `remark` varchar(500) DEFAULT NULL COMMENT '备注',
  `active_name` varchar(160) GENERATED ALWAYS AS (IF(deleted = 0, TRIM(name), NULL)) STORED COMMENT '未删除协议的查重名称',
  `version` int unsigned NOT NULL DEFAULT 0 COMMENT '乐观锁版本号',
  `deleted` tinyint unsigned NOT NULL DEFAULT 0 COMMENT '删除状态',
  `create_by` bigint(20) unsigned NOT NULL DEFAULT 0 COMMENT '创建人',
  `create_time` datetime NOT NULL COMMENT '创建时间',
  `update_by` bigint(20) unsigned NOT NULL DEFAULT 0 COMMENT '更新人',
  `update_time` datetime DEFAULT NULL COMMENT '更新时间',
  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_code` (`code`),
  UNIQUE KEY `uk_oa` (`oa_bill_no`),
  KEY `idx_valid` (`archive_id`, `deleted`, `status`, `end_date`, `begin_date`),
  UNIQUE KEY `uk_name` (`active_name`),
  UNIQUE KEY `uk_source` (`source_tenant_id`, `source_id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_as_cs COMMENT='往来单位模块：框架协议';
-- agreement_type：KWTJG委托加工、KCLCG材料采购、KSBCG设备采购、KMJJG模具加工。
-- mate_type：1面料、2辅料、3面辅料；材料采购协议必填。
-- status：0未审、1已审、2财审、3终止、4回退。
-- deleted：0有效、1已删除。

CREATE TABLE `partner_agreement_signatory` (
  `id` bigint(20) unsigned NOT NULL COMMENT '主键 ID',
  `agreement_id` bigint(20) unsigned NOT NULL COMMENT '协议 ID',
  `signatory_id` bigint(20) unsigned NOT NULL COMMENT '签约主体 ID',
  `version` int unsigned NOT NULL DEFAULT 0 COMMENT '乐观锁版本号',
  `deleted` tinyint unsigned NOT NULL DEFAULT 0 COMMENT '删除状态',
  `create_by` bigint(20) unsigned NOT NULL DEFAULT 0 COMMENT '创建人',
  `create_time` datetime NOT NULL COMMENT '创建时间',
  `update_by` bigint(20) unsigned NOT NULL DEFAULT 0 COMMENT '更新人',
  `update_time` datetime DEFAULT NULL COMMENT '更新时间',
  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_party` (`agreement_id`, `signatory_id`),
  KEY `idx_party` (`signatory_id`, `deleted`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_as_cs COMMENT='往来单位模块：协议甲方';
-- deleted：0有效、1已删除。

CREATE TABLE `partner_account_change` (
  `id` bigint(20) unsigned NOT NULL COMMENT '主键 ID',
  `archive_id` bigint(20) unsigned NOT NULL COMMENT '档案 ID',
  `bill_no` varchar(100) NOT NULL COMMENT '变更单号',
  `fill_date` datetime NOT NULL COMMENT '开单日期',
  `reason` varchar(500) NOT NULL COMMENT '变更原因',
  `status` tinyint unsigned NOT NULL DEFAULT 0 COMMENT '变更状态',
  `oa_bill_no` varchar(100) DEFAULT NULL COMMENT 'OA 单号',
  `erp_id` varchar(100) DEFAULT NULL COMMENT '外部系统 ID',
  `check_by` bigint(20) unsigned DEFAULT NULL COMMENT '业务审核人 ID',
  `check_time` datetime DEFAULT NULL COMMENT '业务审核时间',
  `finance_time` datetime DEFAULT NULL COMMENT '财审时间',
  `finance_remark` varchar(500) DEFAULT NULL COMMENT '财审意见',
  `source_tenant_id` varchar(64) DEFAULT NULL COMMENT '来源企业标识',
  `source_id` varchar(100) DEFAULT NULL COMMENT '来源记录标识',
  `version` int unsigned NOT NULL DEFAULT 0 COMMENT '乐观锁版本号',
  `deleted` tinyint unsigned NOT NULL DEFAULT 0 COMMENT '删除状态',
  `create_by` bigint(20) unsigned NOT NULL DEFAULT 0 COMMENT '创建人',
  `create_time` datetime NOT NULL COMMENT '创建时间',
  `update_by` bigint(20) unsigned NOT NULL DEFAULT 0 COMMENT '更新人',
  `update_time` datetime DEFAULT NULL COMMENT '更新时间',
  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_bill` (`bill_no`),
  UNIQUE KEY `uk_oa` (`oa_bill_no`),
  KEY `idx_archive` (`archive_id`, `deleted`, `status`, `create_time`),
  UNIQUE KEY `uk_source` (`source_tenant_id`, `source_id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_as_cs COMMENT='往来单位模块：账户变更单';
-- status：0未审、1已审、2财审。
-- deleted：0有效、1已删除。

CREATE TABLE `partner_change_item` (
  `id` bigint(20) unsigned NOT NULL COMMENT '主键 ID',
  `change_id` bigint(20) unsigned NOT NULL COMMENT '变更单 ID',
  `item_type` tinyint unsigned NOT NULL COMMENT '变更对象',
  `action_type` tinyint unsigned NOT NULL COMMENT '变更动作',
  `old_account_id` bigint(20) unsigned DEFAULT NULL COMMENT '原账户 ID',
  `new_account_id` bigint(20) unsigned DEFAULT NULL COMMENT '换户生效后的新账户 ID',
  `after_bank_id` bigint(20) unsigned DEFAULT NULL COMMENT '选中的新银行目录 ID',
  `before_name` varchar(160) NOT NULL COMMENT '变更前名称',
  `after_name` varchar(160) NOT NULL COMMENT '变更后名称',
  `before_invoice_tax` decimal(10,4) unsigned DEFAULT NULL COMMENT '变更前票点百分数',
  `after_invoice_tax` decimal(10,4) unsigned DEFAULT NULL COMMENT '变更后票点百分数',
  `before_account` varchar(100) DEFAULT NULL COMMENT '变更前银行账号',
  `after_account` varchar(100) DEFAULT NULL COMMENT '变更后银行账号',
  `before_bank_name` varchar(160) DEFAULT NULL COMMENT '变更前开户银行',
  `after_bank_name` varchar(160) DEFAULT NULL COMMENT '变更后开户银行',
  `before_bank_code` varchar(50) DEFAULT NULL COMMENT '变更前银行代码',
  `after_bank_code` varchar(50) DEFAULT NULL COMMENT '变更后银行代码',
  `before_bank_number` varchar(50) DEFAULT NULL COMMENT '变更前开户行行号',
  `after_bank_number` varchar(50) DEFAULT NULL COMMENT '变更后开户行行号',
  `before_account_type` tinyint unsigned DEFAULT NULL COMMENT '变更前账户性质',
  `after_account_type` tinyint unsigned DEFAULT NULL COMMENT '变更后账户性质',
  `before_enabled` tinyint unsigned DEFAULT NULL COMMENT '变更前启停状态',
  `reason` varchar(500) DEFAULT NULL COMMENT '明细变更原因',
  `source_id` varchar(100) DEFAULT NULL COMMENT '来源明细行标识',
  `archive_change_id` bigint(20) unsigned GENERATED ALWAYS AS (IF(item_type = 1 AND deleted = 0, change_id, NULL)) STORED COMMENT '有效档案变更对应单据 ID',
  `version` int unsigned NOT NULL DEFAULT 0 COMMENT '乐观锁版本号',
  `deleted` tinyint unsigned NOT NULL DEFAULT 0 COMMENT '删除状态',
  `create_by` bigint(20) unsigned NOT NULL DEFAULT 0 COMMENT '创建人',
  `create_time` datetime NOT NULL COMMENT '创建时间',
  `update_by` bigint(20) unsigned NOT NULL DEFAULT 0 COMMENT '更新人',
  `update_time` datetime DEFAULT NULL COMMENT '更新时间',
  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_archive_change` (`archive_change_id`),
  KEY `idx_change_items` (`change_id`, `deleted`, `create_time` DESC),
  KEY `idx_old` (`old_account_id`, `deleted`),
  UNIQUE KEY `uk_new` (`new_account_id`),
  UNIQUE KEY `uk_change_source` (`change_id`, `source_id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_as_cs COMMENT='往来单位模块：变更明细';
-- item_type：1档案、2收款账户。
-- action_type：1启用原户、2修改档案或换户、3停用原户。
-- before_account_type：1私账、2公账。
-- after_account_type：1私账、2公账。
-- before_enabled：0停用、1启用。
-- deleted：0有效、1已删除。

CREATE TABLE `partner_change_agreement` (
  `id` bigint(20) unsigned NOT NULL COMMENT '主键 ID',
  `change_id` bigint(20) unsigned NOT NULL COMMENT '变更单 ID',
  `agreement_id` bigint(20) unsigned NOT NULL COMMENT '协议 ID',
  `agreement_code` varchar(100) NOT NULL COMMENT '登记协议编号',
  `version` int unsigned NOT NULL DEFAULT 0 COMMENT '乐观锁版本号',
  `deleted` tinyint unsigned NOT NULL DEFAULT 0 COMMENT '删除状态',
  `create_by` bigint(20) unsigned NOT NULL DEFAULT 0 COMMENT '创建人',
  `create_time` datetime NOT NULL COMMENT '创建时间',
  `update_by` bigint(20) unsigned NOT NULL DEFAULT 0 COMMENT '更新人',
  `update_time` datetime DEFAULT NULL COMMENT '更新时间',
  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_change_agreement` (`change_id`, `agreement_id`),
  KEY `idx_agreement` (`agreement_id`, `deleted`),
  KEY `idx_agreement_code` (`agreement_code`, `deleted`, `change_id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_as_cs COMMENT='往来单位模块：变更关联协议';
-- deleted：0有效、1已删除。

CREATE TABLE `partner_change_signatory` (
  `id` bigint(20) unsigned NOT NULL COMMENT '主键 ID',
  `change_id` bigint(20) unsigned NOT NULL COMMENT '变更单 ID',
  `signatory_id` bigint(20) unsigned NOT NULL COMMENT '签约主体 ID',
  `name` varchar(160) NOT NULL COMMENT '登记甲方全称',
  `short_name` varchar(100) DEFAULT NULL COMMENT '登记甲方简称',
  `version` int unsigned NOT NULL DEFAULT 0 COMMENT '乐观锁版本号',
  `deleted` tinyint unsigned NOT NULL DEFAULT 0 COMMENT '删除状态',
  `create_by` bigint(20) unsigned NOT NULL DEFAULT 0 COMMENT '创建人',
  `create_time` datetime NOT NULL COMMENT '创建时间',
  `update_by` bigint(20) unsigned NOT NULL DEFAULT 0 COMMENT '更新人',
  `update_time` datetime DEFAULT NULL COMMENT '更新时间',
  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_change_signatory` (`change_id`, `signatory_id`),
  KEY `idx_signatory` (`signatory_id`, `deleted`, `change_id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_as_cs COMMENT='往来单位模块：变更单登记甲方';
-- deleted：0有效、1已删除。

CREATE TABLE `partner_change_print` (
  `id` bigint(20) unsigned NOT NULL COMMENT '主键 ID',
  `change_id` bigint(20) unsigned NOT NULL COMMENT '变更单 ID',
  `agreement_id` bigint(20) unsigned NOT NULL COMMENT '框架协议 ID',
  `signatory_id` bigint(20) unsigned NOT NULL COMMENT '签约主体 ID',
  `party_a` varchar(160) NOT NULL COMMENT '甲方名称',
  `party_a_short` varchar(100) DEFAULT NULL COMMENT '甲方简称',
  `party_b` varchar(160) NOT NULL COMMENT '乙方名称',
  `party_b_short` varchar(100) DEFAULT NULL COMMENT '乙方简称',
  `agreement_code` varchar(100) NOT NULL COMMENT '原协议编号',
  `agreement_name` varchar(160) NOT NULL COMMENT '原协议打印名称',
  `before_content` mediumtext NOT NULL COMMENT '变更前打印内容',
  `after_content` mediumtext NOT NULL COMMENT '变更后打印内容',
  `version` int unsigned NOT NULL DEFAULT 0 COMMENT '乐观锁版本号',
  `deleted` tinyint unsigned NOT NULL DEFAULT 0 COMMENT '删除状态',
  `create_by` bigint(20) unsigned NOT NULL DEFAULT 0 COMMENT '创建人',
  `create_time` datetime NOT NULL COMMENT '创建时间',
  `update_by` bigint(20) unsigned NOT NULL DEFAULT 0 COMMENT '更新人',
  `update_time` datetime DEFAULT NULL COMMENT '更新时间',
  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_print` (`change_id`, `agreement_id`, `signatory_id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_as_cs COMMENT='往来单位模块：补充协议打印资料';
-- deleted：0有效、1已删除。

CREATE TABLE `partner_attachment` (
  `id` bigint(20) unsigned NOT NULL COMMENT '主键 ID',
  `supplier_id` bigint(20) unsigned DEFAULT NULL COMMENT '所属供应商 ID',
  `agreement_id` bigint(20) unsigned DEFAULT NULL COMMENT '所属协议 ID',
  `change_id` bigint(20) unsigned DEFAULT NULL COMMENT '所属变更单 ID',
  `name` varchar(160) DEFAULT NULL COMMENT '登记名称',
  `file_id` bigint(20) unsigned DEFAULT NULL COMMENT '公共文件 ID',
  `file_type` tinyint unsigned NOT NULL COMMENT '附件类别',
  `sort_order` int unsigned DEFAULT NULL COMMENT '列表序号',
  `is_erect` tinyint unsigned NOT NULL DEFAULT 0 COMMENT '图片竖向标志',
  `upload_by` bigint(20) unsigned DEFAULT NULL COMMENT '上传人 ID',
  `upload_time` datetime DEFAULT NULL COMMENT '上传时间',
  `source_id` varchar(100) DEFAULT NULL COMMENT '来源附件行标识',
  `remark` varchar(500) DEFAULT NULL COMMENT '备注',
  `version` int unsigned NOT NULL DEFAULT 0 COMMENT '乐观锁版本号',
  `deleted` tinyint unsigned NOT NULL DEFAULT 0 COMMENT '删除状态',
  `create_by` bigint(20) unsigned NOT NULL DEFAULT 0 COMMENT '创建人',
  `create_time` datetime NOT NULL COMMENT '创建时间',
  `update_by` bigint(20) unsigned NOT NULL DEFAULT 0 COMMENT '更新人',
  `update_time` datetime DEFAULT NULL COMMENT '更新时间',
  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_agreement_source` (`agreement_id`, `source_id`),
  UNIQUE KEY `uk_change_source` (`change_id`, `source_id`),
  KEY `idx_file` (`file_id`, `deleted`),
  KEY `idx_supplier_sort` (`supplier_id`, `deleted`, `file_type`, `sort_order`),
  UNIQUE KEY `uk_supplier_source` (`supplier_id`, `source_id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_as_cs COMMENT='往来单位模块：供应商档案、协议与变更附件';
-- is_erect：0否、1是。
-- file_type：1图片、2附件。
-- deleted：0有效、1已删除。
