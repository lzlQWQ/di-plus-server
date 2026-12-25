-- ============================================================
-- DiPlus 通用管理后台底座数据库初始化脚本 (MySQL 8.x)
-- 目标实例：mysql8，目标数据库：di_plus
-- 字符集与排序规则：utf8mb4 / utf8mb4_0900_as_cs（参考 heying_health 库）
-- 共 66 张表：12 张系统管理表 + 25 张公共支撑表 + 19 张产品表 + 10 张物料表
-- ============================================================

CREATE DATABASE IF NOT EXISTS `di_plus`
  DEFAULT CHARACTER SET utf8mb4
  COLLATE utf8mb4_0900_as_cs;

USE `di_plus`;

SET NAMES utf8mb4;
SET FOREIGN_KEY_CHECKS = 0;

DROP TABLE IF EXISTS `department`;
CREATE TABLE `department` (
  `id` bigint unsigned NOT NULL COMMENT '主键ID',
  `department_name` varchar(50) NOT NULL COMMENT '部门名称',
  `parent_id` bigint unsigned NOT NULL DEFAULT '0' COMMENT '上级部门ID，顶级为0',
  `sort` int unsigned NOT NULL DEFAULT '0' COMMENT '排序（升序）',
  `manager_id` bigint unsigned DEFAULT NULL COMMENT '部门负责人用户ID',
  `remark` varchar(255) DEFAULT NULL COMMENT '备注',
  `deleted` tinyint unsigned NOT NULL DEFAULT '0' COMMENT '逻辑删除状态',
  `create_by` bigint unsigned NOT NULL DEFAULT '0' COMMENT '创建人',
  `create_time` datetime NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
  `update_by` bigint unsigned NOT NULL DEFAULT '0' COMMENT '更新人',
  `update_time` datetime DEFAULT NULL COMMENT '更新时间',
  PRIMARY KEY (`id`),
  KEY `idx_department_parent_id` (`parent_id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_as_cs COMMENT='系统管理模块：部门表';
-- 枚举说明：deleted: 0-未删除, 1-已删除

DROP TABLE IF EXISTS `business_message`;
CREATE TABLE `business_message` (
  `id` bigint unsigned NOT NULL COMMENT '消息id',
  `message_channel` smallint unsigned NOT NULL COMMENT '消息渠道',
  `business_type` smallint unsigned NOT NULL DEFAULT '0' COMMENT '消息业务类型',
  `receiver_user_type` int unsigned NOT NULL COMMENT '接收者用户类型',
  `receiver_user_id` bigint unsigned NOT NULL COMMENT '接收者用户id',
  `data_id` varchar(500) DEFAULT '' COMMENT '相关数据id',
  `title` varchar(1000) NOT NULL COMMENT '标题',
  `content` text NOT NULL COMMENT '内容',
  `read_flag` tinyint unsigned NOT NULL DEFAULT '0' COMMENT '是否已读',
  `read_time` datetime DEFAULT NULL COMMENT '已读时间',
  `deleted` tinyint unsigned NOT NULL DEFAULT '0' COMMENT '逻辑删除状态',
  `create_by` bigint unsigned NOT NULL DEFAULT '0' COMMENT '创建人',
  `create_time` datetime NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
  `update_by` bigint unsigned NOT NULL DEFAULT '0' COMMENT '更新人',
  `update_time` datetime DEFAULT NULL COMMENT '更新时间',
  PRIMARY KEY (`id`) USING BTREE,
  KEY `idx_msg` (`message_channel`,`receiver_user_type`,`receiver_user_id`) USING BTREE
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_as_cs ROW_FORMAT=DYNAMIC COMMENT='通知消息';

DROP TABLE IF EXISTS `change_log`;
CREATE TABLE `change_log` (
  `id` bigint unsigned NOT NULL COMMENT '更新日志id',
  `update_version` varchar(255) NOT NULL COMMENT '版本',
  `type` int unsigned NOT NULL COMMENT '更新类型',
  `publish_author` varchar(255) NOT NULL COMMENT '发布人',
  `public_date` date NOT NULL COMMENT '发布日期',
  `content` text NOT NULL COMMENT '更新内容',
  `link` text COMMENT '跳转链接',
  `deleted` tinyint unsigned NOT NULL DEFAULT '0' COMMENT '逻辑删除状态',
  `create_by` bigint unsigned NOT NULL DEFAULT '0' COMMENT '创建人',
  `create_time` datetime NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
  `update_by` bigint unsigned NOT NULL DEFAULT '0' COMMENT '更新人',
  `update_time` datetime DEFAULT NULL COMMENT '更新时间',
  PRIMARY KEY (`id`) USING BTREE,
  UNIQUE KEY `version_unique` (`update_version`) USING BTREE
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_as_cs ROW_FORMAT=DYNAMIC COMMENT='系统更新日志';

DROP TABLE IF EXISTS `code_generator_config`;
CREATE TABLE `code_generator_config` (
  `table_name` varchar(255) NOT NULL COMMENT '表名',
  `basic` text COMMENT '基础命名信息',
  `fields` text COMMENT '字段列表',
  `insert_and_update` text COMMENT '新建、修改',
  `delete_info` text COMMENT '删除',
  `query_fields` text COMMENT '查询',
  `table_fields` text COMMENT '列表',
  `detail` text COMMENT '详情',
  `deleted` tinyint unsigned NOT NULL DEFAULT '0' COMMENT '逻辑删除状态',
  `create_by` bigint unsigned NOT NULL DEFAULT '0' COMMENT '创建人',
  `create_time` datetime NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
  `update_by` bigint unsigned NOT NULL DEFAULT '0' COMMENT '更新人',
  `update_time` datetime DEFAULT NULL COMMENT '更新时间',
  PRIMARY KEY (`table_name`) USING BTREE
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_as_cs ROW_FORMAT=DYNAMIC COMMENT='代码生成器的每个表的配置';

DROP TABLE IF EXISTS `config`;
CREATE TABLE `config` (
  `id` bigint unsigned NOT NULL COMMENT '主键',
  `config_name` varchar(255) NOT NULL COMMENT '参数名字',
  `config_key` varchar(255) NOT NULL COMMENT '参数key',
  `config_value` text NOT NULL COMMENT '参数值',
  `remark` varchar(255) DEFAULT NULL COMMENT '备注',
  `deleted` tinyint unsigned NOT NULL DEFAULT '0' COMMENT '逻辑删除状态',
  `create_by` bigint unsigned NOT NULL DEFAULT '0' COMMENT '创建人',
  `create_time` datetime NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
  `update_by` bigint unsigned NOT NULL DEFAULT '0' COMMENT '更新人',
  `update_time` datetime DEFAULT NULL COMMENT '更新时间',
  PRIMARY KEY (`id`) USING BTREE
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_as_cs ROW_FORMAT=DYNAMIC COMMENT='系统配置';

DROP TABLE IF EXISTS `data_change_log`;
CREATE TABLE `data_change_log` (
  `id` bigint unsigned NOT NULL COMMENT '主键',
  `target_data_id` bigint unsigned NOT NULL COMMENT '各种单据的id',
  `business_type` int unsigned NOT NULL COMMENT '单据类型',
  `target_data_name` varchar(500) DEFAULT NULL COMMENT '业务数据名称快照',
  `change_action` int unsigned DEFAULT NULL COMMENT '变更动作',
  `source_type` int unsigned DEFAULT NULL COMMENT '变更来源',
  `operation` varchar(500) DEFAULT NULL COMMENT '业务操作名称',
  `url` varchar(500) DEFAULT NULL COMMENT '请求地址',
  `route_path` varchar(500) DEFAULT NULL COMMENT '标准化路由',
  `method` varchar(16) DEFAULT NULL COMMENT 'HTTP方法',
  `handler` varchar(500) DEFAULT NULL COMMENT '处理器',
  `change_summary` text COMMENT '操作内容',
  `change_detail` json DEFAULT NULL COMMENT '结构化字段差异',
  `before_data` text COMMENT '差异：旧的数据',
  `after_data` text COMMENT '差异：新的数据',
  `extension_data` text COMMENT '额外信息',
  `request_id` varchar(64) DEFAULT NULL COMMENT '请求关联标识',
  `trace_id` varchar(64) DEFAULT NULL COMMENT '分布式追踪标识',
  `operator_user_id` bigint unsigned DEFAULT NULL COMMENT '操作人用户ID',
  `operator_user_type` int unsigned DEFAULT NULL COMMENT '操作人用户类型',
  `operator_user_name` varchar(100) DEFAULT NULL COMMENT '操作人名称',
  `source_app` int unsigned DEFAULT NULL COMMENT '来源应用',
  `occur_time` datetime(3) DEFAULT NULL COMMENT '事件发生时间',
  `client_ip` varchar(45) DEFAULT NULL COMMENT '客户端IP',
  `client_ip_region` varchar(255) DEFAULT NULL COMMENT '客户端IP归属地',
  `ip_chain` varchar(1000) DEFAULT NULL COMMENT '可信代理地址链',
  `client_type` int unsigned DEFAULT NULL COMMENT '客户端类型',
  `user_agent` varchar(2000) DEFAULT NULL COMMENT '用户ua',
  `server_instance` varchar(128) DEFAULT NULL COMMENT '服务实例标识',
  `deleted` tinyint unsigned NOT NULL DEFAULT '0' COMMENT '逻辑删除状态',
  `create_by` bigint unsigned NOT NULL DEFAULT '0' COMMENT '创建人',
  `create_time` datetime NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
  `update_by` bigint unsigned NOT NULL DEFAULT '0' COMMENT '更新人',
  `update_time` datetime DEFAULT NULL COMMENT '更新时间',
  PRIMARY KEY (`id`) USING BTREE,
  KEY `idx_occur_time` (`occur_time`) USING BTREE,
  KEY `idx_operator_occur_time` (`operator_user_id`,`occur_time`) USING BTREE,
  KEY `idx_business_target_occur_time` (`business_type`,`target_data_id`,`occur_time`) USING BTREE,
  KEY `idx_request_id` (`request_id`) USING BTREE
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_as_cs ROW_FORMAT=DYNAMIC COMMENT='各种单据操作记录';

DROP TABLE IF EXISTS `dict`;
CREATE TABLE `dict` (
  `id` bigint unsigned NOT NULL COMMENT '字典id',
  `dict_name` varchar(500) NOT NULL COMMENT '字典名字',
  `dict_code` varchar(500) NOT NULL COMMENT '字典编码',
  `remark` varchar(1000) DEFAULT NULL COMMENT '字典备注',
  `disabled_flag` tinyint unsigned NOT NULL DEFAULT '0' COMMENT '禁用状态',
  `deleted` tinyint unsigned NOT NULL DEFAULT '0' COMMENT '逻辑删除状态',
  `create_by` bigint unsigned NOT NULL DEFAULT '0' COMMENT '创建人',
  `create_time` datetime NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
  `update_by` bigint unsigned NOT NULL DEFAULT '0' COMMENT '更新人',
  `update_time` datetime DEFAULT NULL COMMENT '更新时间',
  PRIMARY KEY (`id`),
  UNIQUE KEY `unique_code` (`dict_code`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_as_cs COMMENT='字典表';

DROP TABLE IF EXISTS `dict_data`;
CREATE TABLE `dict_data` (
  `id` bigint unsigned NOT NULL COMMENT '字典数据id',
  `dict_id` bigint unsigned NOT NULL COMMENT '字典id',
  `data_value` varchar(500) NOT NULL COMMENT '字典项值',
  `data_label` varchar(500) NOT NULL COMMENT '字典项显示名称',
  `data_style` varchar(500) DEFAULT NULL COMMENT '字典项样式',
  `remark` varchar(1000) DEFAULT NULL COMMENT '备注',
  `sort_order` int unsigned NOT NULL COMMENT '排序（越大越靠前）',
  `disabled_flag` tinyint unsigned NOT NULL DEFAULT '0' COMMENT '禁用状态',
  `deleted` tinyint unsigned NOT NULL DEFAULT '0' COMMENT '逻辑删除状态',
  `create_by` bigint unsigned NOT NULL DEFAULT '0' COMMENT '创建人',
  `create_time` datetime NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
  `update_by` bigint unsigned NOT NULL DEFAULT '0' COMMENT '更新人',
  `update_time` datetime DEFAULT NULL COMMENT '更新时间',
  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_dict_active_value` (`dict_id`, (CASE WHEN `deleted` = 0 THEN `data_value` ELSE NULL END))
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_as_cs COMMENT='字典数据表';

DROP TABLE IF EXISTS `error_log`;
CREATE TABLE `error_log` (
  `id` bigint unsigned NOT NULL COMMENT '主键',
  `request_id` varchar(64) DEFAULT NULL COMMENT '请求关联标识',
  `trace_id` varchar(64) DEFAULT NULL COMMENT '分布式追踪标识',
  `user_id` bigint unsigned DEFAULT NULL COMMENT '用户ID',
  `user_type` int unsigned DEFAULT NULL COMMENT '用户类型',
  `user_name` varchar(100) DEFAULT NULL COMMENT '用户名称快照',
  `source_app` int unsigned DEFAULT NULL COMMENT '来源应用',
  `occur_time` datetime(3) DEFAULT NULL COMMENT '事件发生时间',
  `ip` varchar(45) DEFAULT NULL COMMENT '客户端IP',
  `ip_region` varchar(255) DEFAULT NULL COMMENT '客户端IP地区',
  `ip_chain` varchar(1000) DEFAULT NULL COMMENT '可信代理地址链',
  `client_type` int unsigned DEFAULT NULL COMMENT '客户端类型',
  `user_agent` varchar(2000) DEFAULT NULL COMMENT 'User-Agent',
  `server_instance` varchar(128) DEFAULT NULL COMMENT '服务实例',
  `module` varchar(500) DEFAULT NULL COMMENT '业务模块',
  `operation` varchar(500) DEFAULT NULL COMMENT '业务操作',
  `url` varchar(500) DEFAULT NULL COMMENT '请求地址',
  `route_path` varchar(500) DEFAULT NULL COMMENT '标准化路由',
  `method` varchar(16) DEFAULT NULL COMMENT 'HTTP方法',
  `param` text COMMENT '安全请求摘要',
  `response_code` varchar(100) DEFAULT NULL COMMENT '业务错误码',
  `response_message` varchar(2000) DEFAULT NULL COMMENT '对外错误消息',
  `http_status` int unsigned DEFAULT NULL COMMENT 'HTTP状态码',
  `error_type` int unsigned NOT NULL COMMENT '错误分类',
  `error_level` int unsigned NOT NULL COMMENT '错误级别',
  `exception_class` varchar(500) DEFAULT NULL COMMENT '系统异常类',
  `exception_message` varchar(2000) DEFAULT NULL COMMENT '系统异常内部消息',
  `exception_fingerprint` varchar(64) DEFAULT NULL COMMENT '异常指纹',
  `stack_trace` longtext COMMENT '受限系统异常堆栈',
  `duration_ms` bigint unsigned DEFAULT NULL COMMENT '接口耗时毫秒',
  `deleted` tinyint unsigned NOT NULL DEFAULT '0' COMMENT '逻辑删除状态',
  `create_by` bigint unsigned NOT NULL DEFAULT '0' COMMENT '创建人',
  `create_time` datetime NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
  `update_by` bigint unsigned NOT NULL DEFAULT '0' COMMENT '更新人',
  `update_time` datetime DEFAULT NULL COMMENT '更新时间',
  PRIMARY KEY (`id`) USING BTREE,
  KEY `idx_occur_time` (`occur_time`) USING BTREE,
  KEY `idx_type_occur_time` (`error_type`,`occur_time`) USING BTREE,
  KEY `idx_code_occur_time` (`response_code`,`occur_time`) USING BTREE,
  KEY `idx_request_id` (`request_id`) USING BTREE
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_as_cs COMMENT='统一接口错误日志';

DROP TABLE IF EXISTS `feedback`;
CREATE TABLE `feedback` (
  `id` bigint unsigned NOT NULL COMMENT '主键',
  `feedback_content` text COMMENT '反馈内容',
  `feedback_attachment` varchar(500) DEFAULT NULL COMMENT '反馈图片',
  `user_id` bigint unsigned NOT NULL COMMENT '创建人id',
  `user_type` int unsigned NOT NULL COMMENT '创建人用户类型',
  `user_name` varchar(50) NOT NULL COMMENT '创建人姓名',
  `deleted` tinyint unsigned NOT NULL DEFAULT '0' COMMENT '逻辑删除状态',
  `create_by` bigint unsigned NOT NULL DEFAULT '0' COMMENT '创建人',
  `create_time` datetime NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
  `update_by` bigint unsigned NOT NULL DEFAULT '0' COMMENT '更新人',
  `update_time` datetime DEFAULT NULL COMMENT '更新时间',
  PRIMARY KEY (`id`) USING BTREE
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_as_cs ROW_FORMAT=DYNAMIC COMMENT='意见反馈';

DROP TABLE IF EXISTS `file`;
CREATE TABLE `file` (
  `id` bigint unsigned NOT NULL COMMENT '主键ID',
  `folder_type` tinyint unsigned NOT NULL COMMENT '文件夹类型',
  `business_id` bigint unsigned DEFAULT NULL COMMENT '所属业务记录主键',
  `file_name` varchar(100) DEFAULT NULL COMMENT '文件名称',
  `file_size` int unsigned DEFAULT NULL COMMENT '文件大小',
  `file_key` varchar(200) NOT NULL COMMENT '文件key，用于文件下载',
  `file_type` varchar(50) NOT NULL COMMENT '文件类型',
  `creator_user_type` int unsigned DEFAULT NULL COMMENT '创建人用户类型',
  `creator_name` varchar(100) DEFAULT NULL COMMENT '创建人姓名',
  `deleted` tinyint unsigned NOT NULL DEFAULT '0' COMMENT '逻辑删除状态',
  `create_by` bigint unsigned NOT NULL DEFAULT '0' COMMENT '创建人',
  `create_time` datetime NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
  `update_by` bigint unsigned NOT NULL DEFAULT '0' COMMENT '更新人',
  `update_time` datetime DEFAULT NULL COMMENT '更新时间',
  PRIMARY KEY (`id`) USING BTREE,
  UNIQUE KEY `uk_file_key` (`file_key`) USING BTREE,
  KEY `module_id_module_type` (`folder_type`) USING BTREE
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_as_cs ROW_FORMAT=DYNAMIC COMMENT='文件';

DROP TABLE IF EXISTS `heart_beat_record`;
CREATE TABLE `heart_beat_record` (
  `id` bigint unsigned NOT NULL COMMENT '主键id',
  `project_path` varchar(100) NOT NULL COMMENT '项目名称',
  `server_ip` varchar(200) NOT NULL COMMENT '服务器ip',
  `process_no` int unsigned NOT NULL COMMENT '进程号',
  `process_start_time` datetime NOT NULL COMMENT '进程开启时间',
  `heart_beat_time` datetime NOT NULL COMMENT '心跳时间',
  `deleted` tinyint unsigned NOT NULL DEFAULT '0' COMMENT '逻辑删除状态',
  `create_by` bigint unsigned NOT NULL DEFAULT '0' COMMENT '创建人',
  `create_time` datetime NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
  `update_by` bigint unsigned NOT NULL DEFAULT '0' COMMENT '更新人',
  `update_time` datetime DEFAULT NULL COMMENT '更新时间',
  PRIMARY KEY (`id`) USING BTREE
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_as_cs ROW_FORMAT=DYNAMIC COMMENT='公用服务 - 服务心跳';

DROP TABLE IF EXISTS `help_doc`;
CREATE TABLE `help_doc` (
  `id` bigint unsigned NOT NULL COMMENT '主键',
  `help_doc_catalog_id` bigint unsigned NOT NULL COMMENT '类型1公告 2动态',
  `title` varchar(200) NOT NULL COMMENT '标题',
  `content_text` text NOT NULL COMMENT '文本内容',
  `content_html` text NOT NULL COMMENT 'html内容',
  `attachment` varchar(1000) DEFAULT NULL COMMENT '附件',
  `sort` int unsigned NOT NULL DEFAULT '0' COMMENT '排序',
  `page_view_count` int unsigned NOT NULL DEFAULT '0' COMMENT '页面浏览量，传说中的pv',
  `user_view_count` int unsigned NOT NULL DEFAULT '0' COMMENT '用户浏览量，传说中的uv',
  `author` varchar(1000) DEFAULT NULL COMMENT '作者',
  `deleted` tinyint unsigned NOT NULL DEFAULT '0' COMMENT '逻辑删除状态',
  `create_by` bigint unsigned NOT NULL DEFAULT '0' COMMENT '创建人',
  `create_time` datetime NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
  `update_by` bigint unsigned NOT NULL DEFAULT '0' COMMENT '更新人',
  `update_time` datetime DEFAULT NULL COMMENT '更新时间',
  PRIMARY KEY (`id`) USING BTREE
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_as_cs ROW_FORMAT=DYNAMIC COMMENT='帮助文档';

DROP TABLE IF EXISTS `help_doc_catalog`;
CREATE TABLE `help_doc_catalog` (
  `id` bigint unsigned NOT NULL COMMENT '帮助文档目录',
  `name` varchar(1000) NOT NULL COMMENT '名称',
  `sort` int unsigned NOT NULL DEFAULT '0' COMMENT '排序字段',
  `parent_id` bigint unsigned NOT NULL COMMENT '父级id',
  `deleted` tinyint unsigned NOT NULL DEFAULT '0' COMMENT '逻辑删除状态',
  `create_by` bigint unsigned NOT NULL DEFAULT '0' COMMENT '创建人',
  `create_time` datetime NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
  `update_by` bigint unsigned NOT NULL DEFAULT '0' COMMENT '更新人',
  `update_time` datetime DEFAULT NULL COMMENT '更新时间',
  PRIMARY KEY (`id`) USING BTREE
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_as_cs ROW_FORMAT=DYNAMIC COMMENT='帮助文档-目录';

DROP TABLE IF EXISTS `help_doc_relation`;
CREATE TABLE `help_doc_relation` (
  `id` bigint unsigned NOT NULL COMMENT '主键',
  `relation_id` bigint unsigned NOT NULL COMMENT '关联id',
  `relation_name` varchar(255) DEFAULT NULL COMMENT '关联名称',
  `help_doc_id` bigint unsigned NOT NULL COMMENT '文档id',
  `deleted` tinyint unsigned NOT NULL DEFAULT '0' COMMENT '逻辑删除状态',
  `create_by` bigint unsigned NOT NULL DEFAULT '0' COMMENT '创建人',
  `create_time` datetime NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
  `update_by` bigint unsigned NOT NULL DEFAULT '0' COMMENT '更新人',
  `update_time` datetime DEFAULT NULL COMMENT '更新时间',
  PRIMARY KEY (`id`) USING BTREE,
  UNIQUE KEY `uk_relation_doc` (`relation_id`,`help_doc_id`) USING BTREE
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_as_cs ROW_FORMAT=DYNAMIC COMMENT='帮助文档-关联表';

DROP TABLE IF EXISTS `help_doc_view_record`;
CREATE TABLE `help_doc_view_record` (
  `id` bigint unsigned NOT NULL COMMENT '主键',
  `help_doc_id` bigint unsigned NOT NULL COMMENT '帮助文档id',
  `user_id` bigint unsigned NOT NULL COMMENT '用户id',
  `user_name` varchar(255) DEFAULT NULL COMMENT '用户名称',
  `page_view_count` int unsigned DEFAULT '0' COMMENT '查看次数',
  `first_ip` varchar(255) DEFAULT NULL COMMENT '首次ip',
  `first_user_agent` varchar(1000) DEFAULT NULL COMMENT '首次用户设备等标识',
  `last_ip` varchar(255) DEFAULT NULL COMMENT '最后一次ip',
  `last_user_agent` varchar(1000) DEFAULT NULL COMMENT '最后一次用户设备等标识',
  `deleted` tinyint unsigned NOT NULL DEFAULT '0' COMMENT '逻辑删除状态',
  `create_by` bigint unsigned NOT NULL DEFAULT '0' COMMENT '创建人',
  `create_time` datetime NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
  `update_by` bigint unsigned NOT NULL DEFAULT '0' COMMENT '更新人',
  `update_time` datetime DEFAULT NULL COMMENT '更新时间',
  PRIMARY KEY (`id`) USING BTREE,
  UNIQUE KEY `uk_doc_user` (`help_doc_id`,`user_id`) USING BTREE
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_as_cs ROW_FORMAT=DYNAMIC COMMENT='帮助文档-查看记录';

DROP TABLE IF EXISTS `login_fail`;
CREATE TABLE `login_fail` (
  `id` bigint unsigned NOT NULL COMMENT '主键id',
  `user_id` bigint unsigned NOT NULL COMMENT '用户id',
  `user_type` int unsigned NOT NULL COMMENT '用户类型',
  `username` varchar(1000) DEFAULT NULL COMMENT '登录名',
  `login_fail_count` int unsigned DEFAULT NULL COMMENT '连续登录失败次数',
  `lock_flag` tinyint unsigned DEFAULT '0' COMMENT '锁定状态',
  `login_lock_begin_time` datetime DEFAULT NULL COMMENT '连续登录失败锁定开始时间',
  `deleted` tinyint unsigned NOT NULL DEFAULT '0' COMMENT '逻辑删除状态',
  `create_by` bigint unsigned NOT NULL DEFAULT '0' COMMENT '创建人',
  `create_time` datetime NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
  `update_by` bigint unsigned NOT NULL DEFAULT '0' COMMENT '更新人',
  `update_time` datetime DEFAULT NULL COMMENT '更新时间',
  PRIMARY KEY (`id`) USING BTREE,
  UNIQUE KEY `uid_and_utype` (`user_id`,`user_type`) USING BTREE
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_as_cs ROW_FORMAT=DYNAMIC COMMENT='登录失败次数记录表';

DROP TABLE IF EXISTS `login_log`;
CREATE TABLE `login_log` (
  `id` bigint unsigned NOT NULL COMMENT '主键',
  `request_id` varchar(64) DEFAULT NULL COMMENT '请求关联标识',
  `trace_id` varchar(64) DEFAULT NULL COMMENT '分布式追踪标识',
  `user_id` bigint unsigned DEFAULT NULL COMMENT '用户id',
  `user_type` int unsigned DEFAULT NULL COMMENT '用户类型',
  `user_name` varchar(100) DEFAULT NULL COMMENT '用户名快照',
  `login_name` varchar(200) DEFAULT NULL COMMENT '尝试登录名',
  `source_app` int unsigned DEFAULT NULL COMMENT '来源应用',
  `occur_time` datetime(3) DEFAULT NULL COMMENT '事件发生时间',
  `login_ip` varchar(45) DEFAULT NULL COMMENT '用户ip',
  `login_ip_region` varchar(255) DEFAULT NULL COMMENT '用户ip地区',
  `ip_chain` varchar(1000) DEFAULT NULL COMMENT '可信代理地址链',
  `client_type` int unsigned DEFAULT NULL COMMENT '客户端类型',
  `user_agent` varchar(2000) DEFAULT NULL COMMENT 'user-agent信息',
  `server_instance` varchar(128) DEFAULT NULL COMMENT '服务实例标识',
  `login_device` varchar(1000) DEFAULT NULL COMMENT '登录设备',
  `login_result` int unsigned NOT NULL COMMENT '登录结果',
  `auth_type` int unsigned DEFAULT NULL COMMENT '认证方式',
  `failure_code` varchar(100) DEFAULT NULL COMMENT '失败错误码',
  `remark` varchar(2000) DEFAULT NULL COMMENT '备注',
  `deleted` tinyint unsigned NOT NULL DEFAULT '0' COMMENT '逻辑删除状态',
  `create_by` bigint unsigned NOT NULL DEFAULT '0' COMMENT '创建人',
  `create_time` datetime NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
  `update_by` bigint unsigned NOT NULL DEFAULT '0' COMMENT '更新人',
  `update_time` datetime DEFAULT NULL COMMENT '更新时间',
  PRIMARY KEY (`id`) USING BTREE,
  KEY `idx_occur_time` (`occur_time`) USING BTREE,
  KEY `idx_user_occur_time` (`user_id`,`occur_time`) USING BTREE,
  KEY `idx_result_occur_time` (`login_result`,`occur_time`) USING BTREE,
  KEY `idx_request_id` (`request_id`) USING BTREE
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_as_cs ROW_FORMAT=DYNAMIC COMMENT='用户登录日志';

DROP TABLE IF EXISTS `mail_template`;
CREATE TABLE `mail_template` (
  `template_code` varchar(200) NOT NULL COMMENT '模板编码',
  `template_subject` varchar(100) NOT NULL COMMENT '模板名称',
  `template_content` longtext NOT NULL COMMENT '模板内容',
  `template_type` varchar(50) NOT NULL COMMENT '解析类型 string，freemarker',
  `disable_flag` tinyint unsigned NOT NULL DEFAULT '0' COMMENT '是否禁用',
  `deleted` tinyint unsigned NOT NULL DEFAULT '0' COMMENT '逻辑删除状态',
  `create_by` bigint unsigned NOT NULL DEFAULT '0' COMMENT '创建人',
  `create_time` datetime NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
  `update_by` bigint unsigned NOT NULL DEFAULT '0' COMMENT '更新人',
  `update_time` datetime DEFAULT NULL COMMENT '更新时间',
  PRIMARY KEY (`template_code`) USING BTREE
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_as_cs ROW_FORMAT=DYNAMIC COMMENT='邮件模板';

DROP TABLE IF EXISTS `menu`;
CREATE TABLE `menu` (
  `id` bigint unsigned NOT NULL COMMENT '菜单ID',
  `menu_no` varchar(50) NOT NULL DEFAULT '' COMMENT '菜单编码',
  `menu_name` varchar(200) NOT NULL COMMENT '菜单名称',
  `menu_type` int unsigned NOT NULL COMMENT '类型',
  `parent_id` bigint unsigned NOT NULL COMMENT '父菜单ID',
  `sort` int unsigned DEFAULT NULL COMMENT '显示顺序',
  `path` varchar(255) DEFAULT NULL COMMENT '路由地址',
  `component` varchar(255) DEFAULT NULL COMMENT '组件路径',
  `perms_type` int unsigned DEFAULT NULL COMMENT '权限类型',
  `api_perms` varchar(5000) DEFAULT NULL COMMENT '后端权限字符串',
  `web_perms` varchar(5000) DEFAULT NULL COMMENT '前端权限字符串',
  `icon` varchar(100) DEFAULT NULL COMMENT '菜单图标',
  `context_menu_id` bigint unsigned DEFAULT NULL COMMENT '功能点关联菜单ID',
  `frame_flag` tinyint unsigned NOT NULL DEFAULT '0' COMMENT '是否为外链',
  `frame_url` text COMMENT '外链地址',
  `cache_flag` tinyint unsigned NOT NULL DEFAULT '0' COMMENT '是否缓存',
  `visible_flag` tinyint unsigned NOT NULL DEFAULT '1' COMMENT '显示状态',
  `disabled_flag` tinyint unsigned NOT NULL DEFAULT '0' COMMENT '禁用状态',
  `remark` varchar(500) DEFAULT NULL COMMENT '备注',
  `deleted` tinyint unsigned NOT NULL DEFAULT '0' COMMENT '删除状态',
  `create_by` bigint unsigned NOT NULL DEFAULT '0' COMMENT '创建人',
  `create_time` datetime NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
  `update_by` bigint unsigned NOT NULL DEFAULT '0' COMMENT '更新人',
  `update_time` datetime DEFAULT NULL COMMENT '更新时间',
  PRIMARY KEY (`id`) USING BTREE
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_as_cs ROW_FORMAT=DYNAMIC COMMENT='菜单表';

DROP TABLE IF EXISTS `operate_log`;
CREATE TABLE `operate_log` (
  `id` bigint unsigned NOT NULL COMMENT '主键',
  `request_id` varchar(64) DEFAULT NULL COMMENT '请求关联标识',
  `trace_id` varchar(64) DEFAULT NULL COMMENT '分布式追踪标识',
  `operate_user_id` bigint unsigned DEFAULT NULL COMMENT '用户id',
  `operate_user_type` int unsigned DEFAULT NULL COMMENT '用户类型',
  `operate_user_name` varchar(100) DEFAULT NULL COMMENT '用户名称快照',
  `source_app` int unsigned DEFAULT NULL COMMENT '来源应用',
  `occur_time` datetime(3) DEFAULT NULL COMMENT '事件发生时间',
  `module` varchar(500) DEFAULT NULL COMMENT '操作模块',
  `content` text COMMENT '操作内容',
  `url` varchar(500) DEFAULT NULL COMMENT '请求路径',
  `route_path` varchar(500) DEFAULT NULL COMMENT '标准化路由',
  `method` varchar(16) DEFAULT NULL COMMENT '请求方法',
  `handler` varchar(500) DEFAULT NULL COMMENT 'Controller处理器',
  `param` text COMMENT '请求参数',
  `response` text COMMENT '返回值',
  `ip` varchar(45) DEFAULT NULL COMMENT '请求ip',
  `ip_region` varchar(255) DEFAULT NULL COMMENT '请求ip地区',
  `ip_chain` varchar(1000) DEFAULT NULL COMMENT '可信代理地址链',
  `client_type` int unsigned DEFAULT NULL COMMENT '客户端类型',
  `user_agent` varchar(2000) DEFAULT NULL COMMENT '请求user-agent',
  `server_instance` varchar(128) DEFAULT NULL COMMENT '服务实例标识',
  `success_flag` tinyint unsigned DEFAULT NULL COMMENT '请求结果 0失败 1成功',
  `fail_reason` varchar(2000) DEFAULT NULL COMMENT '失败原因',
  `response_code` varchar(100) DEFAULT NULL COMMENT '业务响应码',
  `http_status` int unsigned DEFAULT NULL COMMENT 'HTTP状态码',
  `duration_ms` bigint unsigned DEFAULT NULL COMMENT '接口耗时毫秒',
  `deleted` tinyint unsigned NOT NULL DEFAULT '0' COMMENT '逻辑删除状态',
  `create_by` bigint unsigned NOT NULL DEFAULT '0' COMMENT '创建人',
  `create_time` datetime NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
  `update_by` bigint unsigned NOT NULL DEFAULT '0' COMMENT '更新人',
  `update_time` datetime DEFAULT NULL COMMENT '更新时间',
  PRIMARY KEY (`id`) USING BTREE,
  KEY `idx_occur_time` (`occur_time`) USING BTREE,
  KEY `idx_user_occur_time` (`operate_user_id`,`occur_time`) USING BTREE,
  KEY `idx_result_occur_time` (`success_flag`,`occur_time`) USING BTREE,
  KEY `idx_request_id` (`request_id`) USING BTREE
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_as_cs ROW_FORMAT=DYNAMIC COMMENT='操作记录';

DROP TABLE IF EXISTS `password_log`;
CREATE TABLE `password_log` (
  `id` bigint unsigned NOT NULL COMMENT '主键',
  `user_id` bigint unsigned NOT NULL COMMENT '用户id',
  `user_type` tinyint unsigned NOT NULL COMMENT '用户类型',
  `old_password` varchar(255) NOT NULL COMMENT '旧密码',
  `new_password` varchar(255) DEFAULT NULL COMMENT '新密码',
  `deleted` tinyint unsigned NOT NULL DEFAULT '0' COMMENT '逻辑删除状态',
  `create_by` bigint unsigned NOT NULL DEFAULT '0' COMMENT '创建人',
  `create_time` datetime NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
  `update_by` bigint unsigned NOT NULL DEFAULT '0' COMMENT '更新人',
  `update_time` datetime DEFAULT NULL COMMENT '更新时间',
  PRIMARY KEY (`id`) USING BTREE,
  KEY `user_and_type_index` (`user_id`,`user_type`) USING BTREE
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_as_cs ROW_FORMAT=DYNAMIC COMMENT='密码修改记录';

DROP TABLE IF EXISTS `position`;
CREATE TABLE `position` (
  `id` bigint unsigned NOT NULL COMMENT '职务ID',
  `position_name` varchar(200) NOT NULL COMMENT '职务名称',
  `position_level` varchar(200) DEFAULT NULL COMMENT '职级',
  `sort` int unsigned DEFAULT '0' COMMENT '排序',
  `remark` varchar(200) DEFAULT NULL COMMENT '备注',
  `deleted` tinyint unsigned NOT NULL DEFAULT '0' COMMENT '逻辑删除状态',
  `create_by` bigint unsigned NOT NULL DEFAULT '0' COMMENT '创建人',
  `create_time` datetime NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
  `update_by` bigint unsigned NOT NULL DEFAULT '0' COMMENT '更新人',
  `update_time` datetime DEFAULT NULL COMMENT '更新时间',
  PRIMARY KEY (`id`) USING BTREE
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_as_cs ROW_FORMAT=DYNAMIC COMMENT='职务表';

DROP TABLE IF EXISTS `reload_item`;
CREATE TABLE `reload_item` (
  `tag` varchar(255) NOT NULL COMMENT '项名称',
  `args` varchar(255) DEFAULT NULL COMMENT '参数 可选',
  `identification` varchar(255) NOT NULL COMMENT '运行标识',
  `deleted` tinyint unsigned NOT NULL DEFAULT '0' COMMENT '逻辑删除状态',
  `create_by` bigint unsigned NOT NULL DEFAULT '0' COMMENT '创建人',
  `create_time` datetime NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
  `update_by` bigint unsigned NOT NULL DEFAULT '0' COMMENT '更新人',
  `update_time` datetime DEFAULT NULL COMMENT '更新时间',
  PRIMARY KEY (`tag`) USING BTREE
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_as_cs ROW_FORMAT=DYNAMIC COMMENT='reload项目';

DROP TABLE IF EXISTS `reload_result`;
CREATE TABLE `reload_result` (
  `id` bigint unsigned NOT NULL COMMENT '主键',
  `tag` varchar(255) NOT NULL COMMENT '加载项标签（业务唯一键）',
  `identification` varchar(255) NOT NULL COMMENT '运行标识',
  `args` varchar(255) DEFAULT NULL COMMENT '参数',
  `result` tinyint unsigned NOT NULL COMMENT '是否成功 ',
  `exception` text COMMENT '异常信息',
  `deleted` tinyint unsigned NOT NULL DEFAULT '0' COMMENT '逻辑删除状态',
  `create_by` bigint unsigned NOT NULL DEFAULT '0' COMMENT '创建人',
  `create_time` datetime NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
  `update_by` bigint unsigned NOT NULL DEFAULT '0' COMMENT '更新人',
  `update_time` datetime DEFAULT NULL COMMENT '更新时间',
  PRIMARY KEY (`id`) USING BTREE
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_as_cs ROW_FORMAT=DYNAMIC COMMENT='reload结果';

DROP TABLE IF EXISTS `role`;
CREATE TABLE `role` (
  `id` bigint unsigned NOT NULL COMMENT '主键',
  `role_name` varchar(20) NOT NULL COMMENT '角色名称',
  `role_code` varchar(500) DEFAULT NULL COMMENT '角色编码',
  `remark` varchar(255) DEFAULT NULL COMMENT '角色描述',
  `deleted` tinyint unsigned NOT NULL DEFAULT '0' COMMENT '逻辑删除状态',
  `create_by` bigint unsigned NOT NULL DEFAULT '0' COMMENT '创建人',
  `create_time` datetime NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
  `update_by` bigint unsigned NOT NULL DEFAULT '0' COMMENT '更新人',
  `update_time` datetime DEFAULT NULL COMMENT '更新时间',
  PRIMARY KEY (`id`) USING BTREE,
  UNIQUE KEY `role_code_uni` (`role_code`) USING BTREE
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_as_cs ROW_FORMAT=DYNAMIC COMMENT='角色表';

DROP TABLE IF EXISTS `role_data_scope`;
CREATE TABLE `role_data_scope` (
  `id` bigint unsigned NOT NULL COMMENT '主键ID',
  `data_scope_type` int unsigned NOT NULL COMMENT '数据范围类型',
  `view_type` int unsigned NOT NULL COMMENT '数据可见范围',
  `department_ids` json DEFAULT NULL COMMENT '指定部门ID列表',
  `role_id` bigint unsigned NOT NULL COMMENT '角色ID',
  `deleted` tinyint unsigned NOT NULL DEFAULT '0' COMMENT '逻辑删除状态',
  `create_by` bigint unsigned NOT NULL DEFAULT '0' COMMENT '创建人',
  `create_time` datetime NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
  `update_by` bigint unsigned NOT NULL DEFAULT '0' COMMENT '更新人',
  `update_time` datetime DEFAULT NULL COMMENT '更新时间',
  PRIMARY KEY (`id`),
  KEY `idx_role_data_scope_role_id` (`role_id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_as_cs COMMENT='系统管理模块：角色数据范围';
-- 枚举说明：data_scope_type: 1-用户管理; view_type: 0-仅本人, 1-本部门, 2-本部门及以下, 3-指定部门, 10-全部; deleted: 0-未删除, 1-已删除

DROP TABLE IF EXISTS `role_field_permission`;
CREATE TABLE `role_field_permission` (
  `id` bigint(20) unsigned NOT NULL COMMENT '主键ID',
  `role_id` bigint(20) unsigned NOT NULL COMMENT '角色ID',
  `resource_code` varchar(64) NOT NULL COMMENT '字段所属业务资源标识',
  `field_code` varchar(64) NOT NULL COMMENT '字段标识',
  `action_type` tinyint unsigned NOT NULL COMMENT '字段动作类型',
  `deleted` tinyint unsigned NOT NULL DEFAULT 0 COMMENT '逻辑删除状态',
  `create_by` bigint(20) NOT NULL DEFAULT 0 COMMENT '创建人',
  `create_time` datetime NOT NULL COMMENT '创建时间',
  `update_by` bigint(20) NOT NULL DEFAULT 0 COMMENT '更新人',
  `update_time` datetime DEFAULT NULL COMMENT '更新时间',
  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_role_field_permission` (`role_id`,`resource_code`,`field_code`,`action_type`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_as_cs COMMENT='系统管理模块：角色字段授权';
-- 枚举说明：action_type: 1-查看, 2-修改; deleted: 0-有效, 1-已撤销

DROP TABLE IF EXISTS `role_menu`;
CREATE TABLE `role_menu` (
  `id` bigint unsigned NOT NULL COMMENT '主键id',
  `role_id` bigint unsigned NOT NULL COMMENT '角色id',
  `menu_id` bigint unsigned NOT NULL COMMENT '菜单id',
  `deleted` tinyint unsigned NOT NULL DEFAULT '0' COMMENT '逻辑删除状态',
  `create_by` bigint unsigned NOT NULL DEFAULT '0' COMMENT '创建人',
  `create_time` datetime NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
  `update_by` bigint unsigned NOT NULL DEFAULT '0' COMMENT '更新人',
  `update_time` datetime DEFAULT NULL COMMENT '更新时间',
  PRIMARY KEY (`id`) USING BTREE,
  KEY `idx_role_id` (`role_id`) USING BTREE,
  KEY `idx_menu_id` (`menu_id`) USING BTREE
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_as_cs ROW_FORMAT=DYNAMIC COMMENT='系统管理模块：角色-菜单关联';

DROP TABLE IF EXISTS `serial_number`;
CREATE TABLE `serial_number` (
  `id` bigint unsigned NOT NULL COMMENT '主键',
  `business_name` varchar(50) NOT NULL COMMENT '业务名称',
  `format` varchar(50) DEFAULT NULL COMMENT '格式[yyyy]表示年,[mm]标识月,[dd]表示日,[nnn]表示三位数字',
  `rule_type` varchar(20) NOT NULL COMMENT '规则格式。none没有周期, year 年周期, month月周期, day日周期',
  `init_number` int unsigned NOT NULL COMMENT '初始值',
  `step_random_range` int unsigned NOT NULL COMMENT '步长随机数',
  `remark` varchar(255) DEFAULT NULL COMMENT '备注',
  `last_number` bigint unsigned DEFAULT NULL COMMENT '上次产生的单号, 默认为空',
  `last_time` datetime DEFAULT NULL COMMENT '上次产生的单号时间',
  `deleted` tinyint unsigned NOT NULL DEFAULT '0' COMMENT '逻辑删除状态',
  `create_by` bigint unsigned NOT NULL DEFAULT '0' COMMENT '创建人',
  `create_time` datetime NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
  `update_by` bigint unsigned NOT NULL DEFAULT '0' COMMENT '更新人',
  `update_time` datetime DEFAULT NULL COMMENT '更新时间',
  PRIMARY KEY (`id`) USING BTREE,
  UNIQUE KEY `key_name` (`business_name`) USING BTREE
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_as_cs ROW_FORMAT=DYNAMIC COMMENT='单号生成器定义表';

DROP TABLE IF EXISTS `serial_number_record`;
CREATE TABLE `serial_number_record` (
  `id` bigint unsigned NOT NULL COMMENT '主键',
  `serial_number_id` bigint unsigned NOT NULL COMMENT '单号ID（关联serial_number.id）',
  `record_date` date NOT NULL COMMENT '记录日期',
  `last_number` bigint unsigned NOT NULL DEFAULT '0' COMMENT '最后更新值',
  `last_time` datetime NOT NULL COMMENT '最后更新时间',
  `count` bigint unsigned NOT NULL DEFAULT '0' COMMENT '更新次数',
  `deleted` tinyint unsigned NOT NULL DEFAULT '0' COMMENT '逻辑删除状态',
  `create_by` bigint unsigned NOT NULL DEFAULT '0' COMMENT '创建人',
  `create_time` datetime NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
  `update_by` bigint unsigned NOT NULL DEFAULT '0' COMMENT '更新人',
  `update_time` datetime DEFAULT NULL COMMENT '更新时间',
  PRIMARY KEY (`id`) USING BTREE,
  KEY `uk_generator` (`serial_number_id`,`record_date`) USING BTREE
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_as_cs ROW_FORMAT=DYNAMIC COMMENT='serial_number记录表';

DROP TABLE IF EXISTS `table_column`;
CREATE TABLE `table_column` (
  `id` bigint unsigned NOT NULL COMMENT '主键',
  `user_id` bigint unsigned NOT NULL COMMENT '用户id',
  `user_type` int unsigned NOT NULL COMMENT '用户类型',
  `table_id` int unsigned NOT NULL COMMENT '表格id',
  `columns` text COMMENT '具体的表格列，存入的json',
  `deleted` tinyint unsigned NOT NULL DEFAULT '0' COMMENT '逻辑删除状态',
  `create_by` bigint unsigned NOT NULL DEFAULT '0' COMMENT '创建人',
  `create_time` datetime NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
  `update_by` bigint unsigned NOT NULL DEFAULT '0' COMMENT '更新人',
  `update_time` datetime DEFAULT NULL COMMENT '更新时间',
  PRIMARY KEY (`id`) USING BTREE,
  UNIQUE KEY `uni_user_table` (`user_id`,`table_id`) USING BTREE
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_as_cs ROW_FORMAT=DYNAMIC COMMENT='表格的自定义列存储';

DROP TABLE IF EXISTS `user`;
CREATE TABLE `user` (
  `id` bigint unsigned NOT NULL COMMENT '主键ID',
  `user_uid` varchar(64) NOT NULL COMMENT '密码加盐唯一标识',
  `department_id` bigint unsigned NOT NULL DEFAULT '1' COMMENT '所属部门ID',
  `username` varchar(50) NOT NULL COMMENT '登录账号',
  `active_username` varchar(50) DEFAULT NULL COMMENT '活跃用户名唯一占用值（删除时置空）',
  `password` varchar(255) NOT NULL COMMENT '加密登录密码',
  `real_name` varchar(50) NOT NULL COMMENT '真实姓名',
  `nickname` varchar(50) DEFAULT NULL COMMENT '用户昵称',
  `avatar` varchar(500) DEFAULT NULL COMMENT '头像文件键',
  `gender` tinyint unsigned NOT NULL DEFAULT '0' COMMENT '性别',
  `phone` varchar(30) DEFAULT NULL COMMENT '手机号',
  `active_phone` varchar(30) DEFAULT NULL COMMENT '活跃手机号唯一占用值（删除时置空）',
  `email` varchar(100) DEFAULT NULL COMMENT '电子邮箱',
  `position_id` bigint unsigned DEFAULT NULL COMMENT '职务ID',
  `disabled_flag` tinyint unsigned NOT NULL DEFAULT '0' COMMENT '禁用状态',
  `administrator_flag` tinyint unsigned NOT NULL DEFAULT '0' COMMENT '超级管理员标识',
  `remark` varchar(255) DEFAULT NULL COMMENT '备注',
  `deleted` tinyint unsigned NOT NULL DEFAULT '0' COMMENT '逻辑删除状态',
  `create_by` bigint unsigned NOT NULL DEFAULT '0' COMMENT '创建人',
  `create_time` datetime NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
  `update_by` bigint unsigned NOT NULL DEFAULT '0' COMMENT '更新人',
  `update_time` datetime DEFAULT NULL COMMENT '更新时间',
  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_user_username` (`active_username`),
  UNIQUE KEY `uk_user_phone` (`active_phone`),
  KEY `idx_user_department_id` (`department_id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_as_cs COMMENT='系统管理模块：后台用户表';
-- 枚举说明：gender: 0-未知, 1-男, 2-女; disabled_flag: 0-正常, 1-禁用; administrator_flag: 0-否, 1-是; deleted: 0-未删除, 1-已删除

DROP TABLE IF EXISTS `user_direct_permission`;
CREATE TABLE `user_direct_permission` (
  `id` bigint(20) unsigned NOT NULL COMMENT '主键ID',
  `user_id` bigint(20) unsigned NOT NULL COMMENT '用户ID',
  `menu_id` bigint(20) unsigned DEFAULT NULL COMMENT '菜单或操作ID',
  `data_scope_type` int unsigned DEFAULT NULL COMMENT '数据范围业务类型',
  `view_type` int unsigned DEFAULT NULL COMMENT '数据可见范围',
  `department_ids` json DEFAULT NULL COMMENT '指定部门ID列表',
  `resource_code` varchar(64) DEFAULT NULL COMMENT '字段所属业务资源标识',
  `field_code` varchar(64) DEFAULT NULL COMMENT '字段标识',
  `action_type` tinyint unsigned DEFAULT NULL COMMENT '字段动作类型',
  `deleted` tinyint unsigned NOT NULL DEFAULT 0 COMMENT '逻辑删除状态',
  `create_by` bigint(20) NOT NULL DEFAULT 0 COMMENT '创建人',
  `create_time` datetime NOT NULL COMMENT '创建时间',
  `update_by` bigint(20) NOT NULL DEFAULT 0 COMMENT '更新人',
  `update_time` datetime DEFAULT NULL COMMENT '更新时间',
  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_user_direct_permission_menu` (`user_id`,`menu_id`),
  UNIQUE KEY `uk_user_direct_permission_scope` (`user_id`,`data_scope_type`),
  UNIQUE KEY `uk_user_direct_permission_field` (`user_id`,`resource_code`,`field_code`,`action_type`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_as_cs COMMENT='系统管理模块：用户直接授权';
-- 枚举说明：data_scope_type: 1-用户管理; view_type: 0-仅本人, 1-本部门, 2-本部门及以下, 3-指定部门, 10-全部; action_type: 1-查看, 2-修改; deleted: 0-有效, 1-已撤销

DROP TABLE IF EXISTS `user_group`;
CREATE TABLE `user_group` (
  `id` bigint unsigned NOT NULL COMMENT '用户分组主键',
  `group_name` varchar(50) NOT NULL COMMENT '分组名称',
  `remark` varchar(200) NOT NULL DEFAULT '' COMMENT '分组备注说明',
  `sort_order` int unsigned NOT NULL DEFAULT '0' COMMENT '展示顺序',
  `status` tinyint unsigned NOT NULL DEFAULT '1' COMMENT '分组启用状态',
  `create_by` bigint unsigned NOT NULL DEFAULT '0' COMMENT '创建人',
  `create_time` datetime NOT NULL COMMENT '创建时间',
  `update_by` bigint unsigned NOT NULL DEFAULT '0' COMMENT '更新人',
  `update_time` datetime DEFAULT NULL COMMENT '更新时间',
  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_user_group_name` (`group_name`),
  KEY `idx_user_group_sort` (`status`,`sort_order`,`create_time`,`id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_as_cs COMMENT='系统管理模块：用户分组';

DROP TABLE IF EXISTS `user_group_member`;
CREATE TABLE `user_group_member` (
  `id` bigint unsigned NOT NULL COMMENT '分组成员关系主键',
  `user_group_id` bigint unsigned NOT NULL COMMENT '用户分组主键，引用 user_group.id',
  `user_id` bigint unsigned NOT NULL COMMENT '顾客账号主键，引用 user.id',
  `create_by` bigint unsigned NOT NULL DEFAULT '0' COMMENT '创建人',
  `create_time` datetime NOT NULL COMMENT '创建时间',
  `update_by` bigint unsigned NOT NULL DEFAULT '0' COMMENT '更新人',
  `update_time` datetime DEFAULT NULL COMMENT '更新时间',
  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_user_group_member` (`user_group_id`,`user_id`),
  KEY `idx_group_member_user` (`user_id`,`user_group_id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_as_cs COMMENT='系统管理模块：用户分组成员';

DROP TABLE IF EXISTS `user_role`;
CREATE TABLE `user_role` (
  `id` bigint unsigned NOT NULL COMMENT '主键',
  `role_id` bigint unsigned NOT NULL COMMENT '角色id',
  `user_id` bigint unsigned NOT NULL COMMENT '用户id',
  `deleted` tinyint unsigned NOT NULL DEFAULT '0' COMMENT '逻辑删除状态',
  `create_by` bigint unsigned NOT NULL DEFAULT '0' COMMENT '创建人',
  `create_time` datetime NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
  `update_by` bigint unsigned NOT NULL DEFAULT '0' COMMENT '更新人',
  `update_time` datetime DEFAULT NULL COMMENT '更新时间',
  PRIMARY KEY (`id`) USING BTREE,
  UNIQUE KEY `uk_user_role` (`role_id`,`user_id`) USING BTREE
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_as_cs ROW_FORMAT=DYNAMIC COMMENT='用户角色关系表';

-- ============================================================
-- 初始化基础数据
-- ============================================================

INSERT INTO `department` (`id`, `department_name`, `parent_id`, `sort`, `manager_id`, `remark`, `deleted`, `create_by`, `create_time`, `update_by`, `update_time`) VALUES
(1, '总公司', 0, 1, 1, '默认根部门', 0, 1, '2026-01-01 00:00:00', 1, '2026-01-01 00:00:00');

INSERT INTO `user` (`id`, `user_uid`, `department_id`, `username`, `active_username`, `password`, `real_name`, `nickname`, `avatar`, `gender`, `phone`, `active_phone`, `email`, `position_id`, `disabled_flag`, `administrator_flag`, `remark`, `deleted`, `create_by`, `create_time`, `update_by`, `update_time`) VALUES
(1, 'diplusadmin', 1, 'admin', 'admin', '$argon2id$v=19$m=16384,t=2,p=1$vXczE94uNjcjfQlRUp9OGg$wH9P7ZeEZ8rkR7hEiDRy3erjNTZ+rdx7oqFHH1TDDsY', '超级管理员', '管理员', NULL, 0, NULL, NULL, NULL, NULL, 0, 1, '默认超级管理员账号', 0, 1, '2026-01-01 00:00:00', 1, '2026-01-01 00:00:00');

INSERT INTO `role` (`id`, `role_name`, `role_code`, `remark`, `deleted`, `create_by`, `create_time`, `update_by`, `update_time`) VALUES
(1, '系统管理员', 'ADMIN', '拥有系统管理与支撑能力全部权限', 0, 1, '2026-01-01 00:00:00', 1, '2026-01-01 00:00:00');

INSERT INTO `user_role` (`id`, `role_id`, `user_id`, `deleted`, `create_by`, `create_time`, `update_by`, `update_time`) VALUES
(1, 1, 1, 0, 1, '2026-01-01 00:00:00', 1, '2026-01-01 00:00:00');

INSERT INTO `role_data_scope` (`id`, `data_scope_type`, `view_type`, `department_ids`, `role_id`, `deleted`, `create_by`, `create_time`, `update_by`, `update_time`) VALUES
(1, 1, 10, '[]', 1, 0, 1, '2026-01-01 00:00:00', 1, '2026-01-01 00:00:00');

INSERT INTO `config` (`id`, `config_name`, `config_key`, `config_value`, `remark`, `deleted`, `create_by`, `create_time`, `update_by`, `update_time`) VALUES
(1, '三级等保配置', 'level3_protect_config', '{"loginFailMaxTimes":5,"loginFailLockMinutes":30,"loginActiveTimeoutMinutes":30,"twoFactorLoginEnabled":false,"passwordComplexityEnabled":true,"regularChangePasswordMonths":3,"regularChangePasswordNotAllowRepeatTimes":3,"fileDetectFlag":false,"maxUploadFileSizeMb":10}', '默认安全基线配置', 0, 1, '2026-01-01 00:00:00', 1, '2026-01-01 00:00:00');

INSERT INTO `serial_number` (`id`, `business_name`, `format`, `rule_type`, `init_number`, `step_random_range`, `remark`, `last_number`, `last_time`, `deleted`, `create_by`, `create_time`, `update_by`, `update_time`) VALUES
(1, '通用单据编号', '[yyyy][mm][dd][nnnn]', 'day', 1, 1, '通用示例规则', NULL, NULL, 0, 1, '2026-01-01 00:00:00', 1, '2026-01-01 00:00:00');

INSERT INTO `reload_item` (`tag`, `args`, `identification`, `deleted`, `create_by`, `create_time`, `update_by`, `update_time`) VALUES
('cache_service', NULL, 'initial', 0, 1, '2026-01-01 00:00:00', 1, '2026-01-01 00:00:00'),
('system_config', NULL, 'initial', 0, 1, '2026-01-01 00:00:00', 1, '2026-01-01 00:00:00');

INSERT INTO `mail_template` (`template_code`, `template_subject`, `template_content`, `template_type`, `disable_flag`, `deleted`, `create_by`, `create_time`, `update_by`, `update_time`) VALUES
('login_verification_code', 'DiPlus 登录验证码', '您的验证码为 ${code}，请勿向他人透露。', 'freemarker', 0, 0, 1, '2026-01-01 00:00:00', 1, '2026-01-01 00:00:00');

INSERT INTO `menu` (`id`, `menu_no`, `menu_name`, `menu_type`, `parent_id`, `sort`, `path`, `component`, `perms_type`, `api_perms`, `web_perms`, `icon`, `context_menu_id`, `frame_flag`, `frame_url`, `cache_flag`, `visible_flag`, `disabled_flag`, `remark`, `deleted`, `create_by`, `create_time`, `update_by`, `update_time`) VALUES
(1, 'SYSTEM_ROOT', '系统管理', 1, 0, 100, '/system', NULL, 1, NULL, NULL, NULL, NULL, 0, NULL, 0, 1, 0, '', 0, 1, '2026-10-22 11:27:05', 1, '2026-11-04 11:46:36'),
(2, 'SUPPORT_ROOT', '系统支撑', 1, 0, 200, '/support', NULL, 1, NULL, NULL, NULL, NULL, 0, NULL, 0, 1, 0, '', 0, 1, '2026-10-22 11:27:05', 1, '2026-11-04 11:46:44'),
(4, 'USER', '用户管理', 2, 1, 1, '/system/user/index', '/system/user/index.vue', 1, NULL, NULL, NULL, NULL, 0, NULL, 0, 1, 0, NULL, 0, 1, '2026-10-22 11:27:05', 1, '2026-11-14 09:58:48'),
(6, 'POSITION', '岗位管理', 2, 1, 1, '/system/position/list', '/system/position/list.vue', 1, NULL, NULL, NULL, NULL, 0, NULL, 0, 1, 0, NULL, 0, 1, '2026-10-22 11:27:05', 1, '2026-11-14 09:58:48'),
(7, 'ROLE', '角色管理', 2, 1, 1, '/system/role/index', '/system/role/index.vue', 1, NULL, NULL, NULL, NULL, 0, NULL, 0, 1, 0, NULL, 0, 1, '2026-10-22 11:27:05', 1, '2026-11-14 09:58:48'),
(8, 'MENU', '菜单管理', 2, 1, 1, '/system/menu/list', '/system/menu/list.vue', 1, NULL, NULL, NULL, NULL, 0, NULL, 0, 1, 0, NULL, 0, 1, '2026-10-22 11:27:05', 1, '2026-11-14 09:58:48'),
(9, 'MESSAGE', '消息管理', 2, 2, 1, '/support/message/list', '/support/message/list.vue', 1, NULL, NULL, NULL, NULL, 0, NULL, 0, 1, 0, NULL, 0, 1, '2026-10-22 11:27:05', 1, '2026-11-14 09:58:48'),
(10, 'SUPPORT_CHANGE_LOG', '更新日志', 2, 2, 1, '/support/change-log/list', '/support/change-log/list.vue', 1, NULL, NULL, NULL, NULL, 0, NULL, 0, 1, 0, NULL, 0, 1, '2026-10-22 11:27:05', 1, '2026-11-14 09:58:48'),
(11, 'SUPPORT_CODE_GENERATOR', '代码生成', 2, 2, 1, '/support/code-generator/list', '/support/code-generator/list.vue', 1, NULL, NULL, NULL, NULL, 0, NULL, 0, 1, 0, NULL, 0, 1, '2026-10-22 11:27:05', 1, '2026-11-14 09:58:48'),
(12, 'SUPPORT_CONFIG', '参数配置', 2, 2, 1, '/support/config/list', '/support/config/list.vue', 1, NULL, NULL, NULL, NULL, 0, NULL, 0, 1, 0, NULL, 0, 1, '2026-10-22 11:27:05', 1, '2026-11-14 09:58:48'),
(13, 'SUPPORT_DATA_CHANGE_LOG', '数据变更', 2, 2, 1, '/support/data-change-log/list', '/support/data-change-log/list.vue', 1, NULL, NULL, NULL, NULL, 0, NULL, 0, 1, 0, NULL, 0, 1, '2026-10-22 11:27:05', 1, '2026-11-14 09:58:48'),
(14, 'SUPPORT_DICT', '字典管理', 2, 2, 1, '/support/dict/index', '/support/dict/index.vue', 1, NULL, NULL, NULL, NULL, 0, NULL, 0, 1, 0, NULL, 0, 1, '2026-10-22 11:27:05', 1, '2026-11-14 09:58:48'),
(15, 'SUPPORT_ERROR_LOG', '错误日志', 2, 2, 1, '/support/error-log/list', '/support/error-log/list.vue', 1, NULL, NULL, NULL, NULL, 0, NULL, 0, 1, 0, NULL, 0, 1, '2026-10-22 11:27:05', 1, '2026-11-14 09:58:48'),
(16, 'SUPPORT_FEEDBACK', '意见反馈', 2, 2, 1, '/support/feedback/list', '/support/feedback/list.vue', 1, NULL, NULL, NULL, NULL, 0, NULL, 0, 1, 0, NULL, 0, 1, '2026-10-22 11:27:05', 1, '2026-11-14 09:58:48'),
(17, 'SUPPORT_FILE', '文件管理', 2, 2, 1, '/support/file/list', '/support/file/list.vue', 1, NULL, NULL, NULL, NULL, 0, NULL, 0, 1, 0, NULL, 0, 1, '2026-10-22 11:27:05', 1, '2026-11-14 09:58:48'),
(18, 'SUPPORT_HEART_BEAT', '服务心跳', 2, 2, 1, '/support/heart-beat/list', '/support/heart-beat/list.vue', 1, NULL, NULL, NULL, NULL, 0, NULL, 0, 1, 0, NULL, 0, 1, '2026-10-22 11:27:05', 1, '2026-11-14 09:58:48'),
(19, 'SUPPORT_HELP_DOC_MANAGEMENT', '帮助中心', 2, 2, 1, '/support/help-doc/management/list', '/support/help-doc/management/list.vue', 1, NULL, NULL, NULL, NULL, 0, NULL, 0, 1, 0, NULL, 0, 1, '2026-10-22 11:27:05', 1, '2026-11-14 09:58:48'),
(20, 'SUPPORT_LOGIN_LOG', '登录日志', 2, 2, 1, '/support/login-log/list', '/support/login-log/list.vue', 1, NULL, NULL, NULL, NULL, 0, NULL, 0, 1, 0, NULL, 0, 1, '2026-10-22 11:27:05', 1, '2026-11-14 09:58:48'),
(21, 'SUPPORT_OPERATE_LOG', '操作日志', 2, 2, 1, '/support/operate-log/list', '/support/operate-log/list.vue', 1, NULL, NULL, NULL, NULL, 0, NULL, 0, 1, 0, NULL, 0, 1, '2026-10-22 11:27:05', 1, '2026-11-14 09:58:48'),
(22, 'SUPPORT_RELOAD', '热加载', 2, 2, 1, '/support/reload/list', '/support/reload/list.vue', 1, NULL, NULL, NULL, NULL, 0, NULL, 0, 1, 0, NULL, 0, 1, '2026-10-22 11:27:05', 1, '2026-11-14 09:58:48'),
(23, 'SUPPORT_SERIAL_NUMBER', '序列号', 2, 2, 1, '/support/serial-number/list', '/support/serial-number/list.vue', 1, NULL, NULL, NULL, NULL, 0, NULL, 0, 1, 0, NULL, 0, 1, '2026-10-22 11:27:05', 1, '2026-11-14 09:58:48'),
(24, 'SUPPORT_CACHE', '缓存管理', 2, 2, 1, '/support/cache/list', '/support/cache/list.vue', 1, NULL, NULL, NULL, NULL, 0, NULL, 0, 1, 0, NULL, 0, 1, '2026-10-22 11:27:05', 1, '2026-11-14 09:58:48'),
(25, 'SUPPORT_LEVEL3PROTECT_CONFIG', '安全配置', 2, 2, 1, '/support/level3protect/config/index', '/support/level3protect/config/index.vue', 1, NULL, NULL, NULL, NULL, 0, NULL, 0, 1, 0, NULL, 0, 1, '2026-10-22 11:27:05', 1, '2026-11-14 09:58:48'),
(26, 'SUPPORT_API_ENCRYPT', '接口加密', 2, 2, 1, '/support/api-encrypt/api-encrypt-index', '/support/api-encrypt/api-encrypt-index.vue', 1, NULL, NULL, NULL, NULL, 0, NULL, 0, 1, 0, NULL, 0, 1, '2026-10-22 11:27:05', 1, '2026-11-14 09:58:48'),
(27, '', 'support:apiEncrypt:manage', 3, 26, 1, NULL, NULL, 1, 'support:apiEncrypt:manage', 'support:apiEncrypt:manage', NULL, 26, 0, NULL, 0, 1, 0, NULL, 0, 1, '2026-10-22 11:27:05', 1, '2026-10-22 11:27:05'),
(28, '', 'support:cache:delete', 3, 24, 1, NULL, NULL, 1, 'support:cache:delete', 'support:cache:delete', NULL, 24, 0, NULL, 0, 1, 0, NULL, 0, 1, '2026-10-22 11:27:05', 1, '2026-10-22 11:27:05'),
(29, '', 'support:cache:keys', 3, 24, 1, NULL, NULL, 1, 'support:cache:keys', 'support:cache:keys', NULL, 24, 0, NULL, 0, 1, 0, NULL, 0, 1, '2026-10-22 11:27:05', 1, '2026-10-22 11:27:05'),
(30, '', 'support:changeLog:add', 3, 10, 1, NULL, NULL, 1, 'support:changeLog:add', 'support:changeLog:add', NULL, 10, 0, NULL, 0, 1, 0, NULL, 0, 1, '2026-10-22 11:27:05', 1, '2026-10-22 11:27:05'),
(31, '', 'support:changeLog:batchDelete', 3, 10, 1, NULL, NULL, 1, 'support:changeLog:batchDelete', 'support:changeLog:batchDelete', NULL, 10, 0, NULL, 0, 1, 0, NULL, 0, 1, '2026-10-22 11:27:05', 1, '2026-10-22 11:27:05'),
(32, '', 'support:changeLog:delete', 3, 10, 1, NULL, NULL, 1, 'support:changeLog:delete', 'support:changeLog:delete', NULL, 10, 0, NULL, 0, 1, 0, NULL, 0, 1, '2026-10-22 11:27:05', 1, '2026-10-22 11:27:05'),
(33, '', 'support:changeLog:query', 3, 10, 1, NULL, NULL, 1, 'support:changeLog:query', 'support:changeLog:query', NULL, 10, 0, NULL, 0, 1, 0, NULL, 0, 1, '2026-10-22 11:27:05', 1, '2026-10-22 11:27:05'),
(34, '', 'support:changeLog:update', 3, 10, 1, NULL, NULL, 1, 'support:changeLog:update', 'support:changeLog:update', NULL, 10, 0, NULL, 0, 1, 0, NULL, 0, 1, '2026-10-22 11:27:05', 1, '2026-10-22 11:27:05'),
(35, '', 'support:codeGenerator:manage', 3, 11, 1, NULL, NULL, 1, 'support:codeGenerator:manage', 'support:codeGenerator:manage', NULL, 11, 0, NULL, 0, 1, 0, NULL, 0, 1, '2026-10-22 11:27:05', 1, '2026-10-22 11:27:05'),
(36, '', 'support:config:add', 3, 12, 1, NULL, NULL, 1, 'support:config:add', 'support:config:add', NULL, 12, 0, NULL, 0, 1, 0, NULL, 0, 1, '2026-10-22 11:27:05', 1, '2026-10-22 11:27:05'),
(37, '', 'support:config:query', 3, 12, 1, NULL, NULL, 1, 'support:config:query', 'support:config:query', NULL, 12, 0, NULL, 0, 1, 0, NULL, 0, 1, '2026-10-22 11:27:05', 1, '2026-10-22 11:27:05'),
(38, '', 'support:config:update', 3, 12, 1, NULL, NULL, 1, 'support:config:update', 'support:config:update', NULL, 12, 0, NULL, 0, 1, 0, NULL, 0, 1, '2026-10-22 11:27:05', 1, '2026-10-22 11:27:05'),
(39, '', 'support:dataChangeLog:detail', 3, 13, 1, NULL, NULL, 1, 'support:dataChangeLog:detail', 'support:dataChangeLog:detail', NULL, 13, 0, NULL, 0, 1, 0, NULL, 0, 1, '2026-10-22 11:27:05', 1, '2026-10-22 11:27:05'),
(40, '', 'support:dataChangeLog:export', 3, 13, 1, NULL, NULL, 1, 'support:dataChangeLog:export', 'support:dataChangeLog:export', NULL, 13, 0, NULL, 0, 1, 0, NULL, 0, 1, '2026-10-22 11:27:05', 1, '2026-10-22 11:27:05'),
(41, '', 'support:dataChangeLog:query', 3, 13, 1, NULL, NULL, 1, 'support:dataChangeLog:query', 'support:dataChangeLog:query', NULL, 13, 0, NULL, 0, 1, 0, NULL, 0, 1, '2026-10-22 11:27:05', 1, '2026-10-22 11:27:05'),
(42, '', 'support:dataMasking:query', 3, 2, 1, NULL, NULL, 1, 'support:dataMasking:query', 'support:dataMasking:query', NULL, 2, 0, NULL, 0, 1, 0, NULL, 0, 1, '2026-10-22 11:27:05', 1, '2026-10-22 11:27:05'),
(43, '', 'support:dict:add', 3, 14, 1, NULL, NULL, 1, 'support:dict:add', 'support:dict:add', NULL, 14, 0, NULL, 0, 1, 0, NULL, 0, 1, '2026-10-22 11:27:05', 1, '2026-10-22 11:27:05'),
(44, '', 'support:dict:delete', 3, 14, 1, NULL, NULL, 1, 'support:dict:delete', 'support:dict:delete', NULL, 14, 0, NULL, 0, 1, 0, NULL, 0, 1, '2026-10-22 11:27:05', 1, '2026-10-22 11:27:05'),
(45, '', 'support:dict:query', 3, 14, 1, NULL, NULL, 1, 'support:dict:query', 'support:dict:query', NULL, 14, 0, NULL, 0, 1, 0, NULL, 0, 1, '2026-10-22 11:27:05', 1, '2026-10-22 11:27:05'),
(46, '', 'support:dict:update', 3, 14, 1, NULL, NULL, 1, 'support:dict:update', 'support:dict:update', NULL, 14, 0, NULL, 0, 1, 0, NULL, 0, 1, '2026-10-22 11:27:05', 1, '2026-10-22 11:27:05'),
(47, '', 'support:dict:updateDisabled', 3, 14, 1, NULL, NULL, 1, 'support:dict:updateDisabled', 'support:dict:updateDisabled', NULL, 14, 0, NULL, 0, 1, 0, NULL, 0, 1, '2026-10-22 11:27:05', 1, '2026-10-22 11:27:05'),
(48, '', 'support:dictData:add', 3, 2, 1, NULL, NULL, 1, 'support:dictData:add', 'support:dictData:add', NULL, 2, 0, NULL, 0, 1, 0, NULL, 0, 1, '2026-10-22 11:27:05', 1, '2026-10-22 11:27:05'),
(49, '', 'support:dictData:delete', 3, 2, 1, NULL, NULL, 1, 'support:dictData:delete', 'support:dictData:delete', NULL, 2, 0, NULL, 0, 1, 0, NULL, 0, 1, '2026-10-22 11:27:05', 1, '2026-10-22 11:27:05'),
(50, '', 'support:dictData:query', 3, 2, 1, NULL, NULL, 1, 'support:dictData:query', 'support:dictData:query', NULL, 2, 0, NULL, 0, 1, 0, NULL, 0, 1, '2026-10-22 11:27:05', 1, '2026-10-22 11:27:05'),
(51, '', 'support:dictData:update', 3, 2, 1, NULL, NULL, 1, 'support:dictData:update', 'support:dictData:update', NULL, 2, 0, NULL, 0, 1, 0, NULL, 0, 1, '2026-10-22 11:27:05', 1, '2026-10-22 11:27:05'),
(52, '', 'support:dictData:updateDisabled', 3, 2, 1, NULL, NULL, 1, 'support:dictData:updateDisabled', 'support:dictData:updateDisabled', NULL, 2, 0, NULL, 0, 1, 0, NULL, 0, 1, '2026-10-22 11:27:05', 1, '2026-10-22 11:27:05'),
(53, '', 'support:errorLog:detail', 3, 15, 1, NULL, NULL, 1, 'support:errorLog:detail', 'support:errorLog:detail', NULL, 15, 0, NULL, 0, 1, 0, NULL, 0, 1, '2026-10-22 11:27:05', 1, '2026-10-22 11:27:05'),
(54, '', 'support:errorLog:export', 3, 15, 1, NULL, NULL, 1, 'support:errorLog:export', 'support:errorLog:export', NULL, 15, 0, NULL, 0, 1, 0, NULL, 0, 1, '2026-10-22 11:27:05', 1, '2026-10-22 11:27:05'),
(55, '', 'support:errorLog:query', 3, 15, 1, NULL, NULL, 1, 'support:errorLog:query', 'support:errorLog:query', NULL, 15, 0, NULL, 0, 1, 0, NULL, 0, 1, '2026-10-22 11:27:05', 1, '2026-10-22 11:27:05'),
(56, '', 'support:feedback:add', 3, 16, 1, NULL, NULL, 1, 'support:feedback:add', 'support:feedback:add', NULL, 16, 0, NULL, 0, 1, 0, NULL, 0, 1, '2026-10-22 11:27:05', 1, '2026-10-22 11:27:05'),
(57, '', 'support:feedback:query', 3, 16, 1, NULL, NULL, 1, 'support:feedback:query', 'support:feedback:query', NULL, 16, 0, NULL, 0, 1, 0, NULL, 0, 1, '2026-10-22 11:27:05', 1, '2026-10-22 11:27:05'),
(58, '', 'support:file:query', 3, 17, 1, NULL, NULL, 1, 'support:file:query', 'support:file:query', NULL, 17, 0, NULL, 0, 1, 0, NULL, 0, 1, '2026-10-22 11:27:05', 1, '2026-10-22 11:27:05'),
(59, '', 'support:file:upload', 3, 17, 1, NULL, NULL, 1, 'support:file:upload', 'support:file:upload', NULL, 17, 0, NULL, 0, 1, 0, NULL, 0, 1, '2026-10-22 11:27:05', 1, '2026-10-22 11:27:05'),
(60, '', 'support:heartBeat:query', 3, 18, 1, NULL, NULL, 1, 'support:heartBeat:query', 'support:heartBeat:query', NULL, 18, 0, NULL, 0, 1, 0, NULL, 0, 1, '2026-10-22 11:27:05', 1, '2026-10-22 11:27:05'),
(61, '', 'support:helpDoc:add', 3, 19, 1, NULL, NULL, 1, 'support:helpDoc:add', 'support:helpDoc:add', NULL, 19, 0, NULL, 0, 1, 0, NULL, 0, 1, '2026-10-22 11:27:05', 1, '2026-10-22 11:27:05'),
(62, '', 'support:helpDoc:delete', 3, 19, 1, NULL, NULL, 1, 'support:helpDoc:delete', 'support:helpDoc:delete', NULL, 19, 0, NULL, 0, 1, 0, NULL, 0, 1, '2026-10-22 11:27:05', 1, '2026-10-22 11:27:05'),
(63, '', 'support:helpDoc:query', 3, 19, 1, NULL, NULL, 1, 'support:helpDoc:query', 'support:helpDoc:query', NULL, 19, 0, NULL, 0, 1, 0, NULL, 0, 1, '2026-10-22 11:27:05', 1, '2026-10-22 11:27:05'),
(64, '', 'support:helpDoc:update', 3, 19, 1, NULL, NULL, 1, 'support:helpDoc:update', 'support:helpDoc:update', NULL, 19, 0, NULL, 0, 1, 0, NULL, 0, 1, '2026-10-22 11:27:05', 1, '2026-10-22 11:27:05'),
(65, '', 'support:loginLog:detail', 3, 20, 1, NULL, NULL, 1, 'support:loginLog:detail', 'support:loginLog:detail', NULL, 20, 0, NULL, 0, 1, 0, NULL, 0, 1, '2026-10-22 11:27:05', 1, '2026-10-22 11:27:05'),
(66, '', 'support:loginLog:export', 3, 20, 1, NULL, NULL, 1, 'support:loginLog:export', 'support:loginLog:export', NULL, 20, 0, NULL, 0, 1, 0, NULL, 0, 1, '2026-10-22 11:27:05', 1, '2026-10-22 11:27:05'),
(67, '', 'support:loginLog:query', 3, 20, 1, NULL, NULL, 1, 'support:loginLog:query', 'support:loginLog:query', NULL, 20, 0, NULL, 0, 1, 0, NULL, 0, 1, '2026-10-22 11:27:05', 1, '2026-10-22 11:27:05'),
(68, '', 'support:message:query', 3, 2, 1, NULL, NULL, 1, 'support:message:query', 'support:message:query', NULL, 2, 0, NULL, 0, 1, 0, NULL, 0, 1, '2026-10-22 11:27:05', 1, '2026-10-22 11:27:05'),
(69, '', 'support:message:update', 3, 2, 1, NULL, NULL, 1, 'support:message:update', 'support:message:update', NULL, 2, 0, NULL, 0, 1, 0, NULL, 0, 1, '2026-10-22 11:27:05', 1, '2026-10-22 11:27:05'),
(70, '', 'support:operateLog:detail', 3, 21, 1, NULL, NULL, 1, 'support:operateLog:detail', 'support:operateLog:detail', NULL, 21, 0, NULL, 0, 1, 0, NULL, 0, 1, '2026-10-22 11:27:05', 1, '2026-10-22 11:27:05'),
(71, '', 'support:operateLog:export', 3, 21, 1, NULL, NULL, 1, 'support:operateLog:export', 'support:operateLog:export', NULL, 21, 0, NULL, 0, 1, 0, NULL, 0, 1, '2026-10-22 11:27:05', 1, '2026-10-22 11:27:05'),
(72, '', 'support:operateLog:query', 3, 21, 1, NULL, NULL, 1, 'support:operateLog:query', 'support:operateLog:query', NULL, 21, 0, NULL, 0, 1, 0, NULL, 0, 1, '2026-10-22 11:27:05', 1, '2026-10-22 11:27:05'),
(73, '', 'support:protect:delete', 3, 25, 1, NULL, NULL, 1, 'support:protect:delete', 'support:protect:delete', NULL, 25, 0, NULL, 0, 1, 0, NULL, 0, 1, '2026-10-22 11:27:05', 1, '2026-10-22 11:27:05'),
(74, '', 'support:protect:query', 3, 25, 1, NULL, NULL, 1, 'support:protect:query', 'support:protect:query', NULL, 25, 0, NULL, 0, 1, 0, NULL, 0, 1, '2026-10-22 11:27:05', 1, '2026-10-22 11:27:05'),
(75, '', 'support:protect:update', 3, 25, 1, NULL, NULL, 1, 'support:protect:update', 'support:protect:update', NULL, 25, 0, NULL, 0, 1, 0, NULL, 0, 1, '2026-10-22 11:27:05', 1, '2026-10-22 11:27:05'),
(76, '', 'support:reload:query', 3, 22, 1, NULL, NULL, 1, 'support:reload:query', 'support:reload:query', NULL, 22, 0, NULL, 0, 1, 0, NULL, 0, 1, '2026-10-22 11:27:05', 1, '2026-10-22 11:27:05'),
(77, '', 'support:reload:result', 3, 22, 1, NULL, NULL, 1, 'support:reload:result', 'support:reload:result', NULL, 22, 0, NULL, 0, 1, 0, NULL, 0, 1, '2026-10-22 11:27:05', 1, '2026-10-22 11:27:05'),
(78, '', 'support:reload:update', 3, 22, 1, NULL, NULL, 1, 'support:reload:update', 'support:reload:update', NULL, 22, 0, NULL, 0, 1, 0, NULL, 0, 1, '2026-10-22 11:27:05', 1, '2026-10-22 11:27:05'),
(79, '', 'support:serialNumber:generate', 3, 23, 1, NULL, NULL, 1, 'support:serialNumber:generate', 'support:serialNumber:generate', NULL, 23, 0, NULL, 0, 1, 0, NULL, 0, 1, '2026-10-22 11:27:05', 1, '2026-10-22 11:27:05'),
(80, '', 'support:serialNumber:query', 3, 23, 1, NULL, NULL, 1, 'support:serialNumber:query', 'support:serialNumber:query', NULL, 23, 0, NULL, 0, 1, 0, NULL, 0, 1, '2026-10-22 11:27:05', 1, '2026-10-22 11:27:05'),
(81, '', 'support:serialNumber:record', 3, 23, 1, NULL, NULL, 1, 'support:serialNumber:record', 'support:serialNumber:record', NULL, 23, 0, NULL, 0, 1, 0, NULL, 0, 1, '2026-10-22 11:27:05', 1, '2026-10-22 11:27:05'),
(82, '', 'support:tableColumn:delete', 3, 2, 1, NULL, NULL, 1, 'support:tableColumn:delete', 'support:tableColumn:delete', NULL, 2, 0, NULL, 0, 1, 0, NULL, 0, 1, '2026-10-22 11:27:05', 1, '2026-10-22 11:27:05'),
(83, '', 'support:tableColumn:query', 3, 2, 1, NULL, NULL, 1, 'support:tableColumn:query', 'support:tableColumn:query', NULL, 2, 0, NULL, 0, 1, 0, NULL, 0, 1, '2026-10-22 11:27:05', 1, '2026-10-22 11:27:05'),
(84, '', 'support:tableColumn:update', 3, 2, 1, NULL, NULL, 1, 'support:tableColumn:update', 'support:tableColumn:update', NULL, 2, 0, NULL, 0, 1, 0, NULL, 0, 1, '2026-10-22 11:27:05', 1, '2026-10-22 11:27:05'),
(85, '', 'system:menu:add', 3, 8, 1, NULL, NULL, 1, 'system:menu:add', 'system:menu:add', NULL, 8, 0, NULL, 0, 1, 0, NULL, 0, 1, '2026-10-22 11:27:05', 1, '2026-10-22 11:27:05'),
(86, '', 'system:menu:batchDelete', 3, 8, 1, NULL, NULL, 1, 'system:menu:batchDelete', 'system:menu:batchDelete', NULL, 8, 0, NULL, 0, 1, 0, NULL, 0, 1, '2026-10-22 11:27:05', 1, '2026-10-22 11:27:05'),
(87, '', 'system:menu:update', 3, 8, 1, NULL, NULL, 1, 'system:menu:update', 'system:menu:update', NULL, 8, 0, NULL, 0, 1, 0, NULL, 0, 1, '2026-10-22 11:27:05', 1, '2026-10-22 11:27:05'),
(88, '', 'system:message:delete', 3, 9, 1, NULL, NULL, 1, 'system:message:delete', 'system:message:delete', NULL, 9, 0, NULL, 0, 1, 0, NULL, 0, 1, '2026-10-22 11:27:05', 1, '2026-10-22 11:27:05'),
(89, '', 'system:message:query', 3, 9, 1, NULL, NULL, 1, 'system:message:query', 'system:message:query', NULL, 9, 0, NULL, 0, 1, 0, NULL, 0, 1, '2026-10-22 11:27:05', 1, '2026-10-22 11:27:05'),
(90, '', 'system:message:send', 3, 9, 1, NULL, NULL, 1, 'system:message:send', 'system:message:send', NULL, 9, 0, NULL, 0, 1, 0, NULL, 0, 1, '2026-10-22 11:27:05', 1, '2026-10-22 11:27:05'),
(94, '', 'system:role:add', 3, 7, 1, NULL, NULL, 1, 'system:role:add', 'system:role:add', NULL, 7, 0, NULL, 0, 1, 0, NULL, 0, 1, '2026-10-22 11:27:05', 1, '2026-10-22 11:27:05'),
(95, '', 'system:role:dataScope:update', 3, 7, 1, NULL, NULL, 1, 'system:role:dataScope:update', 'system:role:dataScope:update', NULL, 7, 0, NULL, 0, 1, 0, NULL, 0, 1, '2026-10-22 11:27:05', 1, '2026-10-22 11:27:05'),
(96, '', 'system:role:delete', 3, 7, 1, NULL, NULL, 1, 'system:role:delete', 'system:role:delete', NULL, 7, 0, NULL, 0, 1, 0, NULL, 0, 1, '2026-10-22 11:27:05', 1, '2026-10-22 11:27:05'),
(97, '', 'system:role:menu:update', 3, 7, 1, NULL, NULL, 1, 'system:role:menu:update', 'system:role:menu:update', NULL, 7, 0, NULL, 0, 1, 0, NULL, 0, 1, '2026-10-22 11:27:05', 1, '2026-10-22 11:27:05'),
(98, '', 'system:role:update', 3, 7, 1, NULL, NULL, 1, 'system:role:update', 'system:role:update', NULL, 7, 0, NULL, 0, 1, 0, NULL, 0, 1, '2026-10-22 11:27:05', 1, '2026-10-22 11:27:05'),
(99, '', 'system:role:user:add', 3, 7, 1, NULL, NULL, 1, 'system:role:user:add', 'system:role:user:add', NULL, 7, 0, NULL, 0, 1, 0, NULL, 0, 1, '2026-10-22 11:27:05', 1, '2026-10-22 11:27:05'),
(100, '', 'system:role:user:batch:delete', 3, 7, 1, NULL, NULL, 1, 'system:role:user:batch:delete', 'system:role:user:batch:delete', NULL, 7, 0, NULL, 0, 1, 0, NULL, 0, 1, '2026-10-22 11:27:05', 1, '2026-10-22 11:27:05'),
(101, '', 'system:role:user:delete', 3, 7, 1, NULL, NULL, 1, 'system:role:user:delete', 'system:role:user:delete', NULL, 7, 0, NULL, 0, 1, 0, NULL, 0, 1, '2026-10-22 11:27:05', 1, '2026-10-22 11:27:05'),
(102, '', 'system:user:add', 3, 4, 1, NULL, NULL, 1, 'system:user:add', 'system:user:add', NULL, 4, 0, NULL, 0, 1, 0, NULL, 0, 1, '2026-10-22 11:27:05', 1, '2026-10-22 11:27:05'),
(103, '', 'system:user:delete', 3, 4, 1, NULL, NULL, 1, 'system:user:delete', 'system:user:delete', NULL, 4, 0, NULL, 0, 1, 0, NULL, 0, 1, '2026-10-22 11:27:05', 1, '2026-10-22 11:27:05'),
(104, '', 'system:user:disabled', 3, 4, 1, NULL, NULL, 1, 'system:user:disabled', 'system:user:disabled', NULL, 4, 0, NULL, 0, 1, 0, NULL, 0, 1, '2026-10-22 11:27:05', 1, '2026-10-22 11:27:05'),
(5, 'DEPARTMENT', '部门管理', 2, 1, 2, '/system/department/list', '/system/department/list.vue', 1, NULL, NULL, NULL, NULL, 0, NULL, 0, 1, 0, NULL, 0, 1, '2026-01-01 00:00:00', 1, '2026-01-01 00:00:00'),
(501, '', 'system:department:query', 3, 5, 1, NULL, NULL, 1, 'system:department:query', 'system:department:query', NULL, 5, 0, NULL, 0, 1, 0, NULL, 0, 1, '2026-01-01 00:00:00', 1, '2026-01-01 00:00:00'),
(502, '', 'system:department:add', 3, 5, 2, NULL, NULL, 1, 'system:department:add', 'system:department:add', NULL, 5, 0, NULL, 0, 1, 0, NULL, 0, 1, '2026-01-01 00:00:00', 1, '2026-01-01 00:00:00'),
(503, '', 'system:department:update', 3, 5, 3, NULL, NULL, 1, 'system:department:update', 'system:department:update', NULL, 5, 0, NULL, 0, 1, 0, NULL, 0, 1, '2026-01-01 00:00:00', 1, '2026-01-01 00:00:00'),
(504, '', 'system:department:delete', 3, 5, 4, NULL, NULL, 1, 'system:department:delete', 'system:department:delete', NULL, 5, 0, NULL, 0, 1, 0, NULL, 0, 1, '2026-01-01 00:00:00', 1, '2026-01-01 00:00:00'),
(505, '', 'system:user:updateDepartment', 3, 4, 10, NULL, NULL, 1, 'system:user:updateDepartment', 'system:user:updateDepartment', NULL, 4, 0, NULL, 0, 1, 0, NULL, 0, 1, '2026-01-01 00:00:00', 1, '2026-01-01 00:00:00'),
(3, 'USER_GROUP', '用户分组', 2, 1, 5, '/system/user-group/list', '/system/user-group/list.vue', 1, NULL, NULL, NULL, NULL, 0, NULL, 0, 1, 0, NULL, 0, 1, '2026-01-01 00:00:00', 1, '2026-01-01 00:00:00'),
(106, '', 'system:user:password:reset', 3, 4, 4, NULL, NULL, 1, 'system:user:password:reset', 'system:user:password:reset', NULL, 4, 0, NULL, 0, 1, 0, NULL, 0, 1, '2026-01-01 00:00:00', 1, '2026-01-01 00:00:00'),
(107, '', 'system:user:query', 3, 4, 5, NULL, NULL, 1, 'system:user:query', 'system:user:query', NULL, 4, 0, NULL, 0, 1, 0, NULL, 0, 1, '2026-01-01 00:00:00', 1, '2026-01-01 00:00:00'),
(108, '', 'system:user:update', 3, 4, 6, NULL, NULL, 1, 'system:user:update', 'system:user:update', NULL, 4, 0, NULL, 0, 1, 0, NULL, 0, 1, '2026-01-01 00:00:00', 1, '2026-01-01 00:00:00'),
(109, '', '原始变更快照', 3, 13, 4, NULL, NULL, 1, 'support:dataChangeLog:raw', 'support:dataChangeLog:raw', NULL, 13, 0, NULL, 0, 1, 0, NULL, 0, 1, '2026-01-01 00:00:00', 1, '2026-01-01 00:00:00'),
(110, '', '受限异常堆栈', 3, 15, 4, NULL, NULL, 1, 'support:errorLog:stack', 'support:errorLog:stack', NULL, 15, 0, NULL, 0, 1, 0, NULL, 0, 1, '2026-01-01 00:00:00', 1, '2026-01-01 00:00:00'),
(506, '', '查询', 3, 6, 1, NULL, NULL, 1, 'system:position:query', 'system:position:query', NULL, 6, 0, NULL, 0, 1, 0, NULL, 0, 1, '2026-01-01 00:00:00', 1, '2026-01-01 00:00:00'),
(507, '', '新增', 3, 6, 2, NULL, NULL, 1, 'system:position:add', 'system:position:add', NULL, 6, 0, NULL, 0, 1, 0, NULL, 0, 1, '2026-01-01 00:00:00', 1, '2026-01-01 00:00:00'),
(508, '', '修改', 3, 6, 3, NULL, NULL, 1, 'system:position:update', 'system:position:update', NULL, 6, 0, NULL, 0, 1, 0, NULL, 0, 1, '2026-01-01 00:00:00', 1, '2026-01-01 00:00:00'),
(509, '', '删除', 3, 6, 4, NULL, NULL, 1, 'system:position:delete', 'system:position:delete', NULL, 6, 0, NULL, 0, 1, 0, NULL, 0, 1, '2026-01-01 00:00:00', 1, '2026-01-01 00:00:00'),
(510, '', '查询', 3, 7, 1, NULL, NULL, 1, 'system:role:query', 'system:role:query', NULL, 7, 0, NULL, 0, 1, 0, NULL, 0, 1, '2026-01-01 00:00:00', 1, '2026-01-01 00:00:00'),
(511, '', '查询', 3, 8, 1, NULL, NULL, 1, 'system:menu:query', 'system:menu:query', NULL, 8, 0, NULL, 0, 1, 0, NULL, 0, 1, '2026-01-01 00:00:00', 1, '2026-01-01 00:00:00'),
(512, '', '查询', 3, 3, 1, NULL, NULL, 1, 'system:userGroup:query', 'system:userGroup:query', NULL, 3, 0, NULL, 0, 1, 0, NULL, 0, 1, '2026-01-01 00:00:00', 1, '2026-01-01 00:00:00'),
(513, '', '新增', 3, 3, 2, NULL, NULL, 1, 'system:userGroup:add', 'system:userGroup:add', NULL, 3, 0, NULL, 0, 1, 0, NULL, 0, 1, '2026-01-01 00:00:00', 1, '2026-01-01 00:00:00'),
(514, '', '修改', 3, 3, 3, NULL, NULL, 1, 'system:userGroup:update', 'system:userGroup:update', NULL, 3, 0, NULL, 0, 1, 0, NULL, 0, 1, '2026-01-01 00:00:00', 1, '2026-01-01 00:00:00'),
(515, '', '删除', 3, 3, 4, NULL, NULL, 1, 'system:userGroup:delete', 'system:userGroup:delete', NULL, 3, 0, NULL, 0, 1, 0, NULL, 0, 1, '2026-01-01 00:00:00', 1, '2026-01-01 00:00:00'),
(516, '', '成员管理', 3, 3, 5, NULL, NULL, 1, 'system:userGroup:member', 'system:userGroup:member', NULL, 3, 0, NULL, 0, 1, 0, NULL, 0, 1, '2026-01-01 00:00:00', 1, '2026-01-01 00:00:00'),
(517, '', '个人授权', 3, 4, 11, NULL, NULL, 1, 'system:user:permission:update', 'system:user:permission:update', NULL, 4, 0, NULL, 0, 1, 0, NULL, 0, 1, '2026-12-21 00:00:00', 1, '2026-12-21 00:00:00'),
(518, '', '字段权限', 3, 7, 2, NULL, NULL, 1, 'system:role:field:update', 'system:role:field:update', NULL, 7, 0, NULL, 0, 1, 0, NULL, 0, 1, '2026-12-21 00:00:00', 1, '2026-12-21 00:00:00');

INSERT INTO `role_menu` (`id`, `role_id`, `menu_id`, `deleted`, `create_by`, `create_time`, `update_by`, `update_time`) VALUES
(1, 1, 1, 0, 1, '2026-01-01 00:00:00', 1, '2026-01-01 00:00:00'),
(2, 1, 2, 0, 1, '2026-01-01 00:00:00', 1, '2026-01-01 00:00:00'),
(3, 1, 4, 0, 1, '2026-01-01 00:00:00', 1, '2026-01-01 00:00:00'),
(4, 1, 6, 0, 1, '2026-01-01 00:00:00', 1, '2026-01-01 00:00:00'),
(5, 1, 7, 0, 1, '2026-01-01 00:00:00', 1, '2026-01-01 00:00:00'),
(6, 1, 8, 0, 1, '2026-01-01 00:00:00', 1, '2026-01-01 00:00:00'),
(7, 1, 9, 0, 1, '2026-01-01 00:00:00', 1, '2026-01-01 00:00:00'),
(8, 1, 10, 0, 1, '2026-01-01 00:00:00', 1, '2026-01-01 00:00:00'),
(9, 1, 11, 0, 1, '2026-01-01 00:00:00', 1, '2026-01-01 00:00:00'),
(10, 1, 12, 0, 1, '2026-01-01 00:00:00', 1, '2026-01-01 00:00:00'),
(11, 1, 13, 0, 1, '2026-01-01 00:00:00', 1, '2026-01-01 00:00:00'),
(12, 1, 14, 0, 1, '2026-01-01 00:00:00', 1, '2026-01-01 00:00:00'),
(13, 1, 15, 0, 1, '2026-01-01 00:00:00', 1, '2026-01-01 00:00:00'),
(14, 1, 16, 0, 1, '2026-01-01 00:00:00', 1, '2026-01-01 00:00:00'),
(15, 1, 17, 0, 1, '2026-01-01 00:00:00', 1, '2026-01-01 00:00:00'),
(16, 1, 18, 0, 1, '2026-01-01 00:00:00', 1, '2026-01-01 00:00:00'),
(17, 1, 19, 0, 1, '2026-01-01 00:00:00', 1, '2026-01-01 00:00:00'),
(18, 1, 20, 0, 1, '2026-01-01 00:00:00', 1, '2026-01-01 00:00:00'),
(19, 1, 21, 0, 1, '2026-01-01 00:00:00', 1, '2026-01-01 00:00:00'),
(20, 1, 22, 0, 1, '2026-01-01 00:00:00', 1, '2026-01-01 00:00:00'),
(21, 1, 23, 0, 1, '2026-01-01 00:00:00', 1, '2026-01-01 00:00:00'),
(22, 1, 24, 0, 1, '2026-01-01 00:00:00', 1, '2026-01-01 00:00:00'),
(23, 1, 25, 0, 1, '2026-01-01 00:00:00', 1, '2026-01-01 00:00:00'),
(24, 1, 26, 0, 1, '2026-01-01 00:00:00', 1, '2026-01-01 00:00:00'),
(25, 1, 27, 0, 1, '2026-01-01 00:00:00', 1, '2026-01-01 00:00:00'),
(26, 1, 28, 0, 1, '2026-01-01 00:00:00', 1, '2026-01-01 00:00:00'),
(27, 1, 29, 0, 1, '2026-01-01 00:00:00', 1, '2026-01-01 00:00:00'),
(28, 1, 30, 0, 1, '2026-01-01 00:00:00', 1, '2026-01-01 00:00:00'),
(29, 1, 31, 0, 1, '2026-01-01 00:00:00', 1, '2026-01-01 00:00:00'),
(30, 1, 32, 0, 1, '2026-01-01 00:00:00', 1, '2026-01-01 00:00:00'),
(31, 1, 33, 0, 1, '2026-01-01 00:00:00', 1, '2026-01-01 00:00:00'),
(32, 1, 34, 0, 1, '2026-01-01 00:00:00', 1, '2026-01-01 00:00:00'),
(33, 1, 35, 0, 1, '2026-01-01 00:00:00', 1, '2026-01-01 00:00:00'),
(34, 1, 36, 0, 1, '2026-01-01 00:00:00', 1, '2026-01-01 00:00:00'),
(35, 1, 37, 0, 1, '2026-01-01 00:00:00', 1, '2026-01-01 00:00:00'),
(36, 1, 38, 0, 1, '2026-01-01 00:00:00', 1, '2026-01-01 00:00:00'),
(37, 1, 39, 0, 1, '2026-01-01 00:00:00', 1, '2026-01-01 00:00:00'),
(38, 1, 40, 0, 1, '2026-01-01 00:00:00', 1, '2026-01-01 00:00:00'),
(39, 1, 41, 0, 1, '2026-01-01 00:00:00', 1, '2026-01-01 00:00:00'),
(40, 1, 42, 0, 1, '2026-01-01 00:00:00', 1, '2026-01-01 00:00:00'),
(41, 1, 43, 0, 1, '2026-01-01 00:00:00', 1, '2026-01-01 00:00:00'),
(42, 1, 44, 0, 1, '2026-01-01 00:00:00', 1, '2026-01-01 00:00:00'),
(43, 1, 45, 0, 1, '2026-01-01 00:00:00', 1, '2026-01-01 00:00:00'),
(44, 1, 46, 0, 1, '2026-01-01 00:00:00', 1, '2026-01-01 00:00:00'),
(45, 1, 47, 0, 1, '2026-01-01 00:00:00', 1, '2026-01-01 00:00:00'),
(46, 1, 48, 0, 1, '2026-01-01 00:00:00', 1, '2026-01-01 00:00:00'),
(47, 1, 49, 0, 1, '2026-01-01 00:00:00', 1, '2026-01-01 00:00:00'),
(48, 1, 50, 0, 1, '2026-01-01 00:00:00', 1, '2026-01-01 00:00:00'),
(49, 1, 51, 0, 1, '2026-01-01 00:00:00', 1, '2026-01-01 00:00:00'),
(50, 1, 52, 0, 1, '2026-01-01 00:00:00', 1, '2026-01-01 00:00:00'),
(51, 1, 53, 0, 1, '2026-01-01 00:00:00', 1, '2026-01-01 00:00:00'),
(52, 1, 54, 0, 1, '2026-01-01 00:00:00', 1, '2026-01-01 00:00:00'),
(53, 1, 55, 0, 1, '2026-01-01 00:00:00', 1, '2026-01-01 00:00:00'),
(54, 1, 56, 0, 1, '2026-01-01 00:00:00', 1, '2026-01-01 00:00:00'),
(55, 1, 57, 0, 1, '2026-01-01 00:00:00', 1, '2026-01-01 00:00:00'),
(56, 1, 58, 0, 1, '2026-01-01 00:00:00', 1, '2026-01-01 00:00:00'),
(57, 1, 59, 0, 1, '2026-01-01 00:00:00', 1, '2026-01-01 00:00:00'),
(58, 1, 60, 0, 1, '2026-01-01 00:00:00', 1, '2026-01-01 00:00:00'),
(59, 1, 61, 0, 1, '2026-01-01 00:00:00', 1, '2026-01-01 00:00:00'),
(60, 1, 62, 0, 1, '2026-01-01 00:00:00', 1, '2026-01-01 00:00:00'),
(61, 1, 63, 0, 1, '2026-01-01 00:00:00', 1, '2026-01-01 00:00:00'),
(62, 1, 64, 0, 1, '2026-01-01 00:00:00', 1, '2026-01-01 00:00:00'),
(63, 1, 65, 0, 1, '2026-01-01 00:00:00', 1, '2026-01-01 00:00:00'),
(64, 1, 66, 0, 1, '2026-01-01 00:00:00', 1, '2026-01-01 00:00:00'),
(65, 1, 67, 0, 1, '2026-01-01 00:00:00', 1, '2026-01-01 00:00:00'),
(66, 1, 68, 0, 1, '2026-01-01 00:00:00', 1, '2026-01-01 00:00:00'),
(67, 1, 69, 0, 1, '2026-01-01 00:00:00', 1, '2026-01-01 00:00:00'),
(68, 1, 70, 0, 1, '2026-01-01 00:00:00', 1, '2026-01-01 00:00:00'),
(69, 1, 71, 0, 1, '2026-01-01 00:00:00', 1, '2026-01-01 00:00:00'),
(70, 1, 72, 0, 1, '2026-01-01 00:00:00', 1, '2026-01-01 00:00:00'),
(71, 1, 73, 0, 1, '2026-01-01 00:00:00', 1, '2026-01-01 00:00:00'),
(72, 1, 74, 0, 1, '2026-01-01 00:00:00', 1, '2026-01-01 00:00:00'),
(73, 1, 75, 0, 1, '2026-01-01 00:00:00', 1, '2026-01-01 00:00:00'),
(74, 1, 76, 0, 1, '2026-01-01 00:00:00', 1, '2026-01-01 00:00:00'),
(75, 1, 77, 0, 1, '2026-01-01 00:00:00', 1, '2026-01-01 00:00:00'),
(76, 1, 78, 0, 1, '2026-01-01 00:00:00', 1, '2026-01-01 00:00:00'),
(77, 1, 79, 0, 1, '2026-01-01 00:00:00', 1, '2026-01-01 00:00:00'),
(78, 1, 80, 0, 1, '2026-01-01 00:00:00', 1, '2026-01-01 00:00:00'),
(79, 1, 81, 0, 1, '2026-01-01 00:00:00', 1, '2026-01-01 00:00:00'),
(80, 1, 82, 0, 1, '2026-01-01 00:00:00', 1, '2026-01-01 00:00:00'),
(81, 1, 83, 0, 1, '2026-01-01 00:00:00', 1, '2026-01-01 00:00:00'),
(82, 1, 84, 0, 1, '2026-01-01 00:00:00', 1, '2026-01-01 00:00:00'),
(83, 1, 85, 0, 1, '2026-01-01 00:00:00', 1, '2026-01-01 00:00:00'),
(84, 1, 86, 0, 1, '2026-01-01 00:00:00', 1, '2026-01-01 00:00:00'),
(85, 1, 87, 0, 1, '2026-01-01 00:00:00', 1, '2026-01-01 00:00:00'),
(86, 1, 88, 0, 1, '2026-01-01 00:00:00', 1, '2026-01-01 00:00:00'),
(87, 1, 89, 0, 1, '2026-01-01 00:00:00', 1, '2026-01-01 00:00:00'),
(88, 1, 90, 0, 1, '2026-01-01 00:00:00', 1, '2026-01-01 00:00:00'),
(89, 1, 94, 0, 1, '2026-01-01 00:00:00', 1, '2026-01-01 00:00:00'),
(90, 1, 95, 0, 1, '2026-01-01 00:00:00', 1, '2026-01-01 00:00:00'),
(91, 1, 96, 0, 1, '2026-01-01 00:00:00', 1, '2026-01-01 00:00:00'),
(92, 1, 97, 0, 1, '2026-01-01 00:00:00', 1, '2026-01-01 00:00:00'),
(93, 1, 98, 0, 1, '2026-01-01 00:00:00', 1, '2026-01-01 00:00:00'),
(94, 1, 99, 0, 1, '2026-01-01 00:00:00', 1, '2026-01-01 00:00:00'),
(95, 1, 100, 0, 1, '2026-01-01 00:00:00', 1, '2026-01-01 00:00:00'),
(96, 1, 101, 0, 1, '2026-01-01 00:00:00', 1, '2026-01-01 00:00:00'),
(97, 1, 102, 0, 1, '2026-01-01 00:00:00', 1, '2026-01-01 00:00:00'),
(98, 1, 103, 0, 1, '2026-01-01 00:00:00', 1, '2026-01-01 00:00:00'),
(99, 1, 104, 0, 1, '2026-01-01 00:00:00', 1, '2026-01-01 00:00:00'),
(100, 1, 5, 0, 1, '2026-01-01 00:00:00', 1, '2026-01-01 00:00:00'),
(101, 1, 501, 0, 1, '2026-01-01 00:00:00', 1, '2026-01-01 00:00:00'),
(102, 1, 502, 0, 1, '2026-01-01 00:00:00', 1, '2026-01-01 00:00:00'),
(103, 1, 503, 0, 1, '2026-01-01 00:00:00', 1, '2026-01-01 00:00:00'),
(104, 1, 504, 0, 1, '2026-01-01 00:00:00', 1, '2026-01-01 00:00:00'),
(105, 1, 505, 0, 1, '2026-01-01 00:00:00', 1, '2026-01-01 00:00:00'),
(106, 1, 3, 0, 1, '2026-01-01 00:00:00', 1, '2026-01-01 00:00:00'),
(107, 1, 106, 0, 1, '2026-01-01 00:00:00', 1, '2026-01-01 00:00:00'),
(108, 1, 107, 0, 1, '2026-01-01 00:00:00', 1, '2026-01-01 00:00:00'),
(109, 1, 108, 0, 1, '2026-01-01 00:00:00', 1, '2026-01-01 00:00:00'),
(110, 1, 109, 0, 1, '2026-01-01 00:00:00', 1, '2026-01-01 00:00:00'),
(111, 1, 110, 0, 1, '2026-01-01 00:00:00', 1, '2026-01-01 00:00:00'),
(112, 1, 506, 0, 1, '2026-01-01 00:00:00', 1, '2026-01-01 00:00:00'),
(113, 1, 507, 0, 1, '2026-01-01 00:00:00', 1, '2026-01-01 00:00:00'),
(114, 1, 508, 0, 1, '2026-01-01 00:00:00', 1, '2026-01-01 00:00:00'),
(115, 1, 509, 0, 1, '2026-01-01 00:00:00', 1, '2026-01-01 00:00:00'),
(116, 1, 510, 0, 1, '2026-01-01 00:00:00', 1, '2026-01-01 00:00:00'),
(117, 1, 511, 0, 1, '2026-01-01 00:00:00', 1, '2026-01-01 00:00:00'),
(118, 1, 512, 0, 1, '2026-01-01 00:00:00', 1, '2026-01-01 00:00:00'),
(119, 1, 513, 0, 1, '2026-01-01 00:00:00', 1, '2026-01-01 00:00:00'),
(120, 1, 514, 0, 1, '2026-01-01 00:00:00', 1, '2026-01-01 00:00:00'),
(121, 1, 515, 0, 1, '2026-01-01 00:00:00', 1, '2026-01-01 00:00:00'),
(122, 1, 516, 0, 1, '2026-01-01 00:00:00', 1, '2026-01-01 00:00:00');

-- 产品领域 · 仅供新库初始化
DROP TABLE IF EXISTS `product_category`;
CREATE TABLE `product_category` (
  `id` bigint(20) unsigned NOT NULL COMMENT '主键 ID',
  `parent_id` bigint(20) unsigned DEFAULT NULL COMMENT '父分类 ID，根节点为空',
  `code` varchar(64) NOT NULL COMMENT '分类编码',
  `auto_code` tinyint unsigned NOT NULL DEFAULT 0 COMMENT '编码由系统生成',
  `name` varchar(160) NOT NULL COMMENT '分类名称',
  `name_en` varchar(200) DEFAULT NULL COMMENT '英文名',
  `name_tw` varchar(200) DEFAULT NULL COMMENT '繁体中文名',
  `name_vi` varchar(200) DEFAULT NULL COMMENT '越南语名',
  `name_ja` varchar(200) DEFAULT NULL COMMENT '日文名',
  `sort_order` int unsigned NOT NULL DEFAULT 0 COMMENT '排序号',
  `remark` varchar(1000) DEFAULT NULL COMMENT '备注',
  `department_id` bigint(20) unsigned NOT NULL COMMENT '建档部门 ID',
  `version` int unsigned NOT NULL DEFAULT 0 COMMENT '乐观锁版本号',
  `deleted` tinyint unsigned NOT NULL DEFAULT 0 COMMENT '删除状态',
  `create_by` bigint(20) unsigned NOT NULL DEFAULT 0 COMMENT '创建人',
  `create_time` datetime NOT NULL COMMENT '创建时间',
  `update_by` bigint(20) unsigned NOT NULL DEFAULT 0 COMMENT '更新人',
  `update_time` datetime DEFAULT NULL COMMENT '更新时间',
  PRIMARY KEY (`id`),
  KEY `idx_department` (`department_id`, `deleted`),
  KEY `idx_creator` (`create_by`, `deleted`),
  UNIQUE KEY `uk_code` (`code`),
  KEY `idx_parent_sort` (`parent_id`, `sort_order`),
  CONSTRAINT `ck_product_category_deleted` CHECK (deleted IN (0, 1))
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_as_cs COMMENT='款号管理模块：款号分类';
-- deleted：0 有效，1 已删除。

DROP TABLE IF EXISTS `product_style`;
CREATE TABLE `product_style` (
  `id` bigint(20) unsigned NOT NULL COMMENT '主键 ID',
  `name` varchar(160) NOT NULL COMMENT '风格名称',
  `work_minutes` decimal(18,4) unsigned DEFAULT NULL COMMENT '参考工时（分钟/件）',
  `remark` varchar(1000) DEFAULT NULL COMMENT '备注',
  `department_id` bigint(20) unsigned NOT NULL COMMENT '建档部门 ID',
  `version` int unsigned NOT NULL DEFAULT 0 COMMENT '乐观锁版本号',
  `deleted` tinyint unsigned NOT NULL DEFAULT 0 COMMENT '删除状态',
  `create_by` bigint(20) unsigned NOT NULL DEFAULT 0 COMMENT '创建人',
  `create_time` datetime NOT NULL COMMENT '创建时间',
  `update_by` bigint(20) unsigned NOT NULL DEFAULT 0 COMMENT '更新人',
  `update_time` datetime DEFAULT NULL COMMENT '更新时间',
  PRIMARY KEY (`id`),
  KEY `idx_department` (`department_id`, `deleted`),
  KEY `idx_creator` (`create_by`, `deleted`),
  UNIQUE KEY `uk_name` (`name`),
  CONSTRAINT `ck_product_style_deleted` CHECK (deleted IN (0, 1))
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_as_cs COMMENT='款号管理模块：款式风格';
-- deleted：0 有效，1 已删除。

DROP TABLE IF EXISTS `product_brand`;
CREATE TABLE `product_brand` (
  `id` bigint(20) unsigned NOT NULL COMMENT '主键 ID',
  `code` varchar(64) NOT NULL COMMENT '品牌编码',
  `auto_code` tinyint unsigned NOT NULL DEFAULT 0 COMMENT '编码由系统生成',
  `name` varchar(160) NOT NULL COMMENT '品牌名称',
  `name_en` varchar(200) DEFAULT NULL COMMENT '英文名',
  `name_tw` varchar(200) DEFAULT NULL COMMENT '繁体中文名',
  `name_vi` varchar(200) DEFAULT NULL COMMENT '越南语名',
  `name_ja` varchar(200) DEFAULT NULL COMMENT '日文名',
  `tianxin_code` varchar(64) DEFAULT NULL COMMENT '天心代码',
  `gross_margin_rate` decimal(7,4) unsigned DEFAULT NULL COMMENT '目标毛利率（%）',
  `remark` varchar(1000) DEFAULT NULL COMMENT '备注',
  `disabled_flag` tinyint unsigned NOT NULL DEFAULT 0 COMMENT '停用状态',
  `department_id` bigint(20) unsigned NOT NULL COMMENT '建档部门 ID',
  `version` int unsigned NOT NULL DEFAULT 0 COMMENT '乐观锁版本号',
  `deleted` tinyint unsigned NOT NULL DEFAULT 0 COMMENT '删除状态',
  `create_by` bigint(20) unsigned NOT NULL DEFAULT 0 COMMENT '创建人',
  `create_time` datetime NOT NULL COMMENT '创建时间',
  `update_by` bigint(20) unsigned NOT NULL DEFAULT 0 COMMENT '更新人',
  `update_time` datetime DEFAULT NULL COMMENT '更新时间',
  PRIMARY KEY (`id`),
  KEY `idx_department` (`department_id`, `deleted`),
  KEY `idx_creator` (`create_by`, `deleted`),
  UNIQUE KEY `uk_code` (`code`),
  KEY `idx_name` (`name`),
  CONSTRAINT `ck_product_brand_margin` CHECK (gross_margin_rate <= 100),
  CONSTRAINT `ck_product_brand_disabled_flag` CHECK (disabled_flag IN (0, 1)),
  CONSTRAINT `ck_product_brand_deleted` CHECK (deleted IN (0, 1))
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_as_cs COMMENT='款号管理模块：品牌档案';
-- disabled_flag：0 启用，1 停用。
-- deleted：0 有效，1 已删除。

DROP TABLE IF EXISTS `product_color_category`;
CREATE TABLE `product_color_category` (
  `id` bigint(20) unsigned NOT NULL COMMENT '主键 ID',
  `parent_id` bigint(20) unsigned DEFAULT NULL COMMENT '父分类 ID，根节点为空',
  `code` varchar(64) NOT NULL COMMENT '分类编码',
  `auto_code` tinyint unsigned NOT NULL DEFAULT 0 COMMENT '编码由系统生成',
  `name` varchar(160) NOT NULL COMMENT '分类名称',
  `name_en` varchar(200) DEFAULT NULL COMMENT '英文名',
  `name_tw` varchar(200) DEFAULT NULL COMMENT '繁体中文名',
  `name_vi` varchar(200) DEFAULT NULL COMMENT '越南语名',
  `name_ja` varchar(200) DEFAULT NULL COMMENT '日文名',
  `thread_flag` tinyint unsigned NOT NULL DEFAULT 0 COMMENT '线色分类标记',
  `sort_order` int unsigned NOT NULL DEFAULT 0 COMMENT '排序号',
  `department_id` bigint(20) unsigned NOT NULL COMMENT '建档部门 ID',
  `version` int unsigned NOT NULL DEFAULT 0 COMMENT '乐观锁版本号',
  `deleted` tinyint unsigned NOT NULL DEFAULT 0 COMMENT '删除状态',
  `create_by` bigint(20) unsigned NOT NULL DEFAULT 0 COMMENT '创建人',
  `create_time` datetime NOT NULL COMMENT '创建时间',
  `update_by` bigint(20) unsigned NOT NULL DEFAULT 0 COMMENT '更新人',
  `update_time` datetime DEFAULT NULL COMMENT '更新时间',
  PRIMARY KEY (`id`),
  KEY `idx_department` (`department_id`, `deleted`),
  KEY `idx_creator` (`create_by`, `deleted`),
  UNIQUE KEY `uk_code` (`code`),
  KEY `idx_parent_sort` (`parent_id`, `sort_order`),
  CONSTRAINT `ck_product_color_category_thread_flag` CHECK (thread_flag IN (0, 1)),
  CONSTRAINT `ck_product_color_category_deleted` CHECK (deleted IN (0, 1))
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_as_cs COMMENT='款号管理模块：颜色分类';
-- thread_flag：0 否，1 是。
-- deleted：0 有效，1 已删除。

DROP TABLE IF EXISTS `product_color`;
CREATE TABLE `product_color` (
  `id` bigint(20) unsigned NOT NULL COMMENT '主键 ID',
  `category_id` bigint(20) unsigned NOT NULL COMMENT '颜色分类 ID',
  `code` varchar(64) NOT NULL COMMENT '颜色编码',
  `auto_code` tinyint unsigned NOT NULL DEFAULT 0 COMMENT '编码由系统生成',
  `name` varchar(160) NOT NULL COMMENT '颜色名称',
  `name_en` varchar(200) DEFAULT NULL COMMENT '英文名',
  `name_tw` varchar(200) DEFAULT NULL COMMENT '繁体中文名',
  `name_vi` varchar(200) DEFAULT NULL COMMENT '越南语名',
  `name_ja` varchar(200) DEFAULT NULL COMMENT '日文名',
  `customer_color_code` varchar(64) DEFAULT NULL COMMENT '客户色号',
  `customer_color_name` varchar(160) DEFAULT NULL COMMENT '客户色名',
  `image_file_id` bigint(20) unsigned DEFAULT NULL COMMENT '色图文件 ID',
  `common_flag` tinyint unsigned NOT NULL DEFAULT 0 COMMENT '常用色标记',
  `sort_order` int unsigned NOT NULL DEFAULT 0 COMMENT '排序号',
  `approved_flag` tinyint unsigned NOT NULL DEFAULT 0 COMMENT '颜色审核状态',
  `approved_by` bigint(20) unsigned DEFAULT NULL COMMENT '审核人 ID',
  `approved_time` datetime DEFAULT NULL COMMENT '审核时间',
  `disabled_flag` tinyint unsigned NOT NULL DEFAULT 0 COMMENT '停用状态',
  `department_id` bigint(20) unsigned NOT NULL COMMENT '建档部门 ID',
  `version` int unsigned NOT NULL DEFAULT 0 COMMENT '乐观锁版本号',
  `deleted` tinyint unsigned NOT NULL DEFAULT 0 COMMENT '删除状态',
  `create_by` bigint(20) unsigned NOT NULL DEFAULT 0 COMMENT '创建人',
  `create_time` datetime NOT NULL COMMENT '创建时间',
  `update_by` bigint(20) unsigned NOT NULL DEFAULT 0 COMMENT '更新人',
  `update_time` datetime DEFAULT NULL COMMENT '更新时间',
  PRIMARY KEY (`id`),
  KEY `idx_department` (`department_id`, `deleted`),
  KEY `idx_creator` (`create_by`, `deleted`),
  UNIQUE KEY `uk_code` (`code`),
  KEY `idx_category_sort` (`category_id`, `sort_order`),
  KEY `idx_pick` (`disabled_flag`, `approved_flag`, `common_flag`, `sort_order`),
  CONSTRAINT `ck_product_color_approval` CHECK ((approved_flag = 0 AND approved_by IS NULL AND approved_time IS NULL) OR (approved_flag = 1 AND approved_by IS NOT NULL AND approved_time IS NOT NULL)),
  CONSTRAINT `ck_product_color_common_flag` CHECK (common_flag IN (0, 1)),
  CONSTRAINT `ck_product_color_approved_flag` CHECK (approved_flag IN (0, 1)),
  CONSTRAINT `ck_product_color_disabled_flag` CHECK (disabled_flag IN (0, 1)),
  CONSTRAINT `ck_product_color_deleted` CHECK (deleted IN (0, 1))
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_as_cs COMMENT='款号管理模块：颜色档案';
-- common_flag：0 否，1 是。
-- approved_flag：0 未审核，1 已审核。
-- disabled_flag：0 启用，1 停用。
-- deleted：0 有效，1 已删除。

DROP TABLE IF EXISTS `product_size_group`;
CREATE TABLE `product_size_group` (
  `id` bigint(20) unsigned NOT NULL COMMENT '主键 ID',
  `code` varchar(64) NOT NULL COMMENT '组编码',
  `auto_code` tinyint unsigned NOT NULL DEFAULT 0 COMMENT '编码由系统生成',
  `name` varchar(160) NOT NULL COMMENT '组名称',
  `sort_order` int unsigned NOT NULL DEFAULT 0 COMMENT '排序号',
  `disabled_flag` tinyint unsigned NOT NULL DEFAULT 0 COMMENT '停用状态',
  `department_id` bigint(20) unsigned NOT NULL COMMENT '建档部门 ID',
  `version` int unsigned NOT NULL DEFAULT 0 COMMENT '乐观锁版本号',
  `deleted` tinyint unsigned NOT NULL DEFAULT 0 COMMENT '删除状态',
  `create_by` bigint(20) unsigned NOT NULL DEFAULT 0 COMMENT '创建人',
  `create_time` datetime NOT NULL COMMENT '创建时间',
  `update_by` bigint(20) unsigned NOT NULL DEFAULT 0 COMMENT '更新人',
  `update_time` datetime DEFAULT NULL COMMENT '更新时间',
  PRIMARY KEY (`id`),
  KEY `idx_department` (`department_id`, `deleted`),
  KEY `idx_creator` (`create_by`, `deleted`),
  UNIQUE KEY `uk_code` (`code`),
  CONSTRAINT `ck_product_size_group_disabled_flag` CHECK (disabled_flag IN (0, 1)),
  CONSTRAINT `ck_product_size_group_deleted` CHECK (deleted IN (0, 1))
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_as_cs COMMENT='款号管理模块：尺码组';
-- disabled_flag：0 启用，1 停用。
-- deleted：0 有效，1 已删除。

DROP TABLE IF EXISTS `product_size`;
CREATE TABLE `product_size` (
  `id` bigint(20) unsigned NOT NULL COMMENT '主键 ID',
  `group_id` bigint(20) unsigned NOT NULL COMMENT '尺码组 ID',
  `code` varchar(64) NOT NULL COMMENT '尺码编码',
  `auto_code` tinyint unsigned NOT NULL DEFAULT 0 COMMENT '编码由系统生成',
  `name` varchar(160) NOT NULL COMMENT '尺码名称',
  `alias_name` varchar(100) DEFAULT NULL COMMENT '尺码别名',
  `size_spec` varchar(100) DEFAULT NULL COMMENT '号型',
  `cup_model` varchar(32) DEFAULT NULL COMMENT '杯型',
  `model_1` varchar(100) DEFAULT NULL COMMENT '型号 1',
  `model_2` varchar(100) DEFAULT NULL COMMENT '型号 2',
  `model_3` varchar(100) DEFAULT NULL COMMENT '型号 3',
  `model_4` varchar(100) DEFAULT NULL COMMENT '型号 4',
  `sort_order` int unsigned NOT NULL DEFAULT 0 COMMENT '排序号',
  `disabled_flag` tinyint unsigned NOT NULL DEFAULT 0 COMMENT '停用状态',
  `department_id` bigint(20) unsigned NOT NULL COMMENT '建档部门 ID',
  `version` int unsigned NOT NULL DEFAULT 0 COMMENT '乐观锁版本号',
  `deleted` tinyint unsigned NOT NULL DEFAULT 0 COMMENT '删除状态',
  `create_by` bigint(20) unsigned NOT NULL DEFAULT 0 COMMENT '创建人',
  `create_time` datetime NOT NULL COMMENT '创建时间',
  `update_by` bigint(20) unsigned NOT NULL DEFAULT 0 COMMENT '更新人',
  `update_time` datetime DEFAULT NULL COMMENT '更新时间',
  PRIMARY KEY (`id`),
  KEY `idx_department` (`department_id`, `deleted`),
  KEY `idx_creator` (`create_by`, `deleted`),
  UNIQUE KEY `uk_group_code` (`group_id`, `code`),
  KEY `idx_group_sort` (`group_id`, `sort_order`),
  CONSTRAINT `ck_product_size_disabled_flag` CHECK (disabled_flag IN (0, 1)),
  CONSTRAINT `ck_product_size_deleted` CHECK (deleted IN (0, 1))
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_as_cs COMMENT='款号管理模块：尺码档案';
-- disabled_flag：0 启用，1 停用。
-- deleted：0 有效，1 已删除。

DROP TABLE IF EXISTS `product_item`;
CREATE TABLE `product_item` (
  `id` bigint(20) unsigned NOT NULL COMMENT '主键 ID',
  `owner_set_id` bigint(20) unsigned DEFAULT NULL COMMENT '所属套装款号 ID，仅内建子款填写',
  `code_scope` bigint(20) unsigned GENERATED ALWAYS AS (COALESCE(owner_set_id, 0)) STORED COMMENT '款号唯一约束用归属值',
  `code` varchar(64) NOT NULL COMMENT '款号',
  `auto_code` tinyint unsigned NOT NULL DEFAULT 0 COMMENT '编码由系统生成',
  `name` varchar(160) NOT NULL COMMENT '款名',
  `name_en` varchar(200) DEFAULT NULL COMMENT '英文名',
  `name_tw` varchar(200) DEFAULT NULL COMMENT '繁体中文名',
  `name_vi` varchar(200) DEFAULT NULL COMMENT '越南语名',
  `name_ja` varchar(200) DEFAULT NULL COMMENT '日文名',
  `set_flag` tinyint unsigned NOT NULL DEFAULT 0 COMMENT '套装标记',
  `split_brand_flag` tinyint unsigned NOT NULL DEFAULT 0 COMMENT '品牌分规格标记',
  `category_id` bigint(20) unsigned DEFAULT NULL COMMENT '款号分类 ID',
  `style_id` bigint(20) unsigned DEFAULT NULL COMMENT '款式风格 ID',
  `design_no` varchar(64) DEFAULT NULL COMMENT '设计款号',
  `designer` varchar(100) DEFAULT NULL COMMENT '设计师',
  `design_description` varchar(1000) DEFAULT NULL COMMENT '设计说明',
  `unit_id` bigint(20) unsigned DEFAULT NULL COMMENT '计量单位字典项 ID',
  `product_year` smallint unsigned DEFAULT NULL COMMENT '产品年份',
  `season_id` bigint(20) unsigned DEFAULT NULL COMMENT '季节字典项 ID',
  `series_id` bigint(20) unsigned DEFAULT NULL COMMENT '系列字典项 ID',
  `wave_id` bigint(20) unsigned DEFAULT NULL COMMENT '波段字典项 ID',
  `gender_id` bigint(20) unsigned DEFAULT NULL COMMENT '适用性别字典项 ID',
  `theme` varchar(100) DEFAULT NULL COMMENT '主题',
  `sample_stage_id` bigint(20) unsigned DEFAULT NULL COMMENT '样衣阶段字典项 ID',
  `size_group_id` bigint(20) unsigned DEFAULT NULL COMMENT '选用的尺码组 ID',
  `production_type` tinyint unsigned DEFAULT NULL COMMENT '生产类型',
  `technologist_id` bigint(20) unsigned DEFAULT NULL COMMENT '工艺师员工 ID',
  `marker_maker_id` bigint(20) unsigned DEFAULT NULL COMMENT '排版师员工 ID',
  `pattern_maker_id` bigint(20) unsigned DEFAULT NULL COMMENT '打版师员工 ID',
  `draftsman_id` bigint(20) unsigned DEFAULT NULL COMMENT '绘图师员工 ID',
  `production_minutes` decimal(18,4) unsigned DEFAULT NULL COMMENT '生产工时（分钟/计量单位）',
  `fabric_series_id` bigint(20) unsigned DEFAULT NULL COMMENT '面料系列字典项 ID',
  `composition_1` varchar(500) DEFAULT NULL COMMENT '成分说明 1',
  `composition_2` varchar(500) DEFAULT NULL COMMENT '成分说明 2',
  `composition_3` varchar(500) DEFAULT NULL COMMENT '成分说明 3',
  `washing` varchar(500) DEFAULT NULL COMMENT '洗涤说明',
  `execution_standard` varchar(200) DEFAULT NULL COMMENT '执行标准',
  `safety_category` varchar(100) DEFAULT NULL COMMENT '安全类别',
  `description` varchar(2000) DEFAULT NULL COMMENT '款号说明',
  `reference_url` varchar(1000) DEFAULT NULL COMMENT '参考链接',
  `remark` varchar(1000) DEFAULT NULL COMMENT '备注',
  `tag_price` decimal(18,4) unsigned DEFAULT NULL COMMENT '吊牌价（元）',
  `out_price` decimal(18,4) unsigned DEFAULT NULL COMMENT '出货价（元）',
  `cost_price` decimal(18,4) unsigned DEFAULT NULL COMMENT '成本价（元）',
  `processing_price` decimal(18,4) unsigned DEFAULT NULL COMMENT '指定加工单价（元）',
  `development_price` decimal(18,4) unsigned DEFAULT NULL COMMENT '开发核价（元，手填）',
  `bulk_price` decimal(18,4) unsigned DEFAULT NULL COMMENT '大货核价（元，手填）',
  `disabled_flag` tinyint unsigned NOT NULL DEFAULT 0 COMMENT '停用状态',
  `department_id` bigint(20) unsigned NOT NULL COMMENT '建档部门 ID',
  `version` int unsigned NOT NULL DEFAULT 0 COMMENT '乐观锁版本号',
  `deleted` tinyint unsigned NOT NULL DEFAULT 0 COMMENT '删除状态',
  `create_by` bigint(20) unsigned NOT NULL DEFAULT 0 COMMENT '创建人',
  `create_time` datetime NOT NULL COMMENT '创建时间',
  `update_by` bigint(20) unsigned NOT NULL DEFAULT 0 COMMENT '更新人',
  `update_time` datetime DEFAULT NULL COMMENT '更新时间',
  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_scope_code` (`code_scope`, `code`),
  KEY `idx_owner_list` (`owner_set_id`, `deleted`, `create_time`),
  KEY `idx_category` (`category_id`, `deleted`),
  KEY `idx_style` (`style_id`),
  KEY `idx_size_group` (`size_group_id`),
  CONSTRAINT `ck_product_item_owner` CHECK (owner_set_id IS NULL OR (owner_set_id > 0 AND owner_set_id <> id AND set_flag = 0)),
  CONSTRAINT `ck_product_item_set_flag` CHECK (set_flag IN (0, 1)),
  CONSTRAINT `ck_product_item_split_brand_flag` CHECK (split_brand_flag IN (0, 1)),
  CONSTRAINT `ck_product_item_production_type` CHECK (production_type IN (1, 2, 3)),
  CONSTRAINT `ck_product_item_disabled_flag` CHECK (disabled_flag IN (0, 1)),
  CONSTRAINT `ck_product_item_deleted` CHECK (deleted IN (0, 1))
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_as_cs COMMENT='款号管理模块：款号主档';
-- set_flag：0 普通款，1 套装。
-- split_brand_flag：0 不分品牌，1 按品牌生成。
-- production_type：1 自制，2 外发加工，3 外购。
-- disabled_flag：0 启用，1 停用。
-- deleted：0 有效，1 已删除。

DROP TABLE IF EXISTS `product_item_brand`;
CREATE TABLE `product_item_brand` (
  `id` bigint(20) unsigned NOT NULL COMMENT '主键 ID',
  `item_id` bigint(20) unsigned NOT NULL COMMENT '款号 ID',
  `brand_id` bigint(20) unsigned NOT NULL COMMENT '品牌 ID',
  `primary_flag` tinyint unsigned NOT NULL DEFAULT 0 COMMENT '主选标记',
  `primary_item_id` bigint(20) unsigned GENERATED ALWAYS AS (IF(primary_flag = 1 AND deleted = 0, item_id, NULL)) STORED COMMENT '主选唯一约束用款号 ID',
  `version` int unsigned NOT NULL DEFAULT 0 COMMENT '乐观锁版本号',
  `deleted` tinyint unsigned NOT NULL DEFAULT 0 COMMENT '删除状态',
  `create_by` bigint(20) unsigned NOT NULL DEFAULT 0 COMMENT '创建人',
  `create_time` datetime NOT NULL COMMENT '创建时间',
  `update_by` bigint(20) unsigned NOT NULL DEFAULT 0 COMMENT '更新人',
  `update_time` datetime DEFAULT NULL COMMENT '更新时间',
  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_item_brand` (`item_id`, `brand_id`),
  UNIQUE KEY `uk_primary_item` (`primary_item_id`),
  KEY `idx_brand_item` (`brand_id`, `item_id`),
  CONSTRAINT `ck_product_item_brand_primary_flag` CHECK (primary_flag IN (0, 1)),
  CONSTRAINT `ck_product_item_brand_deleted` CHECK (deleted IN (0, 1))
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_as_cs COMMENT='款号管理模块：款号品牌';
-- primary_flag：0 否，1 是。
-- deleted：0 有效，1 已删除。

DROP TABLE IF EXISTS `product_item_customer`;
CREATE TABLE `product_item_customer` (
  `id` bigint(20) unsigned NOT NULL COMMENT '主键 ID',
  `item_id` bigint(20) unsigned NOT NULL COMMENT '款号 ID',
  `customer_id` bigint(20) unsigned NOT NULL COMMENT '客户 ID',
  `customer_item_code` varchar(64) DEFAULT NULL COMMENT '客户款号',
  `customer_item_name` varchar(160) DEFAULT NULL COMMENT '客户款名',
  `primary_flag` tinyint unsigned NOT NULL DEFAULT 0 COMMENT '主选标记',
  `primary_item_id` bigint(20) unsigned GENERATED ALWAYS AS (IF(primary_flag = 1 AND deleted = 0, item_id, NULL)) STORED COMMENT '主选唯一约束用款号 ID',
  `version` int unsigned NOT NULL DEFAULT 0 COMMENT '乐观锁版本号',
  `deleted` tinyint unsigned NOT NULL DEFAULT 0 COMMENT '删除状态',
  `create_by` bigint(20) unsigned NOT NULL DEFAULT 0 COMMENT '创建人',
  `create_time` datetime NOT NULL COMMENT '创建时间',
  `update_by` bigint(20) unsigned NOT NULL DEFAULT 0 COMMENT '更新人',
  `update_time` datetime DEFAULT NULL COMMENT '更新时间',
  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_item_customer` (`item_id`, `customer_id`),
  UNIQUE KEY `uk_primary_item` (`primary_item_id`),
  KEY `idx_customer_code` (`customer_id`, `customer_item_code`),
  CONSTRAINT `ck_product_item_customer_primary_flag` CHECK (primary_flag IN (0, 1)),
  CONSTRAINT `ck_product_item_customer_deleted` CHECK (deleted IN (0, 1))
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_as_cs COMMENT='款号管理模块：款号客户';
-- primary_flag：0 否，1 是。
-- deleted：0 有效，1 已删除。

DROP TABLE IF EXISTS `product_item_factory`;
CREATE TABLE `product_item_factory` (
  `id` bigint(20) unsigned NOT NULL COMMENT '主键 ID',
  `item_id` bigint(20) unsigned NOT NULL COMMENT '款号 ID',
  `factory_id` bigint(20) unsigned NOT NULL COMMENT '工厂 ID',
  `factory_item_code` varchar(64) DEFAULT NULL COMMENT '该工厂使用的款号',
  `version` int unsigned NOT NULL DEFAULT 0 COMMENT '乐观锁版本号',
  `deleted` tinyint unsigned NOT NULL DEFAULT 0 COMMENT '删除状态',
  `create_by` bigint(20) unsigned NOT NULL DEFAULT 0 COMMENT '创建人',
  `create_time` datetime NOT NULL COMMENT '创建时间',
  `update_by` bigint(20) unsigned NOT NULL DEFAULT 0 COMMENT '更新人',
  `update_time` datetime DEFAULT NULL COMMENT '更新时间',
  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_item_factory` (`item_id`, `factory_id`),
  KEY `idx_factory_code` (`factory_id`, `factory_item_code`),
  CONSTRAINT `ck_product_item_factory_deleted` CHECK (deleted IN (0, 1))
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_as_cs COMMENT='款号管理模块：款号工厂';
-- deleted：0 有效，1 已删除。

DROP TABLE IF EXISTS `product_item_image`;
CREATE TABLE `product_item_image` (
  `id` bigint(20) unsigned NOT NULL COMMENT '主键 ID',
  `item_id` bigint(20) unsigned NOT NULL COMMENT '款号 ID',
  `file_id` bigint(20) unsigned NOT NULL COMMENT '图片文件 ID',
  `image_type` tinyint unsigned NOT NULL COMMENT '图片用途',
  `face_type` tinyint unsigned GENERATED ALWAYS AS (IF(deleted = 0 AND image_type IN (1, 2), image_type, NULL)) STORED COMMENT '正背面唯一约束用图片类型',
  `sort_order` int unsigned NOT NULL DEFAULT 0 COMMENT '排序号',
  `version` int unsigned NOT NULL DEFAULT 0 COMMENT '乐观锁版本号',
  `deleted` tinyint unsigned NOT NULL DEFAULT 0 COMMENT '删除状态',
  `create_by` bigint(20) unsigned NOT NULL DEFAULT 0 COMMENT '创建人',
  `create_time` datetime NOT NULL COMMENT '创建时间',
  `update_by` bigint(20) unsigned NOT NULL DEFAULT 0 COMMENT '更新人',
  `update_time` datetime DEFAULT NULL COMMENT '更新时间',
  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_item_file` (`item_id`, `file_id`),
  UNIQUE KEY `uk_item_face` (`item_id`, `face_type`),
  KEY `idx_item_sort` (`item_id`, `sort_order`),
  CONSTRAINT `ck_product_item_image_image_type` CHECK (image_type IN (1, 2, 3)),
  CONSTRAINT `ck_product_item_image_deleted` CHECK (deleted IN (0, 1))
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_as_cs COMMENT='款号管理模块：款号图片';
-- image_type：1 正面，2 背面，3 其他。
-- deleted：0 有效，1 已删除。

DROP TABLE IF EXISTS `product_item_color`;
CREATE TABLE `product_item_color` (
  `id` bigint(20) unsigned NOT NULL COMMENT '主键 ID',
  `item_id` bigint(20) unsigned NOT NULL COMMENT '款号 ID',
  `color_id` bigint(20) unsigned DEFAULT NULL COMMENT '来源颜色 ID',
  `code` varchar(64) NOT NULL COMMENT '本款色号',
  `name` varchar(160) NOT NULL COMMENT '本款色名',
  `name_en` varchar(200) DEFAULT NULL COMMENT '英文名',
  `name_tw` varchar(200) DEFAULT NULL COMMENT '繁体中文名',
  `name_vi` varchar(200) DEFAULT NULL COMMENT '越南语名',
  `name_ja` varchar(200) DEFAULT NULL COMMENT '日文名',
  `customer_color_code` varchar(64) DEFAULT NULL COMMENT '客户色号',
  `customer_color_name` varchar(160) DEFAULT NULL COMMENT '客户色名',
  `lining_color_code` varchar(64) DEFAULT NULL COMMENT '内胆色号',
  `lining_color_name` varchar(160) DEFAULT NULL COMMENT '内胆色名',
  `image_file_id` bigint(20) unsigned DEFAULT NULL COMMENT '色图文件 ID',
  `garment_file_id` bigint(20) unsigned DEFAULT NULL COMMENT '成衣图文件 ID',
  `sort_order` int unsigned NOT NULL DEFAULT 0 COMMENT '排序号',
  `disabled_flag` tinyint unsigned NOT NULL DEFAULT 0 COMMENT '停用状态',
  `version` int unsigned NOT NULL DEFAULT 0 COMMENT '乐观锁版本号',
  `deleted` tinyint unsigned NOT NULL DEFAULT 0 COMMENT '删除状态',
  `create_by` bigint(20) unsigned NOT NULL DEFAULT 0 COMMENT '创建人',
  `create_time` datetime NOT NULL COMMENT '创建时间',
  `update_by` bigint(20) unsigned NOT NULL DEFAULT 0 COMMENT '更新人',
  `update_time` datetime DEFAULT NULL COMMENT '更新时间',
  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_item_code` (`item_id`, `code`),
  KEY `idx_item_sort` (`item_id`, `sort_order`),
  KEY `idx_source` (`color_id`),
  CONSTRAINT `ck_product_item_color_disabled_flag` CHECK (disabled_flag IN (0, 1)),
  CONSTRAINT `ck_product_item_color_deleted` CHECK (deleted IN (0, 1))
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_as_cs COMMENT='款号管理模块：款色';
-- disabled_flag：0 启用，1 停用。
-- deleted：0 有效，1 已删除。

DROP TABLE IF EXISTS `product_item_size`;
CREATE TABLE `product_item_size` (
  `id` bigint(20) unsigned NOT NULL COMMENT '主键 ID',
  `item_id` bigint(20) unsigned NOT NULL COMMENT '款号 ID',
  `size_id` bigint(20) unsigned DEFAULT NULL COMMENT '来源尺码 ID',
  `code` varchar(64) NOT NULL COMMENT '本款尺码编码',
  `name` varchar(160) NOT NULL COMMENT '本款尺码名称',
  `size_spec` varchar(100) DEFAULT NULL COMMENT '本款号型',
  `cup_model` varchar(32) DEFAULT NULL COMMENT '本款杯型',
  `piece_weight` decimal(18,4) unsigned DEFAULT NULL COMMENT '单件重量（克）',
  `carton_weight` decimal(18,4) unsigned DEFAULT NULL COMMENT '整箱重量（克）',
  `pieces_per_carton` int unsigned DEFAULT NULL COMMENT '每箱件数',
  `out_price` decimal(18,4) unsigned DEFAULT NULL COMMENT '尺码出货价（元）',
  `sort_order` int unsigned NOT NULL DEFAULT 0 COMMENT '排序号',
  `disabled_flag` tinyint unsigned NOT NULL DEFAULT 0 COMMENT '停用状态',
  `version` int unsigned NOT NULL DEFAULT 0 COMMENT '乐观锁版本号',
  `deleted` tinyint unsigned NOT NULL DEFAULT 0 COMMENT '删除状态',
  `create_by` bigint(20) unsigned NOT NULL DEFAULT 0 COMMENT '创建人',
  `create_time` datetime NOT NULL COMMENT '创建时间',
  `update_by` bigint(20) unsigned NOT NULL DEFAULT 0 COMMENT '更新人',
  `update_time` datetime DEFAULT NULL COMMENT '更新时间',
  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_item_code` (`item_id`, `code`),
  KEY `idx_item_sort` (`item_id`, `sort_order`),
  KEY `idx_source` (`size_id`),
  CONSTRAINT `ck_product_item_size_carton` CHECK (pieces_per_carton > 0),
  CONSTRAINT `ck_product_item_size_disabled_flag` CHECK (disabled_flag IN (0, 1)),
  CONSTRAINT `ck_product_item_size_deleted` CHECK (deleted IN (0, 1))
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_as_cs COMMENT='款号管理模块：款码';
-- disabled_flag：0 启用，1 停用。
-- deleted：0 有效，1 已删除。

DROP TABLE IF EXISTS `product_sku`;
CREATE TABLE `product_sku` (
  `id` bigint(20) unsigned NOT NULL COMMENT '主键 ID',
  `item_id` bigint(20) unsigned NOT NULL COMMENT '款号 ID',
  `item_color_id` bigint(20) unsigned NOT NULL COMMENT '款色 ID',
  `item_size_id` bigint(20) unsigned NOT NULL COMMENT '款码 ID',
  `item_brand_id` bigint(20) unsigned DEFAULT NULL COMMENT '款号品牌关系 ID，分品牌时填写',
  `brand_scope` bigint(20) unsigned GENERATED ALWAYS AS (COALESCE(item_brand_id, 0)) STORED COMMENT '规格唯一约束用品牌关系值',
  `barcode` varchar(64) NOT NULL COMMENT '条码',
  `tag_price` decimal(18,4) unsigned DEFAULT NULL COMMENT '吊牌价（元）',
  `out_price` decimal(18,4) unsigned DEFAULT NULL COMMENT '出货价（元）',
  `cost_price` decimal(18,4) unsigned DEFAULT NULL COMMENT '成本价（元）',
  `price_approved_flag` tinyint unsigned NOT NULL DEFAULT 0 COMMENT '规格价格审核状态',
  `disabled_flag` tinyint unsigned NOT NULL DEFAULT 1 COMMENT '停用状态',
  `version` int unsigned NOT NULL DEFAULT 0 COMMENT '乐观锁版本号',
  `deleted` tinyint unsigned NOT NULL DEFAULT 0 COMMENT '删除状态',
  `create_by` bigint(20) unsigned NOT NULL DEFAULT 0 COMMENT '创建人',
  `create_time` datetime NOT NULL COMMENT '创建时间',
  `update_by` bigint(20) unsigned NOT NULL DEFAULT 0 COMMENT '更新人',
  `update_time` datetime DEFAULT NULL COMMENT '更新时间',
  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_spec` (`item_id`, `item_color_id`, `item_size_id`, `brand_scope`),
  UNIQUE KEY `uk_barcode` (`barcode`),
  KEY `idx_size` (`item_size_id`),
  KEY `idx_brand` (`item_brand_id`),
  CONSTRAINT `ck_product_sku_brand` CHECK (item_brand_id > 0),
  CONSTRAINT `ck_product_sku_price_approved_flag` CHECK (price_approved_flag IN (0, 1)),
  CONSTRAINT `ck_product_sku_disabled_flag` CHECK (disabled_flag IN (0, 1)),
  CONSTRAINT `ck_product_sku_deleted` CHECK (deleted IN (0, 1))
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_as_cs COMMENT='款号管理模块：货品规格';
-- price_approved_flag：0 未审核，1 已审核。
-- disabled_flag：0 启用，1 停用。
-- deleted：0 有效，1 已删除。

DROP TABLE IF EXISTS `product_set_part`;
CREATE TABLE `product_set_part` (
  `id` bigint(20) unsigned NOT NULL COMMENT '主键 ID',
  `set_item_id` bigint(20) unsigned NOT NULL COMMENT '套装款号 ID',
  `child_item_id` bigint(20) unsigned NOT NULL COMMENT '子款款号 ID',
  `quantity` int unsigned NOT NULL COMMENT '每套用量（子款计量单位）',
  `primary_flag` tinyint unsigned NOT NULL DEFAULT 0 COMMENT '主件标记',
  `primary_set_id` bigint(20) unsigned GENERATED ALWAYS AS (IF(primary_flag = 1 AND deleted = 0, set_item_id, NULL)) STORED COMMENT '主件唯一约束用套装 ID',
  `sort_order` int unsigned NOT NULL DEFAULT 0 COMMENT '排序号',
  `version` int unsigned NOT NULL DEFAULT 0 COMMENT '乐观锁版本号',
  `deleted` tinyint unsigned NOT NULL DEFAULT 0 COMMENT '删除状态',
  `create_by` bigint(20) unsigned NOT NULL DEFAULT 0 COMMENT '创建人',
  `create_time` datetime NOT NULL COMMENT '创建时间',
  `update_by` bigint(20) unsigned NOT NULL DEFAULT 0 COMMENT '更新人',
  `update_time` datetime DEFAULT NULL COMMENT '更新时间',
  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_set_child` (`set_item_id`, `child_item_id`),
  UNIQUE KEY `uk_primary_set` (`primary_set_id`),
  KEY `idx_child` (`child_item_id`),
  CONSTRAINT `ck_product_set_part_distinct_item` CHECK (set_item_id <> child_item_id),
  CONSTRAINT `ck_product_set_part_quantity` CHECK (quantity > 0),
  CONSTRAINT `ck_product_set_part_primary_flag` CHECK (primary_flag IN (0, 1)),
  CONSTRAINT `ck_product_set_part_deleted` CHECK (deleted IN (0, 1))
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_as_cs COMMENT='款号管理模块：套装组成';
-- primary_flag：0 否，1 是。
-- deleted：0 有效，1 已删除。

DROP TABLE IF EXISTS `product_set_sku`;
CREATE TABLE `product_set_sku` (
  `id` bigint(20) unsigned NOT NULL COMMENT '主键 ID',
  `set_sku_id` bigint(20) unsigned NOT NULL COMMENT '套装 SKU 的 ID',
  `part_id` bigint(20) unsigned NOT NULL COMMENT '套装组成行 ID',
  `child_sku_id` bigint(20) unsigned NOT NULL COMMENT '实际子 SKU 的 ID',
  `version` int unsigned NOT NULL DEFAULT 0 COMMENT '乐观锁版本号',
  `deleted` tinyint unsigned NOT NULL DEFAULT 0 COMMENT '删除状态',
  `create_by` bigint(20) unsigned NOT NULL DEFAULT 0 COMMENT '创建人',
  `create_time` datetime NOT NULL COMMENT '创建时间',
  `update_by` bigint(20) unsigned NOT NULL DEFAULT 0 COMMENT '更新人',
  `update_time` datetime DEFAULT NULL COMMENT '更新时间',
  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_set_sku_part` (`set_sku_id`, `part_id`),
  KEY `idx_part` (`part_id`),
  KEY `idx_child` (`child_sku_id`),
  CONSTRAINT `ck_product_set_sku_distinct_sku` CHECK (set_sku_id <> child_sku_id),
  CONSTRAINT `ck_product_set_sku_deleted` CHECK (deleted IN (0, 1))
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_as_cs COMMENT='款号管理模块：套装规格对照';
-- deleted：0 有效，1 已删除。

-- 空字典目录。企业可在字典管理按需维护选项。
SET @dict_id = (SELECT COALESCE(MAX(id), 0) FROM `dict`);

SET @dict_id = @dict_id + 1;
INSERT INTO `dict` (`id`, `dict_name`, `dict_code`, `remark`, `create_time`, `update_time`)
VALUES (@dict_id, '款号管理·计量单位', 'product_unit', '款号档案', CURRENT_TIMESTAMP, CURRENT_TIMESTAMP);

SET @dict_id = @dict_id + 1;
INSERT INTO `dict` (`id`, `dict_name`, `dict_code`, `remark`, `create_time`, `update_time`)
VALUES (@dict_id, '款号管理·季节', 'product_season', '款号档案', CURRENT_TIMESTAMP, CURRENT_TIMESTAMP);

SET @dict_id = @dict_id + 1;
INSERT INTO `dict` (`id`, `dict_name`, `dict_code`, `remark`, `create_time`, `update_time`)
VALUES (@dict_id, '款号管理·系列', 'product_series', '款号档案', CURRENT_TIMESTAMP, CURRENT_TIMESTAMP);

SET @dict_id = @dict_id + 1;
INSERT INTO `dict` (`id`, `dict_name`, `dict_code`, `remark`, `create_time`, `update_time`)
VALUES (@dict_id, '款号管理·波段', 'product_wave', '款号档案', CURRENT_TIMESTAMP, CURRENT_TIMESTAMP);

SET @dict_id = @dict_id + 1;
INSERT INTO `dict` (`id`, `dict_name`, `dict_code`, `remark`, `create_time`, `update_time`)
VALUES (@dict_id, '款号管理·性别', 'product_gender', '款号档案', CURRENT_TIMESTAMP, CURRENT_TIMESTAMP);

SET @dict_id = @dict_id + 1;
INSERT INTO `dict` (`id`, `dict_name`, `dict_code`, `remark`, `create_time`, `update_time`)
VALUES (@dict_id, '款号管理·样衣阶段', 'product_sample_stage', '款号档案', CURRENT_TIMESTAMP, CURRENT_TIMESTAMP);

SET @dict_id = @dict_id + 1;
INSERT INTO `dict` (`id`, `dict_name`, `dict_code`, `remark`, `create_time`, `update_time`)
VALUES (@dict_id, '款号管理·面料系列', 'product_fabric_series', '款号档案', CURRENT_TIMESTAMP, CURRENT_TIMESTAMP);

-- 款号管理目录、页面和操作。确认无同名菜单后在同一会话执行，勿并发修改菜单，不预授角色。
SET @menu_id = (SELECT COALESCE(MAX(id), 0) FROM `menu`);

SET @menu_id = @menu_id + 1;
INSERT INTO `menu` (`id`, `menu_no`, `menu_name`, `menu_type`, `parent_id`, `sort`, `path`, `component`, `perms_type`, `api_perms`, `web_perms`, `icon`, `context_menu_id`, `frame_flag`, `frame_url`, `cache_flag`, `visible_flag`, `disabled_flag`, `remark`, `deleted`, `create_by`, `create_time`, `update_by`, `update_time`)
VALUES (@menu_id, 'PRODUCT_ROOT', '款号管理', 1, 0, 20, '/business/product', NULL, 1, NULL, NULL, 'SkinOutlined', NULL, 0, NULL, 0, 1, 0, NULL, 0, 1, CURRENT_TIMESTAMP, 1, CURRENT_TIMESTAMP);
SET @product_root = @menu_id;

SET @menu_id = @menu_id + 1;
INSERT INTO `menu` (`id`, `menu_no`, `menu_name`, `menu_type`, `parent_id`, `sort`, `path`, `component`, `perms_type`, `api_perms`, `web_perms`, `icon`, `context_menu_id`, `frame_flag`, `frame_url`, `cache_flag`, `visible_flag`, `disabled_flag`, `remark`, `deleted`, `create_by`, `create_time`, `update_by`, `update_time`)
VALUES (@menu_id, 'PRODUCT_CATEGORY', '款号分类', 2, @product_root, 1, '/business/product/category/list', '/business/product/category/list.vue', 1, NULL, NULL, 'ApartmentOutlined', NULL, 0, NULL, 0, 1, 0, NULL, 0, 1, CURRENT_TIMESTAMP, 1, CURRENT_TIMESTAMP);
SET @product_page = @menu_id;

SET @menu_id = @menu_id + 1;
INSERT INTO `menu` (`id`, `menu_no`, `menu_name`, `menu_type`, `parent_id`, `sort`, `path`, `component`, `perms_type`, `api_perms`, `web_perms`, `icon`, `context_menu_id`, `frame_flag`, `frame_url`, `cache_flag`, `visible_flag`, `disabled_flag`, `remark`, `deleted`, `create_by`, `create_time`, `update_by`, `update_time`)
VALUES (@menu_id, '', '查询', 3, @product_page, 1, NULL, NULL, 1, 'product:category:query', 'product:category:query', NULL, @product_page, 0, NULL, 0, 1, 0, NULL, 0, 1, CURRENT_TIMESTAMP, 1, CURRENT_TIMESTAMP);

SET @menu_id = @menu_id + 1;
INSERT INTO `menu` (`id`, `menu_no`, `menu_name`, `menu_type`, `parent_id`, `sort`, `path`, `component`, `perms_type`, `api_perms`, `web_perms`, `icon`, `context_menu_id`, `frame_flag`, `frame_url`, `cache_flag`, `visible_flag`, `disabled_flag`, `remark`, `deleted`, `create_by`, `create_time`, `update_by`, `update_time`)
VALUES (@menu_id, '', '新建', 3, @product_page, 2, NULL, NULL, 1, 'product:category:add', 'product:category:add', NULL, @product_page, 0, NULL, 0, 1, 0, NULL, 0, 1, CURRENT_TIMESTAMP, 1, CURRENT_TIMESTAMP);

SET @menu_id = @menu_id + 1;
INSERT INTO `menu` (`id`, `menu_no`, `menu_name`, `menu_type`, `parent_id`, `sort`, `path`, `component`, `perms_type`, `api_perms`, `web_perms`, `icon`, `context_menu_id`, `frame_flag`, `frame_url`, `cache_flag`, `visible_flag`, `disabled_flag`, `remark`, `deleted`, `create_by`, `create_time`, `update_by`, `update_time`)
VALUES (@menu_id, '', '编辑', 3, @product_page, 3, NULL, NULL, 1, 'product:category:update', 'product:category:update', NULL, @product_page, 0, NULL, 0, 1, 0, NULL, 0, 1, CURRENT_TIMESTAMP, 1, CURRENT_TIMESTAMP);

SET @menu_id = @menu_id + 1;
INSERT INTO `menu` (`id`, `menu_no`, `menu_name`, `menu_type`, `parent_id`, `sort`, `path`, `component`, `perms_type`, `api_perms`, `web_perms`, `icon`, `context_menu_id`, `frame_flag`, `frame_url`, `cache_flag`, `visible_flag`, `disabled_flag`, `remark`, `deleted`, `create_by`, `create_time`, `update_by`, `update_time`)
VALUES (@menu_id, '', '删除', 3, @product_page, 4, NULL, NULL, 1, 'product:category:delete', 'product:category:delete', NULL, @product_page, 0, NULL, 0, 1, 0, NULL, 0, 1, CURRENT_TIMESTAMP, 1, CURRENT_TIMESTAMP);

SET @menu_id = @menu_id + 1;
INSERT INTO `menu` (`id`, `menu_no`, `menu_name`, `menu_type`, `parent_id`, `sort`, `path`, `component`, `perms_type`, `api_perms`, `web_perms`, `icon`, `context_menu_id`, `frame_flag`, `frame_url`, `cache_flag`, `visible_flag`, `disabled_flag`, `remark`, `deleted`, `create_by`, `create_time`, `update_by`, `update_time`)
VALUES (@menu_id, '', '移类', 3, @product_page, 5, NULL, NULL, 1, 'product:category:move', 'product:category:move', NULL, @product_page, 0, NULL, 0, 1, 0, NULL, 0, 1, CURRENT_TIMESTAMP, 1, CURRENT_TIMESTAMP);

SET @menu_id = @menu_id + 1;
INSERT INTO `menu` (`id`, `menu_no`, `menu_name`, `menu_type`, `parent_id`, `sort`, `path`, `component`, `perms_type`, `api_perms`, `web_perms`, `icon`, `context_menu_id`, `frame_flag`, `frame_url`, `cache_flag`, `visible_flag`, `disabled_flag`, `remark`, `deleted`, `create_by`, `create_time`, `update_by`, `update_time`)
VALUES (@menu_id, 'PRODUCT_STYLE', '款式风格', 2, @product_root, 2, '/business/product/style/list', '/business/product/style/list.vue', 1, NULL, NULL, 'AppstoreOutlined', NULL, 0, NULL, 0, 1, 0, NULL, 0, 1, CURRENT_TIMESTAMP, 1, CURRENT_TIMESTAMP);
SET @product_page = @menu_id;

SET @menu_id = @menu_id + 1;
INSERT INTO `menu` (`id`, `menu_no`, `menu_name`, `menu_type`, `parent_id`, `sort`, `path`, `component`, `perms_type`, `api_perms`, `web_perms`, `icon`, `context_menu_id`, `frame_flag`, `frame_url`, `cache_flag`, `visible_flag`, `disabled_flag`, `remark`, `deleted`, `create_by`, `create_time`, `update_by`, `update_time`)
VALUES (@menu_id, '', '查询', 3, @product_page, 1, NULL, NULL, 1, 'product:style:query', 'product:style:query', NULL, @product_page, 0, NULL, 0, 1, 0, NULL, 0, 1, CURRENT_TIMESTAMP, 1, CURRENT_TIMESTAMP);

SET @menu_id = @menu_id + 1;
INSERT INTO `menu` (`id`, `menu_no`, `menu_name`, `menu_type`, `parent_id`, `sort`, `path`, `component`, `perms_type`, `api_perms`, `web_perms`, `icon`, `context_menu_id`, `frame_flag`, `frame_url`, `cache_flag`, `visible_flag`, `disabled_flag`, `remark`, `deleted`, `create_by`, `create_time`, `update_by`, `update_time`)
VALUES (@menu_id, '', '新建', 3, @product_page, 2, NULL, NULL, 1, 'product:style:add', 'product:style:add', NULL, @product_page, 0, NULL, 0, 1, 0, NULL, 0, 1, CURRENT_TIMESTAMP, 1, CURRENT_TIMESTAMP);

SET @menu_id = @menu_id + 1;
INSERT INTO `menu` (`id`, `menu_no`, `menu_name`, `menu_type`, `parent_id`, `sort`, `path`, `component`, `perms_type`, `api_perms`, `web_perms`, `icon`, `context_menu_id`, `frame_flag`, `frame_url`, `cache_flag`, `visible_flag`, `disabled_flag`, `remark`, `deleted`, `create_by`, `create_time`, `update_by`, `update_time`)
VALUES (@menu_id, '', '编辑', 3, @product_page, 3, NULL, NULL, 1, 'product:style:update', 'product:style:update', NULL, @product_page, 0, NULL, 0, 1, 0, NULL, 0, 1, CURRENT_TIMESTAMP, 1, CURRENT_TIMESTAMP);

SET @menu_id = @menu_id + 1;
INSERT INTO `menu` (`id`, `menu_no`, `menu_name`, `menu_type`, `parent_id`, `sort`, `path`, `component`, `perms_type`, `api_perms`, `web_perms`, `icon`, `context_menu_id`, `frame_flag`, `frame_url`, `cache_flag`, `visible_flag`, `disabled_flag`, `remark`, `deleted`, `create_by`, `create_time`, `update_by`, `update_time`)
VALUES (@menu_id, '', '删除', 3, @product_page, 4, NULL, NULL, 1, 'product:style:delete', 'product:style:delete', NULL, @product_page, 0, NULL, 0, 1, 0, NULL, 0, 1, CURRENT_TIMESTAMP, 1, CURRENT_TIMESTAMP);

SET @menu_id = @menu_id + 1;
INSERT INTO `menu` (`id`, `menu_no`, `menu_name`, `menu_type`, `parent_id`, `sort`, `path`, `component`, `perms_type`, `api_perms`, `web_perms`, `icon`, `context_menu_id`, `frame_flag`, `frame_url`, `cache_flag`, `visible_flag`, `disabled_flag`, `remark`, `deleted`, `create_by`, `create_time`, `update_by`, `update_time`)
VALUES (@menu_id, 'PRODUCT_BRAND', '品牌档案', 2, @product_root, 3, '/business/product/brand/list', '/business/product/brand/list.vue', 1, NULL, NULL, 'TrademarkOutlined', NULL, 0, NULL, 0, 1, 0, NULL, 0, 1, CURRENT_TIMESTAMP, 1, CURRENT_TIMESTAMP);
SET @product_page = @menu_id;

SET @menu_id = @menu_id + 1;
INSERT INTO `menu` (`id`, `menu_no`, `menu_name`, `menu_type`, `parent_id`, `sort`, `path`, `component`, `perms_type`, `api_perms`, `web_perms`, `icon`, `context_menu_id`, `frame_flag`, `frame_url`, `cache_flag`, `visible_flag`, `disabled_flag`, `remark`, `deleted`, `create_by`, `create_time`, `update_by`, `update_time`)
VALUES (@menu_id, '', '查询', 3, @product_page, 1, NULL, NULL, 1, 'product:brand:query', 'product:brand:query', NULL, @product_page, 0, NULL, 0, 1, 0, NULL, 0, 1, CURRENT_TIMESTAMP, 1, CURRENT_TIMESTAMP);

SET @menu_id = @menu_id + 1;
INSERT INTO `menu` (`id`, `menu_no`, `menu_name`, `menu_type`, `parent_id`, `sort`, `path`, `component`, `perms_type`, `api_perms`, `web_perms`, `icon`, `context_menu_id`, `frame_flag`, `frame_url`, `cache_flag`, `visible_flag`, `disabled_flag`, `remark`, `deleted`, `create_by`, `create_time`, `update_by`, `update_time`)
VALUES (@menu_id, '', '新建', 3, @product_page, 2, NULL, NULL, 1, 'product:brand:add', 'product:brand:add', NULL, @product_page, 0, NULL, 0, 1, 0, NULL, 0, 1, CURRENT_TIMESTAMP, 1, CURRENT_TIMESTAMP);

SET @menu_id = @menu_id + 1;
INSERT INTO `menu` (`id`, `menu_no`, `menu_name`, `menu_type`, `parent_id`, `sort`, `path`, `component`, `perms_type`, `api_perms`, `web_perms`, `icon`, `context_menu_id`, `frame_flag`, `frame_url`, `cache_flag`, `visible_flag`, `disabled_flag`, `remark`, `deleted`, `create_by`, `create_time`, `update_by`, `update_time`)
VALUES (@menu_id, '', '编辑', 3, @product_page, 3, NULL, NULL, 1, 'product:brand:update', 'product:brand:update', NULL, @product_page, 0, NULL, 0, 1, 0, NULL, 0, 1, CURRENT_TIMESTAMP, 1, CURRENT_TIMESTAMP);

SET @menu_id = @menu_id + 1;
INSERT INTO `menu` (`id`, `menu_no`, `menu_name`, `menu_type`, `parent_id`, `sort`, `path`, `component`, `perms_type`, `api_perms`, `web_perms`, `icon`, `context_menu_id`, `frame_flag`, `frame_url`, `cache_flag`, `visible_flag`, `disabled_flag`, `remark`, `deleted`, `create_by`, `create_time`, `update_by`, `update_time`)
VALUES (@menu_id, '', '删除', 3, @product_page, 4, NULL, NULL, 1, 'product:brand:delete', 'product:brand:delete', NULL, @product_page, 0, NULL, 0, 1, 0, NULL, 0, 1, CURRENT_TIMESTAMP, 1, CURRENT_TIMESTAMP);

SET @menu_id = @menu_id + 1;
INSERT INTO `menu` (`id`, `menu_no`, `menu_name`, `menu_type`, `parent_id`, `sort`, `path`, `component`, `perms_type`, `api_perms`, `web_perms`, `icon`, `context_menu_id`, `frame_flag`, `frame_url`, `cache_flag`, `visible_flag`, `disabled_flag`, `remark`, `deleted`, `create_by`, `create_time`, `update_by`, `update_time`)
VALUES (@menu_id, '', '启停', 3, @product_page, 5, NULL, NULL, 1, 'product:brand:disabled', 'product:brand:disabled', NULL, @product_page, 0, NULL, 0, 1, 0, NULL, 0, 1, CURRENT_TIMESTAMP, 1, CURRENT_TIMESTAMP);

SET @menu_id = @menu_id + 1;
INSERT INTO `menu` (`id`, `menu_no`, `menu_name`, `menu_type`, `parent_id`, `sort`, `path`, `component`, `perms_type`, `api_perms`, `web_perms`, `icon`, `context_menu_id`, `frame_flag`, `frame_url`, `cache_flag`, `visible_flag`, `disabled_flag`, `remark`, `deleted`, `create_by`, `create_time`, `update_by`, `update_time`)
VALUES (@menu_id, 'PRODUCT_COLOR', '颜色档案', 2, @product_root, 4, '/business/product/color/list', '/business/product/color/list.vue', 1, NULL, NULL, 'BgColorsOutlined', NULL, 0, NULL, 0, 1, 0, NULL, 0, 1, CURRENT_TIMESTAMP, 1, CURRENT_TIMESTAMP);
SET @product_page = @menu_id;

SET @menu_id = @menu_id + 1;
INSERT INTO `menu` (`id`, `menu_no`, `menu_name`, `menu_type`, `parent_id`, `sort`, `path`, `component`, `perms_type`, `api_perms`, `web_perms`, `icon`, `context_menu_id`, `frame_flag`, `frame_url`, `cache_flag`, `visible_flag`, `disabled_flag`, `remark`, `deleted`, `create_by`, `create_time`, `update_by`, `update_time`)
VALUES (@menu_id, '', '查询', 3, @product_page, 1, NULL, NULL, 1, 'product:color:query', 'product:color:query', NULL, @product_page, 0, NULL, 0, 1, 0, NULL, 0, 1, CURRENT_TIMESTAMP, 1, CURRENT_TIMESTAMP);

SET @menu_id = @menu_id + 1;
INSERT INTO `menu` (`id`, `menu_no`, `menu_name`, `menu_type`, `parent_id`, `sort`, `path`, `component`, `perms_type`, `api_perms`, `web_perms`, `icon`, `context_menu_id`, `frame_flag`, `frame_url`, `cache_flag`, `visible_flag`, `disabled_flag`, `remark`, `deleted`, `create_by`, `create_time`, `update_by`, `update_time`)
VALUES (@menu_id, '', '新建', 3, @product_page, 2, NULL, NULL, 1, 'product:color:add', 'product:color:add', NULL, @product_page, 0, NULL, 0, 1, 0, NULL, 0, 1, CURRENT_TIMESTAMP, 1, CURRENT_TIMESTAMP);

SET @menu_id = @menu_id + 1;
INSERT INTO `menu` (`id`, `menu_no`, `menu_name`, `menu_type`, `parent_id`, `sort`, `path`, `component`, `perms_type`, `api_perms`, `web_perms`, `icon`, `context_menu_id`, `frame_flag`, `frame_url`, `cache_flag`, `visible_flag`, `disabled_flag`, `remark`, `deleted`, `create_by`, `create_time`, `update_by`, `update_time`)
VALUES (@menu_id, '', '编辑', 3, @product_page, 3, NULL, NULL, 1, 'product:color:update', 'product:color:update', NULL, @product_page, 0, NULL, 0, 1, 0, NULL, 0, 1, CURRENT_TIMESTAMP, 1, CURRENT_TIMESTAMP);

SET @menu_id = @menu_id + 1;
INSERT INTO `menu` (`id`, `menu_no`, `menu_name`, `menu_type`, `parent_id`, `sort`, `path`, `component`, `perms_type`, `api_perms`, `web_perms`, `icon`, `context_menu_id`, `frame_flag`, `frame_url`, `cache_flag`, `visible_flag`, `disabled_flag`, `remark`, `deleted`, `create_by`, `create_time`, `update_by`, `update_time`)
VALUES (@menu_id, '', '删除', 3, @product_page, 4, NULL, NULL, 1, 'product:color:delete', 'product:color:delete', NULL, @product_page, 0, NULL, 0, 1, 0, NULL, 0, 1, CURRENT_TIMESTAMP, 1, CURRENT_TIMESTAMP);

SET @menu_id = @menu_id + 1;
INSERT INTO `menu` (`id`, `menu_no`, `menu_name`, `menu_type`, `parent_id`, `sort`, `path`, `component`, `perms_type`, `api_perms`, `web_perms`, `icon`, `context_menu_id`, `frame_flag`, `frame_url`, `cache_flag`, `visible_flag`, `disabled_flag`, `remark`, `deleted`, `create_by`, `create_time`, `update_by`, `update_time`)
VALUES (@menu_id, '', '移类', 3, @product_page, 5, NULL, NULL, 1, 'product:color:move', 'product:color:move', NULL, @product_page, 0, NULL, 0, 1, 0, NULL, 0, 1, CURRENT_TIMESTAMP, 1, CURRENT_TIMESTAMP);

SET @menu_id = @menu_id + 1;
INSERT INTO `menu` (`id`, `menu_no`, `menu_name`, `menu_type`, `parent_id`, `sort`, `path`, `component`, `perms_type`, `api_perms`, `web_perms`, `icon`, `context_menu_id`, `frame_flag`, `frame_url`, `cache_flag`, `visible_flag`, `disabled_flag`, `remark`, `deleted`, `create_by`, `create_time`, `update_by`, `update_time`)
VALUES (@menu_id, '', '颜色审核与撤审', 3, @product_page, 6, NULL, NULL, 1, 'product:color:approve', 'product:color:approve', NULL, @product_page, 0, NULL, 0, 1, 0, NULL, 0, 1, CURRENT_TIMESTAMP, 1, CURRENT_TIMESTAMP);

SET @menu_id = @menu_id + 1;
INSERT INTO `menu` (`id`, `menu_no`, `menu_name`, `menu_type`, `parent_id`, `sort`, `path`, `component`, `perms_type`, `api_perms`, `web_perms`, `icon`, `context_menu_id`, `frame_flag`, `frame_url`, `cache_flag`, `visible_flag`, `disabled_flag`, `remark`, `deleted`, `create_by`, `create_time`, `update_by`, `update_time`)
VALUES (@menu_id, '', '启停', 3, @product_page, 7, NULL, NULL, 1, 'product:color:disabled', 'product:color:disabled', NULL, @product_page, 0, NULL, 0, 1, 0, NULL, 0, 1, CURRENT_TIMESTAMP, 1, CURRENT_TIMESTAMP);

SET @menu_id = @menu_id + 1;
INSERT INTO `menu` (`id`, `menu_no`, `menu_name`, `menu_type`, `parent_id`, `sort`, `path`, `component`, `perms_type`, `api_perms`, `web_perms`, `icon`, `context_menu_id`, `frame_flag`, `frame_url`, `cache_flag`, `visible_flag`, `disabled_flag`, `remark`, `deleted`, `create_by`, `create_time`, `update_by`, `update_time`)
VALUES (@menu_id, 'PRODUCT_SIZE_GROUP', '尺码组档案', 2, @product_root, 5, '/business/product/size-group/list', '/business/product/size-group/list.vue', 1, NULL, NULL, 'ColumnWidthOutlined', NULL, 0, NULL, 0, 1, 0, NULL, 0, 1, CURRENT_TIMESTAMP, 1, CURRENT_TIMESTAMP);
SET @product_page = @menu_id;

SET @menu_id = @menu_id + 1;
INSERT INTO `menu` (`id`, `menu_no`, `menu_name`, `menu_type`, `parent_id`, `sort`, `path`, `component`, `perms_type`, `api_perms`, `web_perms`, `icon`, `context_menu_id`, `frame_flag`, `frame_url`, `cache_flag`, `visible_flag`, `disabled_flag`, `remark`, `deleted`, `create_by`, `create_time`, `update_by`, `update_time`)
VALUES (@menu_id, '', '查询', 3, @product_page, 1, NULL, NULL, 1, 'product:sizeGroup:query', 'product:sizeGroup:query', NULL, @product_page, 0, NULL, 0, 1, 0, NULL, 0, 1, CURRENT_TIMESTAMP, 1, CURRENT_TIMESTAMP);

SET @menu_id = @menu_id + 1;
INSERT INTO `menu` (`id`, `menu_no`, `menu_name`, `menu_type`, `parent_id`, `sort`, `path`, `component`, `perms_type`, `api_perms`, `web_perms`, `icon`, `context_menu_id`, `frame_flag`, `frame_url`, `cache_flag`, `visible_flag`, `disabled_flag`, `remark`, `deleted`, `create_by`, `create_time`, `update_by`, `update_time`)
VALUES (@menu_id, '', '新建', 3, @product_page, 2, NULL, NULL, 1, 'product:sizeGroup:add', 'product:sizeGroup:add', NULL, @product_page, 0, NULL, 0, 1, 0, NULL, 0, 1, CURRENT_TIMESTAMP, 1, CURRENT_TIMESTAMP);

SET @menu_id = @menu_id + 1;
INSERT INTO `menu` (`id`, `menu_no`, `menu_name`, `menu_type`, `parent_id`, `sort`, `path`, `component`, `perms_type`, `api_perms`, `web_perms`, `icon`, `context_menu_id`, `frame_flag`, `frame_url`, `cache_flag`, `visible_flag`, `disabled_flag`, `remark`, `deleted`, `create_by`, `create_time`, `update_by`, `update_time`)
VALUES (@menu_id, '', '编辑', 3, @product_page, 3, NULL, NULL, 1, 'product:sizeGroup:update', 'product:sizeGroup:update', NULL, @product_page, 0, NULL, 0, 1, 0, NULL, 0, 1, CURRENT_TIMESTAMP, 1, CURRENT_TIMESTAMP);

SET @menu_id = @menu_id + 1;
INSERT INTO `menu` (`id`, `menu_no`, `menu_name`, `menu_type`, `parent_id`, `sort`, `path`, `component`, `perms_type`, `api_perms`, `web_perms`, `icon`, `context_menu_id`, `frame_flag`, `frame_url`, `cache_flag`, `visible_flag`, `disabled_flag`, `remark`, `deleted`, `create_by`, `create_time`, `update_by`, `update_time`)
VALUES (@menu_id, '', '删除', 3, @product_page, 4, NULL, NULL, 1, 'product:sizeGroup:delete', 'product:sizeGroup:delete', NULL, @product_page, 0, NULL, 0, 1, 0, NULL, 0, 1, CURRENT_TIMESTAMP, 1, CURRENT_TIMESTAMP);

SET @menu_id = @menu_id + 1;
INSERT INTO `menu` (`id`, `menu_no`, `menu_name`, `menu_type`, `parent_id`, `sort`, `path`, `component`, `perms_type`, `api_perms`, `web_perms`, `icon`, `context_menu_id`, `frame_flag`, `frame_url`, `cache_flag`, `visible_flag`, `disabled_flag`, `remark`, `deleted`, `create_by`, `create_time`, `update_by`, `update_time`)
VALUES (@menu_id, '', '移组', 3, @product_page, 5, NULL, NULL, 1, 'product:sizeGroup:move', 'product:sizeGroup:move', NULL, @product_page, 0, NULL, 0, 1, 0, NULL, 0, 1, CURRENT_TIMESTAMP, 1, CURRENT_TIMESTAMP);

SET @menu_id = @menu_id + 1;
INSERT INTO `menu` (`id`, `menu_no`, `menu_name`, `menu_type`, `parent_id`, `sort`, `path`, `component`, `perms_type`, `api_perms`, `web_perms`, `icon`, `context_menu_id`, `frame_flag`, `frame_url`, `cache_flag`, `visible_flag`, `disabled_flag`, `remark`, `deleted`, `create_by`, `create_time`, `update_by`, `update_time`)
VALUES (@menu_id, '', '启停', 3, @product_page, 6, NULL, NULL, 1, 'product:sizeGroup:disabled', 'product:sizeGroup:disabled', NULL, @product_page, 0, NULL, 0, 1, 0, NULL, 0, 1, CURRENT_TIMESTAMP, 1, CURRENT_TIMESTAMP);

SET @menu_id = @menu_id + 1;
INSERT INTO `menu` (`id`, `menu_no`, `menu_name`, `menu_type`, `parent_id`, `sort`, `path`, `component`, `perms_type`, `api_perms`, `web_perms`, `icon`, `context_menu_id`, `frame_flag`, `frame_url`, `cache_flag`, `visible_flag`, `disabled_flag`, `remark`, `deleted`, `create_by`, `create_time`, `update_by`, `update_time`)
VALUES (@menu_id, 'PRODUCT_ITEM', '款号档案', 2, @product_root, 6, '/business/product/item/list', '/business/product/item/list.vue', 1, NULL, NULL, 'TagsOutlined', NULL, 0, NULL, 0, 1, 0, NULL, 0, 1, CURRENT_TIMESTAMP, 1, CURRENT_TIMESTAMP);
SET @product_page = @menu_id;

SET @menu_id = @menu_id + 1;
INSERT INTO `menu` (`id`, `menu_no`, `menu_name`, `menu_type`, `parent_id`, `sort`, `path`, `component`, `perms_type`, `api_perms`, `web_perms`, `icon`, `context_menu_id`, `frame_flag`, `frame_url`, `cache_flag`, `visible_flag`, `disabled_flag`, `remark`, `deleted`, `create_by`, `create_time`, `update_by`, `update_time`)
VALUES (@menu_id, '', '查询', 3, @product_page, 1, NULL, NULL, 1, 'product:item:query', 'product:item:query', NULL, @product_page, 0, NULL, 0, 1, 0, NULL, 0, 1, CURRENT_TIMESTAMP, 1, CURRENT_TIMESTAMP);

SET @menu_id = @menu_id + 1;
INSERT INTO `menu` (`id`, `menu_no`, `menu_name`, `menu_type`, `parent_id`, `sort`, `path`, `component`, `perms_type`, `api_perms`, `web_perms`, `icon`, `context_menu_id`, `frame_flag`, `frame_url`, `cache_flag`, `visible_flag`, `disabled_flag`, `remark`, `deleted`, `create_by`, `create_time`, `update_by`, `update_time`)
VALUES (@menu_id, '', '新建', 3, @product_page, 2, NULL, NULL, 1, 'product:item:add', 'product:item:add', NULL, @product_page, 0, NULL, 0, 1, 0, NULL, 0, 1, CURRENT_TIMESTAMP, 1, CURRENT_TIMESTAMP);

SET @menu_id = @menu_id + 1;
INSERT INTO `menu` (`id`, `menu_no`, `menu_name`, `menu_type`, `parent_id`, `sort`, `path`, `component`, `perms_type`, `api_perms`, `web_perms`, `icon`, `context_menu_id`, `frame_flag`, `frame_url`, `cache_flag`, `visible_flag`, `disabled_flag`, `remark`, `deleted`, `create_by`, `create_time`, `update_by`, `update_time`)
VALUES (@menu_id, '', '编辑', 3, @product_page, 3, NULL, NULL, 1, 'product:item:update', 'product:item:update', NULL, @product_page, 0, NULL, 0, 1, 0, NULL, 0, 1, CURRENT_TIMESTAMP, 1, CURRENT_TIMESTAMP);

SET @menu_id = @menu_id + 1;
INSERT INTO `menu` (`id`, `menu_no`, `menu_name`, `menu_type`, `parent_id`, `sort`, `path`, `component`, `perms_type`, `api_perms`, `web_perms`, `icon`, `context_menu_id`, `frame_flag`, `frame_url`, `cache_flag`, `visible_flag`, `disabled_flag`, `remark`, `deleted`, `create_by`, `create_time`, `update_by`, `update_time`)
VALUES (@menu_id, '', '删除', 3, @product_page, 4, NULL, NULL, 1, 'product:item:delete', 'product:item:delete', NULL, @product_page, 0, NULL, 0, 1, 0, NULL, 0, 1, CURRENT_TIMESTAMP, 1, CURRENT_TIMESTAMP);

SET @menu_id = @menu_id + 1;
INSERT INTO `menu` (`id`, `menu_no`, `menu_name`, `menu_type`, `parent_id`, `sort`, `path`, `component`, `perms_type`, `api_perms`, `web_perms`, `icon`, `context_menu_id`, `frame_flag`, `frame_url`, `cache_flag`, `visible_flag`, `disabled_flag`, `remark`, `deleted`, `create_by`, `create_time`, `update_by`, `update_time`)
VALUES (@menu_id, '', '款号与规格启停', 3, @product_page, 5, NULL, NULL, 1, 'product:item:status', 'product:item:status', NULL, @product_page, 0, NULL, 0, 1, 0, NULL, 0, 1, CURRENT_TIMESTAMP, 1, CURRENT_TIMESTAMP);

SET @menu_id = @menu_id + 1;
INSERT INTO `menu` (`id`, `menu_no`, `menu_name`, `menu_type`, `parent_id`, `sort`, `path`, `component`, `perms_type`, `api_perms`, `web_perms`, `icon`, `context_menu_id`, `frame_flag`, `frame_url`, `cache_flag`, `visible_flag`, `disabled_flag`, `remark`, `deleted`, `create_by`, `create_time`, `update_by`, `update_time`)
VALUES (@menu_id, '', '生成规格', 3, @product_page, 6, NULL, NULL, 1, 'product:item:generate', 'product:item:generate', NULL, @product_page, 0, NULL, 0, 1, 0, NULL, 0, 1, CURRENT_TIMESTAMP, 1, CURRENT_TIMESTAMP);

SET @menu_id = @menu_id + 1;
INSERT INTO `menu` (`id`, `menu_no`, `menu_name`, `menu_type`, `parent_id`, `sort`, `path`, `component`, `perms_type`, `api_perms`, `web_perms`, `icon`, `context_menu_id`, `frame_flag`, `frame_url`, `cache_flag`, `visible_flag`, `disabled_flag`, `remark`, `deleted`, `create_by`, `create_time`, `update_by`, `update_time`)
VALUES (@menu_id, '', '更新规格价格', 3, @product_page, 7, NULL, NULL, 1, 'product:item:price', 'product:item:price', NULL, @product_page, 0, NULL, 0, 1, 0, NULL, 0, 1, CURRENT_TIMESTAMP, 1, CURRENT_TIMESTAMP);

SET @menu_id = @menu_id + 1;
INSERT INTO `menu` (`id`, `menu_no`, `menu_name`, `menu_type`, `parent_id`, `sort`, `path`, `component`, `perms_type`, `api_perms`, `web_perms`, `icon`, `context_menu_id`, `frame_flag`, `frame_url`, `cache_flag`, `visible_flag`, `disabled_flag`, `remark`, `deleted`, `create_by`, `create_time`, `update_by`, `update_time`)
VALUES (@menu_id, '', '规格价格审核与撤审', 3, @product_page, 8, NULL, NULL, 1, 'product:item:approve', 'product:item:approve', NULL, @product_page, 0, NULL, 0, 1, 0, NULL, 0, 1, CURRENT_TIMESTAMP, 1, CURRENT_TIMESTAMP);

SET @menu_id = @menu_id + 1;
INSERT INTO `menu` (`id`, `menu_no`, `menu_name`, `menu_type`, `parent_id`, `sort`, `path`, `component`, `perms_type`, `api_perms`, `web_perms`, `icon`, `context_menu_id`, `frame_flag`, `frame_url`, `cache_flag`, `visible_flag`, `disabled_flag`, `remark`, `deleted`, `create_by`, `create_time`, `update_by`, `update_time`)
VALUES (@menu_id, '', '维护套装规格对照', 3, @product_page, 9, NULL, NULL, 1, 'product:item:mapping', 'product:item:mapping', NULL, @product_page, 0, NULL, 0, 1, 0, NULL, 0, 1, CURRENT_TIMESTAMP, 1, CURRENT_TIMESTAMP);

SET @menu_id = @menu_id + 1;
INSERT INTO `menu` (`id`, `menu_no`, `menu_name`, `menu_type`, `parent_id`, `sort`, `path`, `component`, `perms_type`, `api_perms`, `web_perms`, `icon`, `context_menu_id`, `frame_flag`, `frame_url`, `cache_flag`, `visible_flag`, `disabled_flag`, `remark`, `deleted`, `create_by`, `create_time`, `update_by`, `update_time`)
VALUES (@menu_id, '', '新增字典选项', 3, @product_page, 10, NULL, NULL, 1, 'product:item:option:add', 'product:item:option:add', NULL, @product_page, 0, NULL, 0, 1, 0, NULL, 0, 1, CURRENT_TIMESTAMP, 1, CURRENT_TIMESTAMP);

-- 只追加共享选项，不改写款号历史文本。主题用字典键，其余七类仍用字典项 ID。
SET @theme_id = (SELECT COALESCE(MAX(id), 0) + 1 FROM dict);
INSERT INTO dict (id, dict_name, dict_code, remark)
VALUES (@theme_id, '款号管理·主题', 'product_theme', '款号档案');


-- 物料领域 · 仅供新库初始化
DROP TABLE IF EXISTS `material_category`;
DROP TABLE IF EXISTS `material_conversion`;
DROP TABLE IF EXISTS `material_item`;
CREATE TABLE `material_category` (
  `id` bigint(20) unsigned NOT NULL COMMENT '主键',
  `code` varchar(32) NOT NULL COMMENT '分类编码',
  `auto_code` tinyint unsigned NOT NULL DEFAULT 0 COMMENT '编码由系统生成',
  `name` varchar(100) NOT NULL COMMENT '分类名称',
  `parent_id` bigint(20) unsigned DEFAULT NULL COMMENT '上级分类',
  `kind_id` bigint(20) unsigned NOT NULL COMMENT '物料类型',
  `sort_order` int unsigned NOT NULL DEFAULT 0 COMMENT '排序号',
  `inspection_free` tinyint unsigned NOT NULL DEFAULT 0 COMMENT '免检',
  `shelf_life` int unsigned DEFAULT NULL COMMENT '保质期（天）',
  `remark` varchar(1000) DEFAULT NULL COMMENT '备注',
  `disabled_flag` tinyint unsigned NOT NULL DEFAULT 0 COMMENT '停用',
  `version` int unsigned NOT NULL DEFAULT 0 COMMENT '版本号',
  `deleted` tinyint unsigned NOT NULL DEFAULT 0 COMMENT '逻辑删除',
  `create_by` bigint(20) unsigned NOT NULL DEFAULT 0 COMMENT '创建人',
  `create_time` datetime NOT NULL COMMENT '创建时间',
  `update_by` bigint(20) unsigned NOT NULL DEFAULT 0 COMMENT '更新人',
  `update_time` datetime DEFAULT NULL COMMENT '更新时间',
  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_category_code` ((IF(deleted=0,code,NULL))),
  UNIQUE KEY `uk_sibling` ((COALESCE(parent_id,0)),(IF(deleted=0,name,NULL))),
  KEY `idx_parent` (parent_id,deleted)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_as_cs COMMENT='物料领域·物料分类';

CREATE TABLE `material_conversion` (
  `id` bigint(20) unsigned NOT NULL COMMENT '主键',
  `name` varchar(100) NOT NULL COMMENT '换算名称',
  `purchase_unit_id` bigint(20) unsigned NOT NULL COMMENT '采购单位',
  `process_unit_id` bigint(20) unsigned NOT NULL COMMENT '工艺单位',
  `by_weight` tinyint unsigned NOT NULL DEFAULT 0 COMMENT '按克重幅宽换算',
  `purchase_qty` decimal(22,8) unsigned DEFAULT NULL COMMENT '采购数量',
  `process_qty` decimal(22,8) unsigned DEFAULT NULL COMMENT '工艺数量',
  `remark` varchar(1000) DEFAULT NULL COMMENT '备注',
  `disabled_flag` tinyint unsigned NOT NULL DEFAULT 0 COMMENT '停用',
  `version` int unsigned NOT NULL DEFAULT 0 COMMENT '版本号',
  `deleted` tinyint unsigned NOT NULL DEFAULT 0 COMMENT '逻辑删除',
  `create_by` bigint(20) unsigned NOT NULL DEFAULT 0 COMMENT '创建人',
  `create_time` datetime NOT NULL COMMENT '创建时间',
  `update_by` bigint(20) unsigned NOT NULL DEFAULT 0 COMMENT '更新人',
  `update_time` datetime DEFAULT NULL COMMENT '更新时间',
  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_pair` ((IF(deleted=0,LEAST(purchase_unit_id,process_unit_id),NULL)),(GREATEST(purchase_unit_id,process_unit_id))),
  CHECK (purchase_unit_id <> process_unit_id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_as_cs COMMENT='物料领域·单位换算';

CREATE TABLE `material_item` (
  `id` bigint(20) unsigned NOT NULL COMMENT '主键',
  `code` varchar(80) NOT NULL COMMENT '物料编码',
  `auto_code` tinyint unsigned NOT NULL DEFAULT 0 COMMENT '编码由系统生成',
  `image_ids` json DEFAULT NULL COMMENT '物料图片',
  `name` varchar(160) NOT NULL COMMENT '物料名称',
  `category_id` bigint(20) unsigned NOT NULL COMMENT '物料分类',
  `specifications` json DEFAULT NULL COMMENT '规格',
  `colors` json DEFAULT NULL COMMENT '颜色及色号',
  `composition` varchar(200) DEFAULT NULL COMMENT '成分',
  `gram_weight` decimal(22,8) unsigned DEFAULT NULL COMMENT '克重（g/㎡）',
  `fabric_width` decimal(22,8) unsigned DEFAULT NULL COMMENT '幅宽（cm）',
  `shrink_warp` decimal(22,8) unsigned DEFAULT NULL COMMENT '经缩率（%）',
  `shrink_weft` decimal(22,8) unsigned DEFAULT NULL COMMENT '纬缩率（%）',
  `loss_rate` decimal(22,8) unsigned DEFAULT NULL COMMENT '损耗率（%）',
  `purchase_unit_id` bigint(20) unsigned NOT NULL COMMENT '采购单位',
  `process_unit_id` bigint(20) unsigned NOT NULL COMMENT '工艺单位',
  `supplier_name` varchar(160) DEFAULT NULL COMMENT '供应商',
  `supplier_code` varchar(80) DEFAULT NULL COMMENT '供应商料号',
  `cost_price` decimal(22,8) unsigned DEFAULT NULL COMMENT '成本价',
  `purchase_price` decimal(22,8) unsigned DEFAULT NULL COMMENT '含税采购价',
  `net_price` decimal(22,8) unsigned DEFAULT NULL COMMENT '未税采购价',
  `min_order` decimal(22,8) unsigned DEFAULT NULL COMMENT '起订量',
  `lead_days` int unsigned DEFAULT NULL COMMENT '采购周期（天）',
  `safety_stock` decimal(22,8) unsigned DEFAULT NULL COMMENT '安全库存',
  `attachment_ids` json DEFAULT NULL COMMENT '附件',
  `remark` varchar(1000) DEFAULT NULL COMMENT '备注',
  `disabled_flag` tinyint unsigned NOT NULL DEFAULT 0 COMMENT '停用',
  `department_id` bigint(20) unsigned NOT NULL COMMENT '建档部门',
  `version` int unsigned NOT NULL DEFAULT 0 COMMENT '版本号',
  `deleted` tinyint unsigned NOT NULL DEFAULT 0 COMMENT '逻辑删除',
  `create_by` bigint(20) unsigned NOT NULL DEFAULT 0 COMMENT '创建人',
  `create_time` datetime NOT NULL COMMENT '创建时间',
  `update_by` bigint(20) unsigned NOT NULL DEFAULT 0 COMMENT '更新人',
  `update_time` datetime DEFAULT NULL COMMENT '更新时间',
  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_code` (code),
  KEY `idx_category` (category_id,deleted),
  KEY `idx_department` (department_id,deleted),
  KEY `idx_creator` (create_by,deleted),
  KEY `idx_pair` (purchase_unit_id,process_unit_id,deleted)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_as_cs COMMENT='物料领域·面辅料档案';
-- 保留款号现有单位的 ID、键及启停状态。先按键和标签排除企业已维护的单位。
SET @unit_id = (SELECT id FROM dict WHERE dict_code='product_unit' AND deleted=0);
UPDATE dict SET dict_name='计量单位',remark='款号及面辅料共用' WHERE id=@unit_id AND dict_name='款号管理·计量单位';
SET @data_id = (SELECT COALESCE(MAX(id),0) FROM dict_data);
SET @data_id = @data_id + 1;
INSERT INTO dict_data (id,dict_id,data_value,data_label,sort_order)
SELECT @data_id, @unit_id, '米', '米', 100 FROM DUAL
WHERE NOT EXISTS (SELECT 1 FROM dict_data WHERE dict_id=@unit_id AND deleted=0 AND (data_value='米' OR data_label='米'));
SET @data_id = @data_id + 1;
INSERT INTO dict_data (id,dict_id,data_value,data_label,sort_order)
SELECT @data_id, @unit_id, '码', '码', 99 FROM DUAL
WHERE NOT EXISTS (SELECT 1 FROM dict_data WHERE dict_id=@unit_id AND deleted=0 AND (data_value='码' OR data_label='码'));
SET @data_id = @data_id + 1;
INSERT INTO dict_data (id,dict_id,data_value,data_label,sort_order)
SELECT @data_id, @unit_id, '厘米', '厘米', 98 FROM DUAL
WHERE NOT EXISTS (SELECT 1 FROM dict_data WHERE dict_id=@unit_id AND deleted=0 AND (data_value='厘米' OR data_label='厘米'));
SET @data_id = @data_id + 1;
INSERT INTO dict_data (id,dict_id,data_value,data_label,sort_order)
SELECT @data_id, @unit_id, '毫米', '毫米', 97 FROM DUAL
WHERE NOT EXISTS (SELECT 1 FROM dict_data WHERE dict_id=@unit_id AND deleted=0 AND (data_value='毫米' OR data_label='毫米'));
SET @data_id = @data_id + 1;
INSERT INTO dict_data (id,dict_id,data_value,data_label,sort_order)
SELECT @data_id, @unit_id, '英寸', '英寸', 96 FROM DUAL
WHERE NOT EXISTS (SELECT 1 FROM dict_data WHERE dict_id=@unit_id AND deleted=0 AND (data_value='英寸' OR data_label='英寸'));
SET @data_id = @data_id + 1;
INSERT INTO dict_data (id,dict_id,data_value,data_label,sort_order)
SELECT @data_id, @unit_id, '公斤', '公斤', 95 FROM DUAL
WHERE NOT EXISTS (SELECT 1 FROM dict_data WHERE dict_id=@unit_id AND deleted=0 AND (data_value='公斤' OR data_label='公斤'));
SET @data_id = @data_id + 1;
INSERT INTO dict_data (id,dict_id,data_value,data_label,sort_order)
SELECT @data_id, @unit_id, '克', '克', 94 FROM DUAL
WHERE NOT EXISTS (SELECT 1 FROM dict_data WHERE dict_id=@unit_id AND deleted=0 AND (data_value='克' OR data_label='克'));
SET @data_id = @data_id + 1;
INSERT INTO dict_data (id,dict_id,data_value,data_label,sort_order)
SELECT @data_id, @unit_id, '斤', '斤', 93 FROM DUAL
WHERE NOT EXISTS (SELECT 1 FROM dict_data WHERE dict_id=@unit_id AND deleted=0 AND (data_value='斤' OR data_label='斤'));
SET @data_id = @data_id + 1;
INSERT INTO dict_data (id,dict_id,data_value,data_label,sort_order)
SELECT @data_id, @unit_id, '个', '个', 92 FROM DUAL
WHERE NOT EXISTS (SELECT 1 FROM dict_data WHERE dict_id=@unit_id AND deleted=0 AND (data_value='个' OR data_label='个'));
SET @data_id = @data_id + 1;
INSERT INTO dict_data (id,dict_id,data_value,data_label,sort_order)
SELECT @data_id, @unit_id, '件', '件', 91 FROM DUAL
WHERE NOT EXISTS (SELECT 1 FROM dict_data WHERE dict_id=@unit_id AND deleted=0 AND (data_value='件' OR data_label='件'));
SET @data_id = @data_id + 1;
INSERT INTO dict_data (id,dict_id,data_value,data_label,sort_order)
SELECT @data_id, @unit_id, '条', '条', 90 FROM DUAL
WHERE NOT EXISTS (SELECT 1 FROM dict_data WHERE dict_id=@unit_id AND deleted=0 AND (data_value='条' OR data_label='条'));
SET @data_id = @data_id + 1;
INSERT INTO dict_data (id,dict_id,data_value,data_label,sort_order)
SELECT @data_id, @unit_id, '粒', '粒', 89 FROM DUAL
WHERE NOT EXISTS (SELECT 1 FROM dict_data WHERE dict_id=@unit_id AND deleted=0 AND (data_value='粒' OR data_label='粒'));
SET @data_id = @data_id + 1;
INSERT INTO dict_data (id,dict_id,data_value,data_label,sort_order)
SELECT @data_id, @unit_id, '套', '套', 88 FROM DUAL
WHERE NOT EXISTS (SELECT 1 FROM dict_data WHERE dict_id=@unit_id AND deleted=0 AND (data_value='套' OR data_label='套'));
SET @data_id = @data_id + 1;
INSERT INTO dict_data (id,dict_id,data_value,data_label,sort_order)
SELECT @data_id, @unit_id, '双', '双', 87 FROM DUAL
WHERE NOT EXISTS (SELECT 1 FROM dict_data WHERE dict_id=@unit_id AND deleted=0 AND (data_value='双' OR data_label='双'));
SET @data_id = @data_id + 1;
INSERT INTO dict_data (id,dict_id,data_value,data_label,sort_order)
SELECT @data_id, @unit_id, '对', '对', 86 FROM DUAL
WHERE NOT EXISTS (SELECT 1 FROM dict_data WHERE dict_id=@unit_id AND deleted=0 AND (data_value='对' OR data_label='对'));
SET @data_id = @data_id + 1;
INSERT INTO dict_data (id,dict_id,data_value,data_label,sort_order)
SELECT @data_id, @unit_id, '包', '包', 85 FROM DUAL
WHERE NOT EXISTS (SELECT 1 FROM dict_data WHERE dict_id=@unit_id AND deleted=0 AND (data_value='包' OR data_label='包'));
SET @data_id = @data_id + 1;
INSERT INTO dict_data (id,dict_id,data_value,data_label,sort_order)
SELECT @data_id, @unit_id, '卷', '卷', 84 FROM DUAL
WHERE NOT EXISTS (SELECT 1 FROM dict_data WHERE dict_id=@unit_id AND deleted=0 AND (data_value='卷' OR data_label='卷'));
SET @data_id = @data_id + 1;
INSERT INTO dict_data (id,dict_id,data_value,data_label,sort_order)
SELECT @data_id, @unit_id, '箱', '箱', 83 FROM DUAL
WHERE NOT EXISTS (SELECT 1 FROM dict_data WHERE dict_id=@unit_id AND deleted=0 AND (data_value='箱' OR data_label='箱'));
SET @data_id = @data_id + 1;
INSERT INTO dict_data (id,dict_id,data_value,data_label,sort_order)
SELECT @data_id, @unit_id, '平方米', '平方米', 82 FROM DUAL
WHERE NOT EXISTS (SELECT 1 FROM dict_data WHERE dict_id=@unit_id AND deleted=0 AND (data_value='平方米' OR data_label='平方米'));
SET @data_id = @data_id + 1;
INSERT INTO dict_data (id,dict_id,data_value,data_label,sort_order)
SELECT @data_id, @unit_id, '打', '打', 81 FROM DUAL
WHERE NOT EXISTS (SELECT 1 FROM dict_data WHERE dict_id=@unit_id AND deleted=0 AND (data_value='打' OR data_label='打'));
SET @data_id = @data_id + 1;
INSERT INTO dict_data (id,dict_id,data_value,data_label,sort_order)
SELECT @data_id, @unit_id, '张', '张', 80 FROM DUAL
WHERE NOT EXISTS (SELECT 1 FROM dict_data WHERE dict_id=@unit_id AND deleted=0 AND (data_value='张' OR data_label='张'));
SET @data_id = @data_id + 1;
INSERT INTO dict_data (id,dict_id,data_value,data_label,sort_order)
SELECT @data_id, @unit_id, '只', '只', 79 FROM DUAL
WHERE NOT EXISTS (SELECT 1 FROM dict_data WHERE dict_id=@unit_id AND deleted=0 AND (data_value='只' OR data_label='只'));
SET @data_id = @data_id + 1;
INSERT INTO dict_data (id,dict_id,data_value,data_label,sort_order)
SELECT @data_id, @unit_id, '根', '根', 78 FROM DUAL
WHERE NOT EXISTS (SELECT 1 FROM dict_data WHERE dict_id=@unit_id AND deleted=0 AND (data_value='根' OR data_label='根'));
SET @data_id = @data_id + 1;
INSERT INTO dict_data (id,dict_id,data_value,data_label,sort_order)
SELECT @data_id, @unit_id, '盒', '盒', 77 FROM DUAL
WHERE NOT EXISTS (SELECT 1 FROM dict_data WHERE dict_id=@unit_id AND deleted=0 AND (data_value='盒' OR data_label='盒'));

SET @kind_id = (SELECT COALESCE(MAX(id),0) FROM dict);
SET @kind_id = @kind_id + 1;
INSERT INTO dict (id,dict_name,dict_code,remark) VALUES (@kind_id,'物料类型','material_kind','物料分类');
SET @data_id = @data_id + 1;
INSERT INTO dict_data (id,dict_id,data_value,data_label,sort_order)
SELECT @data_id, @kind_id, '面料', '面料', 100 FROM DUAL
WHERE NOT EXISTS (SELECT 1 FROM dict_data WHERE dict_id=@kind_id AND deleted=0 AND (data_value='面料' OR data_label='面料'));
SET @data_id = @data_id + 1;
INSERT INTO dict_data (id,dict_id,data_value,data_label,sort_order)
SELECT @data_id, @kind_id, '车缝辅料', '车缝辅料', 99 FROM DUAL
WHERE NOT EXISTS (SELECT 1 FROM dict_data WHERE dict_id=@kind_id AND deleted=0 AND (data_value='车缝辅料' OR data_label='车缝辅料'));
SET @data_id = @data_id + 1;
INSERT INTO dict_data (id,dict_id,data_value,data_label,sort_order)
SELECT @data_id, @kind_id, '包装辅料', '包装辅料', 98 FROM DUAL
WHERE NOT EXISTS (SELECT 1 FROM dict_data WHERE dict_id=@kind_id AND deleted=0 AND (data_value='包装辅料' OR data_label='包装辅料'));
SET @data_id = @data_id + 1;
INSERT INTO dict_data (id,dict_id,data_value,data_label,sort_order)
SELECT @data_id, @kind_id, '纱线', '纱线', 97 FROM DUAL
WHERE NOT EXISTS (SELECT 1 FROM dict_data WHERE dict_id=@kind_id AND deleted=0 AND (data_value='纱线' OR data_label='纱线'));
SET @data_id = @data_id + 1;
INSERT INTO dict_data (id,dict_id,data_value,data_label,sort_order)
SELECT @data_id, @kind_id, '易耗品', '易耗品', 96 FROM DUAL
WHERE NOT EXISTS (SELECT 1 FROM dict_data WHERE dict_id=@kind_id AND deleted=0 AND (data_value='易耗品' OR data_label='易耗品'));
SET @data_id = @data_id + 1;
INSERT INTO dict_data (id,dict_id,data_value,data_label,sort_order)
SELECT @data_id, @kind_id, '纸箱', '纸箱', 95 FROM DUAL
WHERE NOT EXISTS (SELECT 1 FROM dict_data WHERE dict_id=@kind_id AND deleted=0 AND (data_value='纸箱' OR data_label='纸箱'));
SET @data_id = @data_id + 1;
INSERT INTO dict_data (id,dict_id,data_value,data_label,sort_order)
SELECT @data_id, @kind_id, '工具', '工具', 94 FROM DUAL
WHERE NOT EXISTS (SELECT 1 FROM dict_data WHERE dict_id=@kind_id AND deleted=0 AND (data_value='工具' OR data_label='工具'));
SET @data_id = @data_id + 1;
INSERT INTO dict_data (id,dict_id,data_value,data_label,sort_order)
SELECT @data_id, @kind_id, '线仓', '线仓', 93 FROM DUAL
WHERE NOT EXISTS (SELECT 1 FROM dict_data WHERE dict_id=@kind_id AND deleted=0 AND (data_value='线仓' OR data_label='线仓'));
SET @data_id = @data_id + 1;
INSERT INTO dict_data (id,dict_id,data_value,data_label,sort_order)
SELECT @data_id, @kind_id, '二次工艺', '二次工艺', 92 FROM DUAL
WHERE NOT EXISTS (SELECT 1 FROM dict_data WHERE dict_id=@kind_id AND deleted=0 AND (data_value='二次工艺' OR data_label='二次工艺'));

SET @menu_id = (SELECT COALESCE(MAX(id),0) FROM menu);
SET @menu_id = @menu_id + 1;
INSERT INTO `menu` (`id`, `menu_no`, `menu_name`, `menu_type`, `parent_id`, `sort`, `path`, `component`, `perms_type`, `api_perms`, `web_perms`, `icon`, `context_menu_id`, `frame_flag`, `frame_url`, `cache_flag`, `visible_flag`, `disabled_flag`, `remark`, `deleted`, `create_by`, `create_time`, `update_by`, `update_time`)
VALUES (@menu_id, 'MATERIAL_ROOT', '物料管理', 1, 0, 21, '/business/material', NULL, 1, NULL, NULL, 'AppstoreOutlined', NULL, 0, NULL, 0, 1, 0, NULL, 0, 1, CURRENT_TIMESTAMP, 1, CURRENT_TIMESTAMP);
SET @material_root = @menu_id;
SET @menu_id = @menu_id + 1;
INSERT INTO `menu` (`id`, `menu_no`, `menu_name`, `menu_type`, `parent_id`, `sort`, `path`, `component`, `perms_type`, `api_perms`, `web_perms`, `icon`, `context_menu_id`, `frame_flag`, `frame_url`, `cache_flag`, `visible_flag`, `disabled_flag`, `remark`, `deleted`, `create_by`, `create_time`, `update_by`, `update_time`)
VALUES (@menu_id, 'MATERIAL_CATEGORY', '物料分类', 2, @material_root, 1, '/business/material/category/list', '/business/material/category/list.vue', 1, NULL, NULL, 'ProfileOutlined', NULL, 0, NULL, 0, 1, 0, NULL, 0, 1, CURRENT_TIMESTAMP, 1, CURRENT_TIMESTAMP);
SET @material_page = @menu_id;
SET @menu_id = @menu_id + 1;
INSERT INTO `menu` (`id`, `menu_no`, `menu_name`, `menu_type`, `parent_id`, `sort`, `path`, `component`, `perms_type`, `api_perms`, `web_perms`, `icon`, `context_menu_id`, `frame_flag`, `frame_url`, `cache_flag`, `visible_flag`, `disabled_flag`, `remark`, `deleted`, `create_by`, `create_time`, `update_by`, `update_time`)
VALUES (@menu_id, '', '查询', 3, @material_page, 1, NULL, NULL, 1, 'material:category:query', 'material:category:query', NULL, @material_page, 0, NULL, 0, 1, 0, NULL, 0, 1, CURRENT_TIMESTAMP, 1, CURRENT_TIMESTAMP);
SET @menu_id = @menu_id + 1;
INSERT INTO `menu` (`id`, `menu_no`, `menu_name`, `menu_type`, `parent_id`, `sort`, `path`, `component`, `perms_type`, `api_perms`, `web_perms`, `icon`, `context_menu_id`, `frame_flag`, `frame_url`, `cache_flag`, `visible_flag`, `disabled_flag`, `remark`, `deleted`, `create_by`, `create_time`, `update_by`, `update_time`)
VALUES (@menu_id, '', '新建', 3, @material_page, 2, NULL, NULL, 1, 'material:category:add', 'material:category:add', NULL, @material_page, 0, NULL, 0, 1, 0, NULL, 0, 1, CURRENT_TIMESTAMP, 1, CURRENT_TIMESTAMP);
SET @menu_id = @menu_id + 1;
INSERT INTO `menu` (`id`, `menu_no`, `menu_name`, `menu_type`, `parent_id`, `sort`, `path`, `component`, `perms_type`, `api_perms`, `web_perms`, `icon`, `context_menu_id`, `frame_flag`, `frame_url`, `cache_flag`, `visible_flag`, `disabled_flag`, `remark`, `deleted`, `create_by`, `create_time`, `update_by`, `update_time`)
VALUES (@menu_id, '', '编辑', 3, @material_page, 3, NULL, NULL, 1, 'material:category:update', 'material:category:update', NULL, @material_page, 0, NULL, 0, 1, 0, NULL, 0, 1, CURRENT_TIMESTAMP, 1, CURRENT_TIMESTAMP);
SET @menu_id = @menu_id + 1;
INSERT INTO `menu` (`id`, `menu_no`, `menu_name`, `menu_type`, `parent_id`, `sort`, `path`, `component`, `perms_type`, `api_perms`, `web_perms`, `icon`, `context_menu_id`, `frame_flag`, `frame_url`, `cache_flag`, `visible_flag`, `disabled_flag`, `remark`, `deleted`, `create_by`, `create_time`, `update_by`, `update_time`)
VALUES (@menu_id, '', '启停', 3, @material_page, 4, NULL, NULL, 1, 'material:category:disabled', 'material:category:disabled', NULL, @material_page, 0, NULL, 0, 1, 0, NULL, 0, 1, CURRENT_TIMESTAMP, 1, CURRENT_TIMESTAMP);
SET @menu_id = @menu_id + 1;
INSERT INTO `menu` (`id`, `menu_no`, `menu_name`, `menu_type`, `parent_id`, `sort`, `path`, `component`, `perms_type`, `api_perms`, `web_perms`, `icon`, `context_menu_id`, `frame_flag`, `frame_url`, `cache_flag`, `visible_flag`, `disabled_flag`, `remark`, `deleted`, `create_by`, `create_time`, `update_by`, `update_time`)
VALUES (@menu_id, '', '删除', 3, @material_page, 5, NULL, NULL, 1, 'material:category:delete', 'material:category:delete', NULL, @material_page, 0, NULL, 0, 1, 0, NULL, 0, 1, CURRENT_TIMESTAMP, 1, CURRENT_TIMESTAMP);
SET @menu_id = @menu_id + 1;
INSERT INTO `menu` (`id`, `menu_no`, `menu_name`, `menu_type`, `parent_id`, `sort`, `path`, `component`, `perms_type`, `api_perms`, `web_perms`, `icon`, `context_menu_id`, `frame_flag`, `frame_url`, `cache_flag`, `visible_flag`, `disabled_flag`, `remark`, `deleted`, `create_by`, `create_time`, `update_by`, `update_time`)
VALUES (@menu_id, 'MATERIAL_CONVERSION', '单位换算', 2, @material_root, 3, '/business/material/conversion/list', '/business/material/conversion/list.vue', 1, NULL, NULL, 'ProfileOutlined', NULL, 0, NULL, 0, 1, 0, NULL, 0, 1, CURRENT_TIMESTAMP, 1, CURRENT_TIMESTAMP);
SET @material_page = @menu_id;
SET @menu_id = @menu_id + 1;
INSERT INTO `menu` (`id`, `menu_no`, `menu_name`, `menu_type`, `parent_id`, `sort`, `path`, `component`, `perms_type`, `api_perms`, `web_perms`, `icon`, `context_menu_id`, `frame_flag`, `frame_url`, `cache_flag`, `visible_flag`, `disabled_flag`, `remark`, `deleted`, `create_by`, `create_time`, `update_by`, `update_time`)
VALUES (@menu_id, '', '查询', 3, @material_page, 1, NULL, NULL, 1, 'material:conversion:query', 'material:conversion:query', NULL, @material_page, 0, NULL, 0, 1, 0, NULL, 0, 1, CURRENT_TIMESTAMP, 1, CURRENT_TIMESTAMP);
SET @menu_id = @menu_id + 1;
INSERT INTO `menu` (`id`, `menu_no`, `menu_name`, `menu_type`, `parent_id`, `sort`, `path`, `component`, `perms_type`, `api_perms`, `web_perms`, `icon`, `context_menu_id`, `frame_flag`, `frame_url`, `cache_flag`, `visible_flag`, `disabled_flag`, `remark`, `deleted`, `create_by`, `create_time`, `update_by`, `update_time`)
VALUES (@menu_id, '', '新建', 3, @material_page, 2, NULL, NULL, 1, 'material:conversion:add', 'material:conversion:add', NULL, @material_page, 0, NULL, 0, 1, 0, NULL, 0, 1, CURRENT_TIMESTAMP, 1, CURRENT_TIMESTAMP);
SET @menu_id = @menu_id + 1;
INSERT INTO `menu` (`id`, `menu_no`, `menu_name`, `menu_type`, `parent_id`, `sort`, `path`, `component`, `perms_type`, `api_perms`, `web_perms`, `icon`, `context_menu_id`, `frame_flag`, `frame_url`, `cache_flag`, `visible_flag`, `disabled_flag`, `remark`, `deleted`, `create_by`, `create_time`, `update_by`, `update_time`)
VALUES (@menu_id, '', '编辑', 3, @material_page, 3, NULL, NULL, 1, 'material:conversion:update', 'material:conversion:update', NULL, @material_page, 0, NULL, 0, 1, 0, NULL, 0, 1, CURRENT_TIMESTAMP, 1, CURRENT_TIMESTAMP);
SET @menu_id = @menu_id + 1;
INSERT INTO `menu` (`id`, `menu_no`, `menu_name`, `menu_type`, `parent_id`, `sort`, `path`, `component`, `perms_type`, `api_perms`, `web_perms`, `icon`, `context_menu_id`, `frame_flag`, `frame_url`, `cache_flag`, `visible_flag`, `disabled_flag`, `remark`, `deleted`, `create_by`, `create_time`, `update_by`, `update_time`)
VALUES (@menu_id, '', '启停', 3, @material_page, 4, NULL, NULL, 1, 'material:conversion:disabled', 'material:conversion:disabled', NULL, @material_page, 0, NULL, 0, 1, 0, NULL, 0, 1, CURRENT_TIMESTAMP, 1, CURRENT_TIMESTAMP);
SET @menu_id = @menu_id + 1;
INSERT INTO `menu` (`id`, `menu_no`, `menu_name`, `menu_type`, `parent_id`, `sort`, `path`, `component`, `perms_type`, `api_perms`, `web_perms`, `icon`, `context_menu_id`, `frame_flag`, `frame_url`, `cache_flag`, `visible_flag`, `disabled_flag`, `remark`, `deleted`, `create_by`, `create_time`, `update_by`, `update_time`)
VALUES (@menu_id, '', '删除', 3, @material_page, 5, NULL, NULL, 1, 'material:conversion:delete', 'material:conversion:delete', NULL, @material_page, 0, NULL, 0, 1, 0, NULL, 0, 1, CURRENT_TIMESTAMP, 1, CURRENT_TIMESTAMP);
SET @menu_id = @menu_id + 1;
INSERT INTO `menu` (`id`, `menu_no`, `menu_name`, `menu_type`, `parent_id`, `sort`, `path`, `component`, `perms_type`, `api_perms`, `web_perms`, `icon`, `context_menu_id`, `frame_flag`, `frame_url`, `cache_flag`, `visible_flag`, `disabled_flag`, `remark`, `deleted`, `create_by`, `create_time`, `update_by`, `update_time`)
VALUES (@menu_id, 'MATERIAL_ITEM', '面辅料档案', 2, @material_root, 4, '/business/material/item/list', '/business/material/item/list.vue', 1, NULL, NULL, 'ProfileOutlined', NULL, 0, NULL, 0, 1, 0, NULL, 0, 1, CURRENT_TIMESTAMP, 1, CURRENT_TIMESTAMP);
SET @material_page = @menu_id;
SET @menu_id = @menu_id + 1;
INSERT INTO `menu` (`id`, `menu_no`, `menu_name`, `menu_type`, `parent_id`, `sort`, `path`, `component`, `perms_type`, `api_perms`, `web_perms`, `icon`, `context_menu_id`, `frame_flag`, `frame_url`, `cache_flag`, `visible_flag`, `disabled_flag`, `remark`, `deleted`, `create_by`, `create_time`, `update_by`, `update_time`)
VALUES (@menu_id, '', '查询', 3, @material_page, 1, NULL, NULL, 1, 'material:item:query', 'material:item:query', NULL, @material_page, 0, NULL, 0, 1, 0, NULL, 0, 1, CURRENT_TIMESTAMP, 1, CURRENT_TIMESTAMP);
SET @menu_id = @menu_id + 1;
INSERT INTO `menu` (`id`, `menu_no`, `menu_name`, `menu_type`, `parent_id`, `sort`, `path`, `component`, `perms_type`, `api_perms`, `web_perms`, `icon`, `context_menu_id`, `frame_flag`, `frame_url`, `cache_flag`, `visible_flag`, `disabled_flag`, `remark`, `deleted`, `create_by`, `create_time`, `update_by`, `update_time`)
VALUES (@menu_id, '', '新建', 3, @material_page, 2, NULL, NULL, 1, 'material:item:add', 'material:item:add', NULL, @material_page, 0, NULL, 0, 1, 0, NULL, 0, 1, CURRENT_TIMESTAMP, 1, CURRENT_TIMESTAMP);
SET @menu_id = @menu_id + 1;
INSERT INTO `menu` (`id`, `menu_no`, `menu_name`, `menu_type`, `parent_id`, `sort`, `path`, `component`, `perms_type`, `api_perms`, `web_perms`, `icon`, `context_menu_id`, `frame_flag`, `frame_url`, `cache_flag`, `visible_flag`, `disabled_flag`, `remark`, `deleted`, `create_by`, `create_time`, `update_by`, `update_time`)
VALUES (@menu_id, '', '编辑', 3, @material_page, 3, NULL, NULL, 1, 'material:item:update', 'material:item:update', NULL, @material_page, 0, NULL, 0, 1, 0, NULL, 0, 1, CURRENT_TIMESTAMP, 1, CURRENT_TIMESTAMP);
SET @menu_id = @menu_id + 1;
INSERT INTO `menu` (`id`, `menu_no`, `menu_name`, `menu_type`, `parent_id`, `sort`, `path`, `component`, `perms_type`, `api_perms`, `web_perms`, `icon`, `context_menu_id`, `frame_flag`, `frame_url`, `cache_flag`, `visible_flag`, `disabled_flag`, `remark`, `deleted`, `create_by`, `create_time`, `update_by`, `update_time`)
VALUES (@menu_id, '', '启停', 3, @material_page, 4, NULL, NULL, 1, 'material:item:disabled', 'material:item:disabled', NULL, @material_page, 0, NULL, 0, 1, 0, NULL, 0, 1, CURRENT_TIMESTAMP, 1, CURRENT_TIMESTAMP);
SET @menu_id = @menu_id + 1;
INSERT INTO `menu` (`id`, `menu_no`, `menu_name`, `menu_type`, `parent_id`, `sort`, `path`, `component`, `perms_type`, `api_perms`, `web_perms`, `icon`, `context_menu_id`, `frame_flag`, `frame_url`, `cache_flag`, `visible_flag`, `disabled_flag`, `remark`, `deleted`, `create_by`, `create_time`, `update_by`, `update_time`)
VALUES (@menu_id, '', '删除', 3, @material_page, 5, NULL, NULL, 1, 'material:item:delete', 'material:item:delete', NULL, @material_page, 0, NULL, 0, 1, 0, NULL, 0, 1, CURRENT_TIMESTAMP, 1, CURRENT_TIMESTAMP);

SET FOREIGN_KEY_CHECKS = 1;

-- 只隐藏序列号，保留原定义、记录和权限。
UPDATE menu SET visible_flag=0 WHERE menu_no='SUPPORT_SERIAL_NUMBER' AND deleted=0;
SET @support_root = (SELECT id FROM menu WHERE menu_no='SUPPORT_ROOT' AND deleted=0);
SET @menu_id = (SELECT COALESCE(MAX(id),0) FROM menu);
SET @menu_id = @menu_id + 1;
INSERT INTO `menu` (`id`, `menu_no`, `menu_name`, `menu_type`, `parent_id`, `sort`, `path`, `component`, `perms_type`, `api_perms`, `web_perms`, `icon`, `context_menu_id`, `frame_flag`, `frame_url`, `cache_flag`, `visible_flag`, `disabled_flag`, `remark`, `deleted`, `create_by`, `create_time`, `update_by`, `update_time`)
VALUES (@menu_id, 'SUPPORT_BIZ_NO', '通用单号', 2, @support_root, 1, '/support/biz-no/list', '/support/biz-no/list.vue', 1, NULL, NULL, 'NumberOutlined', NULL, 0, NULL, 0, 1, 0, NULL, 0, 1, CURRENT_TIMESTAMP, 1, CURRENT_TIMESTAMP);
SET @biz_page = @menu_id;
SET @menu_id = @menu_id + 1;
INSERT INTO `menu` (`id`, `menu_no`, `menu_name`, `menu_type`, `parent_id`, `sort`, `path`, `component`, `perms_type`, `api_perms`, `web_perms`, `icon`, `context_menu_id`, `frame_flag`, `frame_url`, `cache_flag`, `visible_flag`, `disabled_flag`, `remark`, `deleted`, `create_by`, `create_time`, `update_by`, `update_time`)
VALUES (@menu_id, '', '查询', 3, @biz_page, 1, NULL, NULL, 1, 'support:bizNo:query', 'support:bizNo:query', NULL, @biz_page, 0, NULL, 0, 1, 0, NULL, 0, 1, CURRENT_TIMESTAMP, 1, CURRENT_TIMESTAMP);
SET @biz_page = (SELECT id FROM menu WHERE menu_no='PRODUCT_ITEM' AND deleted=0);
SET @menu_id = @menu_id + 1;
INSERT INTO `menu` (`id`, `menu_no`, `menu_name`, `menu_type`, `parent_id`, `sort`, `path`, `component`, `perms_type`, `api_perms`, `web_perms`, `icon`, `context_menu_id`, `frame_flag`, `frame_url`, `cache_flag`, `visible_flag`, `disabled_flag`, `remark`, `deleted`, `create_by`, `create_time`, `update_by`, `update_time`)
VALUES (@menu_id, '', '导入', 3, @biz_page, 90, NULL, NULL, 1, 'product:item:import', 'product:item:import', NULL, @biz_page, 0, NULL, 0, 1, 0, NULL, 0, 1, CURRENT_TIMESTAMP, 1, CURRENT_TIMESTAMP);
SET @biz_page = (SELECT id FROM menu WHERE menu_no='PRODUCT_BRAND' AND deleted=0);
SET @menu_id = @menu_id + 1;
INSERT INTO `menu` (`id`, `menu_no`, `menu_name`, `menu_type`, `parent_id`, `sort`, `path`, `component`, `perms_type`, `api_perms`, `web_perms`, `icon`, `context_menu_id`, `frame_flag`, `frame_url`, `cache_flag`, `visible_flag`, `disabled_flag`, `remark`, `deleted`, `create_by`, `create_time`, `update_by`, `update_time`)
VALUES (@menu_id, '', '导入', 3, @biz_page, 90, NULL, NULL, 1, 'product:brand:import', 'product:brand:import', NULL, @biz_page, 0, NULL, 0, 1, 0, NULL, 0, 1, CURRENT_TIMESTAMP, 1, CURRENT_TIMESTAMP);
SET @biz_page = (SELECT id FROM menu WHERE menu_no='PRODUCT_CATEGORY' AND deleted=0);
SET @menu_id = @menu_id + 1;
INSERT INTO `menu` (`id`, `menu_no`, `menu_name`, `menu_type`, `parent_id`, `sort`, `path`, `component`, `perms_type`, `api_perms`, `web_perms`, `icon`, `context_menu_id`, `frame_flag`, `frame_url`, `cache_flag`, `visible_flag`, `disabled_flag`, `remark`, `deleted`, `create_by`, `create_time`, `update_by`, `update_time`)
VALUES (@menu_id, '', '导入', 3, @biz_page, 90, NULL, NULL, 1, 'product:category:import', 'product:category:import', NULL, @biz_page, 0, NULL, 0, 1, 0, NULL, 0, 1, CURRENT_TIMESTAMP, 1, CURRENT_TIMESTAMP);
SET @biz_page = (SELECT id FROM menu WHERE menu_no='PRODUCT_COLOR' AND deleted=0);
SET @menu_id = @menu_id + 1;
INSERT INTO `menu` (`id`, `menu_no`, `menu_name`, `menu_type`, `parent_id`, `sort`, `path`, `component`, `perms_type`, `api_perms`, `web_perms`, `icon`, `context_menu_id`, `frame_flag`, `frame_url`, `cache_flag`, `visible_flag`, `disabled_flag`, `remark`, `deleted`, `create_by`, `create_time`, `update_by`, `update_time`)
VALUES (@menu_id, '', '导入', 3, @biz_page, 90, NULL, NULL, 1, 'product:color:import', 'product:color:import', NULL, @biz_page, 0, NULL, 0, 1, 0, NULL, 0, 1, CURRENT_TIMESTAMP, 1, CURRENT_TIMESTAMP);
SET @biz_page = (SELECT id FROM menu WHERE menu_no='PRODUCT_SIZE_GROUP' AND deleted=0);
SET @menu_id = @menu_id + 1;
INSERT INTO `menu` (`id`, `menu_no`, `menu_name`, `menu_type`, `parent_id`, `sort`, `path`, `component`, `perms_type`, `api_perms`, `web_perms`, `icon`, `context_menu_id`, `frame_flag`, `frame_url`, `cache_flag`, `visible_flag`, `disabled_flag`, `remark`, `deleted`, `create_by`, `create_time`, `update_by`, `update_time`)
VALUES (@menu_id, '', '导入', 3, @biz_page, 90, NULL, NULL, 1, 'product:sizeGroup:import', 'product:sizeGroup:import', NULL, @biz_page, 0, NULL, 0, 1, 0, NULL, 0, 1, CURRENT_TIMESTAMP, 1, CURRENT_TIMESTAMP);
SET @biz_page = (SELECT id FROM menu WHERE menu_no='MATERIAL_CATEGORY' AND deleted=0);
SET @menu_id = @menu_id + 1;
INSERT INTO `menu` (`id`, `menu_no`, `menu_name`, `menu_type`, `parent_id`, `sort`, `path`, `component`, `perms_type`, `api_perms`, `web_perms`, `icon`, `context_menu_id`, `frame_flag`, `frame_url`, `cache_flag`, `visible_flag`, `disabled_flag`, `remark`, `deleted`, `create_by`, `create_time`, `update_by`, `update_time`)
VALUES (@menu_id, '', '导入', 3, @biz_page, 90, NULL, NULL, 1, 'material:category:import', 'material:category:import', NULL, @biz_page, 0, NULL, 0, 1, 0, NULL, 0, 1, CURRENT_TIMESTAMP, 1, CURRENT_TIMESTAMP);
SET @biz_page = (SELECT id FROM menu WHERE menu_no='MATERIAL_ITEM' AND deleted=0);
SET @menu_id = @menu_id + 1;
INSERT INTO `menu` (`id`, `menu_no`, `menu_name`, `menu_type`, `parent_id`, `sort`, `path`, `component`, `perms_type`, `api_perms`, `web_perms`, `icon`, `context_menu_id`, `frame_flag`, `frame_url`, `cache_flag`, `visible_flag`, `disabled_flag`, `remark`, `deleted`, `create_by`, `create_time`, `update_by`, `update_time`)
VALUES (@menu_id, '', '导入', 3, @biz_page, 90, NULL, NULL, 1, 'material:item:import', 'material:item:import', NULL, @biz_page, 0, NULL, 0, 1, 0, NULL, 0, 1, CURRENT_TIMESTAMP, 1, CURRENT_TIMESTAMP);

DROP TABLE IF EXISTS `material_item_element`;
DROP TABLE IF EXISTS `material_item_attribute`;
DROP TABLE IF EXISTS `material_item_risk`;
DROP TABLE IF EXISTS `material_item_file_note`;
-- 仅面辅料档案拥有的明细，关联随主档授权及版本控制。
CREATE TABLE `material_item_element` (
  `id` bigint(20) unsigned NOT NULL COMMENT '主键',
  `item_id` bigint(20) unsigned NOT NULL COMMENT '面辅料档案 ID',
  `sort_order` int unsigned NOT NULL COMMENT '显示顺序',
  `level_name` varchar(60) DEFAULT NULL COMMENT '层次',
  `name` varchar(80) DEFAULT NULL COMMENT '成分名称',
  `name_en` varchar(140) DEFAULT NULL COMMENT '英文名称',
  `ratio` decimal(5,2) unsigned NOT NULL COMMENT '占比',
  `remark` varchar(300) DEFAULT NULL COMMENT '备注',
  `version` int unsigned NOT NULL DEFAULT 0 COMMENT '版本号',
  `deleted` tinyint unsigned NOT NULL DEFAULT 0 COMMENT '逻辑删除',
  `create_by` bigint(20) unsigned NOT NULL DEFAULT 0 COMMENT '创建人',
  `create_time` datetime NOT NULL COMMENT '创建时间',
  `update_by` bigint(20) unsigned NOT NULL DEFAULT 0 COMMENT '更新人',
  `update_time` datetime DEFAULT NULL COMMENT '更新时间',
  PRIMARY KEY (`id`),
  KEY `idx_item_order` (item_id,deleted,sort_order)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_as_cs COMMENT='物料领域·成分明细';

CREATE TABLE `material_item_attribute` (
  `id` bigint(20) unsigned NOT NULL COMMENT '主键',
  `item_id` bigint(20) unsigned NOT NULL COMMENT '面辅料档案 ID',
  `sort_order` int unsigned NOT NULL COMMENT '显示顺序',
  `name` varchar(80) DEFAULT NULL COMMENT '属性名称',
  `value_text` varchar(500) DEFAULT NULL COMMENT '属性值',
  `version` int unsigned NOT NULL DEFAULT 0 COMMENT '版本号',
  `deleted` tinyint unsigned NOT NULL DEFAULT 0 COMMENT '逻辑删除',
  `create_by` bigint(20) unsigned NOT NULL DEFAULT 0 COMMENT '创建人',
  `create_time` datetime NOT NULL COMMENT '创建时间',
  `update_by` bigint(20) unsigned NOT NULL DEFAULT 0 COMMENT '更新人',
  `update_time` datetime DEFAULT NULL COMMENT '更新时间',
  PRIMARY KEY (`id`),
  KEY `idx_item_order` (item_id,deleted,sort_order)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_as_cs COMMENT='物料领域·扩展属性';

CREATE TABLE `material_item_risk` (
  `id` bigint(20) unsigned NOT NULL COMMENT '主键',
  `item_id` bigint(20) unsigned NOT NULL COMMENT '面辅料档案 ID',
  `sort_order` int unsigned NOT NULL COMMENT '显示顺序',
  `risk_type` varchar(80) DEFAULT NULL COMMENT '风险类型',
  `content` varchar(500) DEFAULT NULL COMMENT '风险内容',
  `advice` varchar(500) DEFAULT NULL COMMENT '应对方案',
  `remark` varchar(300) DEFAULT NULL COMMENT '备注',
  `version` int unsigned NOT NULL DEFAULT 0 COMMENT '版本号',
  `deleted` tinyint unsigned NOT NULL DEFAULT 0 COMMENT '逻辑删除',
  `create_by` bigint(20) unsigned NOT NULL DEFAULT 0 COMMENT '创建人',
  `create_time` datetime NOT NULL COMMENT '创建时间',
  `update_by` bigint(20) unsigned NOT NULL DEFAULT 0 COMMENT '更新人',
  `update_time` datetime DEFAULT NULL COMMENT '更新时间',
  PRIMARY KEY (`id`),
  KEY `idx_item_order` (item_id,deleted,sort_order)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_as_cs COMMENT='物料领域·风险评估';

CREATE TABLE `material_item_file_note` (
  `id` bigint(20) unsigned NOT NULL COMMENT '主键',
  `item_id` bigint(20) unsigned NOT NULL COMMENT '面辅料档案 ID',
  `sort_order` int unsigned NOT NULL COMMENT '显示顺序',
  `file_id` bigint(20) unsigned NOT NULL COMMENT '文件 ID',
  `image_flag` tinyint unsigned NOT NULL DEFAULT 0 COMMENT '是否图片',
  `name` varchar(160) DEFAULT NULL COMMENT '显示名称',
  `remark` varchar(500) DEFAULT NULL COMMENT '说明',
  `note` varchar(300) DEFAULT NULL COMMENT '标注',
  `portrait` tinyint unsigned NOT NULL DEFAULT 0 COMMENT '竖版',
  `version` int unsigned NOT NULL DEFAULT 0 COMMENT '版本号',
  `deleted` tinyint unsigned NOT NULL DEFAULT 0 COMMENT '逻辑删除',
  `create_by` bigint(20) unsigned NOT NULL DEFAULT 0 COMMENT '创建人',
  `create_time` datetime NOT NULL COMMENT '创建时间',
  `update_by` bigint(20) unsigned NOT NULL DEFAULT 0 COMMENT '更新人',
  `update_time` datetime DEFAULT NULL COMMENT '更新时间',
  PRIMARY KEY (`id`),
  KEY `idx_item_order` (item_id,deleted,sort_order)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_as_cs COMMENT='物料领域·图档说明';

DROP TABLE IF EXISTS `product_item_material`;
DROP TABLE IF EXISTS `material_item_spec`;
DROP TABLE IF EXISTS `material_item_unit`;
DROP TABLE IF EXISTS `material_item_season`;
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

-- 20261223.07 全量初始化补充
DROP TABLE IF EXISTS `product_item_tech`;
-- 20261223.07 面辅料分档，既有记录按物料分类归属，不向普通账号新增授权
ALTER TABLE material_item ADD COLUMN accessory_flag tinyint unsigned NOT NULL DEFAULT 0 COMMENT '是否属于辅料档案',
  ADD KEY idx_archive (accessory_flag,deleted,department_id,create_by);
UPDATE material_item m JOIN material_category c ON c.id=m.category_id JOIN dict_data d ON d.id=c.kind_id
SET m.accessory_flag=(d.data_value NOT IN ('面料','纱线')) WHERE m.id>0;

ALTER TABLE product_item_material
  ADD COLUMN spec_name varchar(100) DEFAULT NULL COMMENT '选用规格',
  ADD COLUMN color_number varchar(160) DEFAULT NULL COMMENT '选用物料颜色色号',
  ADD COLUMN style_color varchar(80) DEFAULT NULL COMMENT '适用款色编码',
  ADD COLUMN style_size varchar(80) DEFAULT NULL COMMENT '适用款码编码',
  ADD COLUMN loss_rate decimal(12,8) DEFAULT NULL COMMENT '损耗百分比';
UPDATE product_item_material u JOIN material_item m ON m.id=u.material_id
SET u.snapshot=JSON_SET(u.snapshot,'$.accessory',IF(m.accessory_flag=1,CAST('true' AS JSON),CAST('false' AS JSON))),
    u.primary_flag=IF(m.accessory_flag=1,0,u.primary_flag) WHERE u.id>0;

CREATE TABLE `product_item_tech` (
  `id` bigint(20) unsigned NOT NULL COMMENT '所属款号主键',
  `measurements` json DEFAULT NULL COMMENT '尺寸表',
  `crafts` json DEFAULT NULL COMMENT '工艺说明',
  `operations` json DEFAULT NULL COMMENT '二次工艺',
  `attachments` json DEFAULT NULL COMMENT '资料文件管理编号',
  PRIMARY KEY (`id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_as_cs COMMENT='产品领域·款号技术资料，版本和审计由主档管理';

SET @old_page=(SELECT id FROM menu WHERE menu_no='MATERIAL_ITEM' AND deleted=0);
UPDATE menu SET menu_name='面料档案' WHERE id=@old_page;
SET @menu_id=(SELECT MAX(id) FROM menu);
SET @new_page=@menu_id+1;
INSERT INTO menu (id,menu_no,menu_name,menu_type,parent_id,sort,path,component,perms_type,icon,create_by,create_time)
SELECT @new_page,'MATERIAL_ACCESSORY','辅料档案',2,parent_id,sort+1,'/business/material/accessory/list','/business/material/accessory/list.vue',1,icon,1,CURRENT_TIMESTAMP
FROM menu WHERE id=@old_page;
INSERT INTO menu (id,menu_no,menu_name,menu_type,parent_id,sort,perms_type,api_perms,web_perms,context_menu_id,create_by,create_time)
SELECT @new_page+ROW_NUMBER() OVER(ORDER BY id),'',menu_name,3,@new_page,sort,perms_type,
 REPLACE(api_perms,'material:item:','material:accessory:'),REPLACE(web_perms,'material:item:','material:accessory:'),@new_page,1,CURRENT_TIMESTAMP
FROM menu WHERE parent_id=@old_page AND menu_type=3 AND api_perms LIKE 'material:item:%' AND deleted=0;
SET @biz_page=(SELECT id FROM menu WHERE menu_no='PRODUCT_ITEM' AND deleted=0);
SET @menu_id=(SELECT MAX(id) FROM menu);
INSERT INTO menu (id,menu_no,menu_name,menu_type,parent_id,sort,perms_type,api_perms,web_perms,context_menu_id,create_by,create_time)
VALUES (@menu_id+1,'','批量移动分类',3,@biz_page,91,1,'product:item:move','product:item:move',@biz_page,1,CURRENT_TIMESTAMP);
INSERT INTO menu (id,menu_no,menu_name,menu_type,parent_id,sort,perms_type,api_perms,web_perms,context_menu_id,create_by,create_time)
VALUES (@menu_id+2,'','导出',3,@biz_page,92,1,'product:item:export','product:item:export',@biz_page,1,CURRENT_TIMESTAMP);
INSERT INTO menu (id,menu_no,menu_name,menu_type,parent_id,sort,perms_type,api_perms,web_perms,context_menu_id,create_by,create_time)
VALUES (@menu_id+3,'','批量导入图片',3,@biz_page,93,1,'product:item:pictures','product:item:pictures',@biz_page,1,CURRENT_TIMESTAMP);

-- 新装库须继续执行 README 主线增量。公司页面设计操作依赖基线之后新增的业务菜单，
-- 在 V20261225.04 后执行 migration/versions/V20261225.05__page_design_permissions.sql，不预授角色。
