-- V20261229.153，依赖 .48 检验参数表。核对无同名字段与约束后单次执行，保留原主上级及授权。
ALTER TABLE `quality_criterion`
    ADD COLUMN `extra_parent_ids` json DEFAULT NULL COMMENT '检验内容或不良定义的其他上级主键列表' AFTER `parent_id`,
    ADD CONSTRAINT `ck_criterion_extra_parents` CHECK (
        `extra_parent_ids` IS NULL OR
        (`kind` IN ('CONTENT', 'BAD') AND JSON_TYPE(`extra_parent_ids`) = 'ARRAY' AND JSON_LENGTH(`extra_parent_ids`) BETWEEN 1 AND 50)
    );
-- kind：CONTENT 检验内容关联其他工艺节点，BAD 不良定义关联其他检验内容。其余类型只使用原层级。
