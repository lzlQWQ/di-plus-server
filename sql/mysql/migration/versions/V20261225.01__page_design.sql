-- 系统管理。档案值的权限、并发版本和事务随所属主档，发布配置不修改业务表。
CREATE TABLE support_page_design (
    id bigint unsigned NOT NULL COMMENT '设计主键',
    resource_code varchar(64) NOT NULL COMMENT '档案资源',
    revision int unsigned NOT NULL DEFAULT 0 COMMENT '发布版本',
    layout_text mediumtext NOT NULL COMMENT '发布布局及退役定义 JSON 文本',
    update_by bigint unsigned NOT NULL DEFAULT 0 COMMENT '发布人',
    update_time datetime NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '发布时间',
    PRIMARY KEY (id), UNIQUE KEY uk_page_resource(resource_code)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_as_cs COMMENT='系统管理-档案页面设计';

INSERT INTO support_page_design (id,resource_code,layout_text) VALUES
(1,'productItem','{"fields":[],"actions":[]}'),
(2,'materialItem','{"fields":[],"actions":[]}'),
(3,'materialAccessory','{"fields":[],"actions":[]}');

CREATE TABLE support_page_value (
    id bigint unsigned NOT NULL COMMENT '值主键',
    resource_code varchar(64) NOT NULL COMMENT '档案资源',
    record_id bigint unsigned NOT NULL COMMENT '所属档案主键',
    field_code varchar(48) NOT NULL COMMENT '永久字段标识',
    position_no int unsigned NOT NULL COMMENT '值顺序',
    stored_value varchar(500) NOT NULL COMMENT '规范化原值或字典项主键',
    update_by bigint unsigned NOT NULL COMMENT '修改人',
    update_time datetime NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '更新时间',
    PRIMARY KEY(id),
    UNIQUE KEY uk_page_position(resource_code,record_id,field_code,position_no),
    KEY idx_page_filter(resource_code,field_code,stored_value(64),record_id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_as_cs COMMENT='系统管理-档案动态字段当前值';

CREATE TABLE support_page_event (
    id bigint unsigned NOT NULL COMMENT '事件号',
    resource_code varchar(64) NOT NULL COMMENT '档案资源',
    action_code varchar(48) NOT NULL COMMENT '业务动作',
    target_key varchar(64) NOT NULL COMMENT '服务端目标别名',
    record_ids text NOT NULL COMMENT '档案主键列表',
    result varchar(24) NOT NULL DEFAULT 'PENDING' COMMENT '投递结果',
    create_by bigint unsigned NOT NULL COMMENT '操作者',
    create_time datetime NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '发生时间',
    update_time datetime NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '最后处理',
    PRIMARY KEY(id), KEY idx_page_dispatch(result,id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_as_cs COMMENT='系统管理-档案按钮通知发件箱';
