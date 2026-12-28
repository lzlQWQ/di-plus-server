-- 样衣逐件借还、评审批注和返修派工。依赖 V20261228.27 和样品基础表。
-- 停写并备份原单、明细和归还流水。新增列均为空，历史借单继续按数量归还。
-- 逐件码按已审样品订单号、原行序、件序生成，扫码后每行一件。占用由订单锁串行保护。
-- 复查旧单行数、数量和归还流水不变，拒绝重复借出和重复派工。任一 DDL 失败停止，按备份恢复。
-- 样衣评审和排期沿用原单及审批。原两表均有 5 个非主键索引，单独按来源主键保留有效占用。
ALTER TABLE sample_document
  ADD COLUMN repair_review_id bigint(20) unsigned NULL COMMENT '样板返修排期来源评审' AFTER source_id,
  ADD CONSTRAINT chk_sample_repair_kind CHECK (repair_review_id IS NULL OR (kind='schedule' AND source_id IS NOT NULL));

ALTER TABLE sample_line
  ADD COLUMN piece_code varchar(64) NULL COMMENT '样衣逐件码' AFTER biz_size,
  ADD CONSTRAINT chk_sample_piece_qty CHECK (piece_code IS NULL OR (quantity IS NOT NULL AND quantity=1 AND CHAR_LENGTH(piece_code)>0)),
  ADD COLUMN repair_line_id bigint(20) unsigned NULL COMMENT '样板返修排期来源评审行' AFTER node_id,
  ADD COLUMN review_image_id bigint(20) unsigned NULL COMMENT '样衣评审图片文件' AFTER suggestion,
  ADD COLUMN point_x decimal(5,2) unsigned NULL COMMENT '从图片左端起的横坐标百分数' AFTER review_image_id,
  ADD COLUMN point_y decimal(5,2) unsigned NULL COMMENT '从图片上端起的纵坐标百分数' AFTER point_x,
  ADD COLUMN annotation varchar(300) NULL COMMENT '样衣图片批注' AFTER point_y,
  ADD CONSTRAINT chk_sample_review_annotation CHECK (
    (annotation IS NULL OR review_image_id IS NOT NULL) AND
    ((point_x IS NULL AND point_y IS NULL) OR
     (point_x IS NOT NULL AND point_y IS NOT NULL AND point_x<=100 AND point_y<=100 AND annotation IS NOT NULL))
  );

-- 仅保存有效关联；撤销后原单保留历史来源。使用评审单与排期单原主键，无独立单号及状态。
CREATE TABLE sample_repair_link (
  review_id bigint(20) unsigned NOT NULL COMMENT '已审核返修评审单主键',
  schedule_id bigint(20) unsigned NOT NULL COMMENT '有效返修排期单主键',
  create_by bigint(20) NOT NULL DEFAULT 0 COMMENT '创建人',
  create_time datetime NOT NULL COMMENT '创建时间',
  update_by bigint(20) NOT NULL DEFAULT 0 COMMENT '更新人',
  update_time datetime DEFAULT NULL COMMENT '更新时间',
  PRIMARY KEY (review_id),
  UNIQUE KEY uk_sample_repair_schedule (schedule_id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_as_cs COMMENT='样衣管理 · 有效返修排期关联';
