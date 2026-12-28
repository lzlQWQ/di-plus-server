-- 生产制单按套装组成下达。前置 V20261228.86，停写并备份 mps_order、mps_line 和 finished_inspection 后运行。
-- 普通制单新增字段全部为空，既有数量和单号保持原值。单号保留编码规则流水并容纳子款名后缀。
-- 运行后检查唯一键 uk_mps_number、两表 CHECK 和检验单来源号长度，抽查旧单仍可查看。无角色授权、无历史回填。
-- MySQL DDL 隐式提交，任一步失败须停写，核实版本记录并从备份恢复三表。
ALTER TABLE finished_inspection
    MODIFY COLUMN mps_no varchar(384) NOT NULL COMMENT '制单号',
    MODIFY COLUMN item_name varchar(300) DEFAULT NULL COMMENT '款名';

ALTER TABLE mps_order
    MODIFY COLUMN number varchar(384) NOT NULL COMMENT '制单编号',
    ADD COLUMN split_item_id bigint unsigned NULL COMMENT '拆单子款主键' AFTER remark,
    ADD COLUMN split_part_id bigint unsigned NULL COMMENT '套装组成行主键' AFTER split_item_id,
    ADD CONSTRAINT chk_mps_split CHECK ((split_item_id IS NULL) = (split_part_id IS NULL));

ALTER TABLE mps_line
    ADD COLUMN set_item_id bigint unsigned NULL COMMENT '来源套装款号主键' AFTER line_remark,
    ADD COLUMN set_sku_id bigint unsigned NULL COMMENT '来源套装规格主键' AFTER set_item_id,
    ADD COLUMN child_sku_id bigint unsigned NULL COMMENT '本次下达子款规格主键' AFTER set_sku_id,
    ADD COLUMN pieces_per_set int unsigned NULL COMMENT '下达时每套子件数' AFTER child_sku_id,
    ADD CONSTRAINT chk_mps_suit_qty CHECK (
        (set_item_id IS NULL AND set_sku_id IS NULL AND child_sku_id IS NULL AND pieces_per_set IS NULL)
        OR (set_item_id IS NOT NULL AND set_sku_id IS NOT NULL AND child_sku_id IS NOT NULL
            AND pieces_per_set IS NOT NULL AND pieces_per_set > 0 AND MOD(quantity, pieces_per_set) = 0)
    );
