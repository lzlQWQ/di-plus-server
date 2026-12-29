-- 前置为样品订单、生产订单。仅为走专用转单入口的新订单建立关系，旧单不按相似款号回填。
CREATE TABLE sample_production_link (
  production_id bigint(20) unsigned NOT NULL COMMENT '目标生产订单主键',
  sample_id bigint(20) unsigned NOT NULL COMMENT '来源样品订单主键',
  sample_version int unsigned NOT NULL COMMENT '转单时样品订单版本',
  released_at datetime DEFAULT NULL COMMENT '目标草稿作废或删除释放时间',
  active_sample_id bigint(20) unsigned GENERATED ALWAYS AS
    (CASE WHEN released_at IS NULL THEN sample_id ELSE NULL END) STORED COMMENT '当前占用的样品订单主键',
  create_by bigint(20) NOT NULL DEFAULT 0 COMMENT '创建人',
  create_time datetime NOT NULL COMMENT '创建时间',
  update_by bigint(20) NOT NULL DEFAULT 0 COMMENT '更新人',
  update_time datetime DEFAULT NULL COMMENT '更新时间',
  PRIMARY KEY (production_id),
  UNIQUE KEY uk_active_sample (active_sample_id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_as_cs COMMENT='样衣管理·样品订单转生产订单占用及释放';
