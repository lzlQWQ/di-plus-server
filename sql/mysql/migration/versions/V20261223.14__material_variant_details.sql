-- 面辅料独占详情。原档不自动指定默认行，不从基础单价猜测规格单价。
ALTER TABLE material_item_spec
    ADD COLUMN default_spec TINYINT(1) UNSIGNED NULL COMMENT '默认规格',
    ADD COLUMN spec_price DECIMAL(11,4) UNSIGNED NULL COMMENT '规格单价',
    ADD COLUMN spec_weight DECIMAL(10,4) UNSIGNED NULL COMMENT '规格克重',
    ADD COLUMN spec_length VARCHAR(50) NULL COMMENT '长',
    ADD COLUMN spec_width VARCHAR(50) NULL COMMENT '宽',
    ADD COLUMN spec_height VARCHAR(50) NULL COMMENT '高',
    ADD COLUMN spec_diameter VARCHAR(50) NULL COMMENT '直径',
    ADD COLUMN spec_thickness VARCHAR(50) NULL COMMENT '厚度',
    ADD COLUMN inner_diameter VARCHAR(50) NULL COMMENT '内径',
    ADD COLUMN hole_diameter VARCHAR(50) NULL COMMENT '孔径',
    ADD COLUMN webbing_hole VARCHAR(50) NULL COMMENT '织带孔',
    ADD COLUMN spec_name_ja VARCHAR(500) NULL COMMENT '规格日文名';

ALTER TABLE material_item_unit
    ADD COLUMN default_unit TINYINT(1) UNSIGNED NULL COMMENT '默认辅助单位',
    ADD COLUMN cloth_weight DECIMAL(12,6) UNSIGNED NULL COMMENT '整布重量',
    ADD COLUMN space_diff DECIMAL(12,6) UNSIGNED NULL COMMENT '空差',
    ADD COLUMN paper_pot DECIMAL(12,6) UNSIGNED NULL COMMENT '纸筒';
