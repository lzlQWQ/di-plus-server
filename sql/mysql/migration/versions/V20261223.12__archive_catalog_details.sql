-- 原档案扩展，旧行保留空值。用途为空时颜色仍可用于成衣。无角色或个人授权。
ALTER TABLE product_category
    ADD COLUMN name_en_abbr VARCHAR(50) NULL COMMENT '英文简称',
    ADD COLUMN industry_code VARCHAR(20) NULL COMMENT '行业编码',
    ADD COLUMN standard VARCHAR(50) NULL COMMENT '执行标准',
    ADD COLUMN customized TINYINT(1) UNSIGNED NULL COMMENT '是否定制';

ALTER TABLE product_color_category
    ADD COLUMN category_type TINYINT UNSIGNED NULL COMMENT '分类用途 0 通用、1 成衣、2 物料';

ALTER TABLE product_size_group
    ADD COLUMN group_type TINYINT UNSIGNED NULL COMMENT '尺码组类型 1 通用、2 女装、3 男装、4 童装、5 其他';

ALTER TABLE product_size
    ADD COLUMN customer_code VARCHAR(50) NULL COMMENT '客户编码',
    ADD COLUMN customer_product_name VARCHAR(100) NULL COMMENT '客户产品名称';

ALTER TABLE product_brand
    ADD COLUMN sort_order INT UNSIGNED NULL COMMENT '排序号';

ALTER TABLE material_category
    ADD COLUMN name_en VARCHAR(500) NULL COMMENT '英文名',
    ADD COLUMN name_tw VARCHAR(500) NULL COMMENT '繁体中文名',
    ADD COLUMN name_vi VARCHAR(500) NULL COMMENT '越南语名',
    ADD COLUMN name_ja VARCHAR(500) NULL COMMENT '日文名',
    ADD COLUMN qualified_line INT UNSIGNED NULL COMMENT '分类合格线',
    ADD COLUMN weave_type TINYINT UNSIGNED NULL COMMENT '织法类型 1 针织、2 梭织',
    ADD COLUMN inspection_minutes INT UNSIGNED NULL COMMENT '检验时间（分钟）',
    ADD COLUMN ready_materials TINYINT(1) UNSIGNED NULL COMMENT '需要备料',
    ADD COLUMN seasonal TINYINT(1) UNSIGNED NULL COMMENT '按季度管理',
    ADD COLUMN fancy_shape TINYINT(1) UNSIGNED NULL COMMENT '异型钻',
    ADD COLUMN size_rule_type TINYINT UNSIGNED NULL COMMENT '分码规则 0 无、1 拉链、2 垫肩、3 抽绳';
