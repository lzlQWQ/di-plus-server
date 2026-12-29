-- 样品附属单据行，依赖 V20261228.39。停写并备份 sample_document、sample_line。
-- 升级前确认 sample_detail 不存在，新增列均未部署。中断后按表结构逐项比对，禁止整份重放。
ALTER TABLE sample_document
    ADD finance_time datetime DEFAULT NULL COMMENT '样单财审时间' AFTER return_date,
    ADD revision_count int unsigned NOT NULL DEFAULT 0 COMMENT '评审复议次数' AFTER finance_time,
    ADD closed_time datetime DEFAULT NULL COMMENT '样板进度关闭时间' AFTER revision_count,
    ADD factory_id bigint(20) unsigned DEFAULT NULL COMMENT '样品加工厂' AFTER closed_time,
    ADD sent_time datetime DEFAULT NULL COMMENT '样品模拟送厂时间' AFTER factory_id;
ALTER TABLE sample_line
    ADD team_name varchar(120) DEFAULT NULL COMMENT '派工组' AFTER node_id;
-- detail_group 的枚举为 materials 样单用料、crafts 工序、measurements 客户尺寸、packaging 包装、pictures 样衣图档、experiments 样衣实验。
-- deleted 为 0 表示有效，1 表示已删除。
CREATE TABLE sample_detail (
    id bigint(20) unsigned NOT NULL COMMENT '附属业务行主键',
    document_id bigint(20) unsigned NOT NULL COMMENT '样品订单或样衣评审主键',
    detail_group varchar(32) NOT NULL COMMENT '业务行分组',
    biz_seq int unsigned NOT NULL COMMENT '组内行号',
    material_id bigint(20) unsigned DEFAULT NULL COMMENT '面辅料',
    quantity decimal(26,8) unsigned DEFAULT NULL COMMENT '单耗',
    spec varchar(120) DEFAULT NULL COMMENT '规格',
    usage_name varchar(120) DEFAULT NULL COMMENT '用途',
    loss_rate decimal(26,8) unsigned DEFAULT NULL COMMENT '损耗率（%）',
    line_remark varchar(500) DEFAULT NULL COMMENT '明细备注',
    operation_name varchar(120) DEFAULT NULL COMMENT '工序名称',
    part varchar(120) DEFAULT NULL COMMENT '部位',
    employee_id bigint(20) unsigned DEFAULT NULL COMMENT '员工',
    hours decimal(26,8) unsigned DEFAULT NULL COMMENT '工时',
    price decimal(26,8) unsigned DEFAULT NULL COMMENT '工价（元）',
    measure_part varchar(120) DEFAULT NULL COMMENT '尺寸部位',
    measure_size varchar(120) DEFAULT NULL COMMENT '尺码',
    standard_value decimal(26,8) unsigned DEFAULT NULL COMMENT '标准尺寸',
    actual_value decimal(26,8) unsigned DEFAULT NULL COMMENT '实测尺寸',
    tolerance decimal(26,8) unsigned DEFAULT NULL COMMENT '允许偏差',
    pack_name varchar(120) DEFAULT NULL COMMENT '包装名称',
    pack_quantity decimal(26,8) unsigned DEFAULT NULL COMMENT '包装数量',
    pack_unit varchar(120) DEFAULT NULL COMMENT '包装单位',
    photo_id bigint(20) unsigned DEFAULT NULL COMMENT '样衣图片',
    photo_caption varchar(120) DEFAULT NULL COMMENT '图片说明',
    test_part varchar(120) DEFAULT NULL COMMENT '实验部位',
    test_color varchar(120) DEFAULT NULL COMMENT '实验颜色',
    experiment_name varchar(120) DEFAULT NULL COMMENT '实验项目',
    verify_duration decimal(26,8) unsigned DEFAULT NULL COMMENT '验证时长',
    verify_frequency decimal(26,8) unsigned DEFAULT NULL COMMENT '验证次数',
    verify_result varchar(120) DEFAULT NULL COMMENT '验证结果',
    handle_scheme varchar(120) DEFAULT NULL COMMENT '处理方案',
    handle_result varchar(120) DEFAULT NULL COMMENT '处理结果',
    failure_reason varchar(120) DEFAULT NULL COMMENT '不合格原因',
    responsibility_owner varchar(120) DEFAULT NULL COMMENT '责任归属',
    version int unsigned NOT NULL DEFAULT 0 COMMENT '版本',
    deleted tinyint unsigned NOT NULL DEFAULT 0 COMMENT '删除标记',
    create_by bigint(20) NOT NULL DEFAULT 0 COMMENT '创建人',
    create_time datetime NOT NULL COMMENT '创建时间',
    update_by bigint(20) NOT NULL DEFAULT 0 COMMENT '更新人',
    update_time datetime DEFAULT NULL COMMENT '更新时间',
    PRIMARY KEY(id),
    KEY idx_sample_detail_doc(document_id,detail_group,deleted,biz_seq),
    KEY idx_sample_detail_material(material_id,deleted),
    KEY idx_sample_detail_employee(employee_id,deleted),
    KEY idx_sample_detail_photo(photo_id,deleted)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_as_cs COMMENT='样品订单与评审附属明细';
-- 校验历史单据的复议次数为零，原有单据不产生附属明细。回退时先导出新数据，再由备份恢复。
