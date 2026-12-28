-- 适用于已有 V20261228.22 和 V20261228.28 的库，需停写备份。
-- 仅扩展原技术资料分组，不改动已有尺寸 JSON；箱规独立字段由 .38 补充。
-- 两段 DDL 各自提交。中断核对 SHOW CREATE TABLE，勿重复执行已生效语句，恢复使用同一时点的整库备份。
ALTER TABLE `product_item_tech_line`
    DROP CHECK chk_tech_line_group,
    ADD COLUMN `measure_unit` varchar(2) DEFAULT NULL COMMENT '尺寸单位' AFTER `picture`,
    ADD COLUMN `measure_value` decimal(12,4) unsigned DEFAULT NULL COMMENT '实测尺寸' AFTER `measure_unit`,
    ADD COLUMN `positive_error` decimal(12,4) unsigned DEFAULT NULL COMMENT '正公差' AFTER `measure_value`,
    ADD COLUMN `negative_error` decimal(12,4) unsigned DEFAULT NULL COMMENT '负公差' AFTER `positive_error`,
    ADD COLUMN `wash_value` decimal(12,4) unsigned DEFAULT NULL COMMENT '洗后尺寸' AFTER `negative_error`,
    ADD COLUMN `original_value` decimal(12,4) unsigned DEFAULT NULL COMMENT '原始尺寸' AFTER `wash_value`,
    ADD COLUMN `customer_value` decimal(12,4) unsigned DEFAULT NULL COMMENT '客户尺寸' AFTER `original_value`,
    ADD COLUMN `step_before` decimal(12,4) DEFAULT NULL COMMENT '前档差，负值表示逆向放码' AFTER `customer_value`,
    ADD COLUMN `step_after` decimal(12,4) DEFAULT NULL COMMENT '后档差，负值表示逆向放码' AFTER `step_before`,
    ADD COLUMN `step_override` decimal(12,4) DEFAULT NULL COMMENT '逐码档差，负值表示逆向放码' AFTER `step_after`,
    ADD COLUMN `person_name` varchar(80) DEFAULT NULL COMMENT '量体姓名' AFTER `step_override`,
    ADD COLUMN `person_code` varchar(80) DEFAULT NULL COMMENT '工号' AFTER `person_name`,
    ADD COLUMN `department_name` varchar(100) DEFAULT NULL COMMENT '部门' AFTER `person_code`,
    ADD COLUMN `fill_area` decimal(12,4) unsigned DEFAULT NULL COMMENT '充绒面积' AFTER `department_name`,
    ADD COLUMN `fill_rate` decimal(12,4) unsigned DEFAULT NULL COMMENT '每单位面积充绒克数' AFTER `fill_area`,
    ADD CONSTRAINT chk_tech_line_group_v37 CHECK (group_code IN ('consumption','pack','wash','fee','grade','fitting','fill','box')),
    ADD CONSTRAINT chk_tech_measure_v37 CHECK (
        (group_code NOT IN ('grade','fitting') OR (
            measure_unit IS NOT NULL AND measure_unit IN ('cm','in') AND measure_value IS NOT NULL AND measure_value > 0))
        AND (group_code NOT IN ('grade','fill') OR style_size IS NOT NULL)
        AND (group_code <> 'fill' OR (fill_area IS NOT NULL AND fill_rate IS NOT NULL))
        AND (group_code <> 'fitting' OR person_name IS NOT NULL)
    );
-- measure_unit：cm 厘米，in 英寸。档差可为负，实际尺寸始终为正。
-- group_code 新增 grade 尺寸推码，fitting 定制量体，fill 充绒，box 箱规。

ALTER TABLE `product_item_tech_version`
    DROP CHECK chk_tech_version_group,
    DROP CHECK chk_tech_review_state,
    ADD CONSTRAINT chk_tech_version_group_v37 CHECK (group_code IN ('consumption','pack','wash','fee','grade','fitting','fill','box')),
    ADD CONSTRAINT chk_tech_review_state_v37 CHECK (
        (approved_flag = 0 AND approver_id IS NULL AND approve_time IS NULL)
        OR (approved_flag = 1 AND group_code IN ('pack','fee','grade','fill','box') AND approver_id IS NOT NULL AND approve_time IS NOT NULL)
    );
-- group_code 与明细相同。定制量体未开放审核。未新增角色授权或历史关系。
