CREATE TABLE support_webhook (
 id bigint unsigned NOT NULL COMMENT '配置主键',
 resource_code varchar(64) NOT NULL COMMENT '业务资源',
 category varchar(48) NOT NULL COMMENT '分类名称',
 name varchar(64) NOT NULL COMMENT '配置名称',
 sealed_config mediumtext NOT NULL COMMENT '密封的地址、请求头和映射定义',
 disabled tinyint unsigned NOT NULL DEFAULT 0 COMMENT '停用标记',
 version int unsigned NOT NULL DEFAULT 1 COMMENT '乐观锁版本',
 create_by bigint unsigned NOT NULL COMMENT '创建人',
 update_by bigint unsigned NOT NULL COMMENT '更新人',
 create_time datetime NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
 update_time datetime NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
 PRIMARY KEY(id), UNIQUE KEY uk_hook_name(resource_code,category,name)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_as_cs COMMENT='系统管理-业务 Webhook 配置';

CREATE TABLE support_webhook_event (
 id bigint unsigned NOT NULL COMMENT '事件号',
 request_id char(36) NOT NULL COMMENT '请求唯一标识',
 hook_id bigint unsigned NOT NULL COMMENT '配置主键',
 hook_version int unsigned NOT NULL COMMENT '绑定的配置版本',
 resource_code varchar(64) NOT NULL COMMENT '业务资源',
 button_key varchar(100) NOT NULL COMMENT '操作标识',
 row_count int unsigned NOT NULL COMMENT '主表数量',
 result varchar(32) NOT NULL COMMENT '投递摘要',
 envelope mediumtext NULL COMMENT '投递前临时密封正文，结束立即清除',
 key_id char(16) NOT NULL COMMENT '投递实例密钥标识',
 revision int unsigned NOT NULL COMMENT '页面版本',
 create_by bigint unsigned NOT NULL COMMENT '调用人',
 create_time datetime NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
 update_time datetime NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '最后处理时间',
 PRIMARY KEY(id), UNIQUE KEY uk_hook_request(request_id), KEY idx_hook_queue(result,key_id,id), KEY idx_hook_log(hook_id,id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_as_cs COMMENT='系统管理-Webhook 待发队列和脱敏结果';
