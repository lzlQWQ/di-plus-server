-- 品质管理。执行前停写备份并核实无同名表，失败时停止并核对已落结构，恢复备份后再升级。
-- 仅新增质检任务，不改派工或工资，不回填历史。单号、未作废派工及项目用料行唯一，部门和本人范围分别建索引。
CREATE TABLE quality_workshop (
    id bigint(20) unsigned NOT NULL COMMENT '主键',
    number varchar(32) NOT NULL COMMENT '质检单号',
    department_id bigint(20) unsigned NOT NULL COMMENT '建档部门',
    status varchar(16) NOT NULL COMMENT '状态',
    dispatch_id bigint(20) unsigned DEFAULT NULL COMMENT '派工单',
    dispatch_no varchar(384) DEFAULT NULL COMMENT '派工单号',
    mps_id bigint(20) unsigned DEFAULT NULL COMMENT '制单',
    mps_no varchar(384) DEFAULT NULL COMMENT '制单号',
    project_id bigint(20) unsigned DEFAULT NULL COMMENT '中标项目',
    project_line_id bigint(20) unsigned DEFAULT NULL COMMENT '中标项目用料行',
    project_number varchar(32) DEFAULT NULL COMMENT '项目单号',
    material_name varchar(512) DEFAULT NULL COMMENT '报价用料',
    item_code varchar(255) DEFAULT NULL COMMENT '款号',
    color varchar(255) DEFAULT NULL COMMENT '颜色',
    size_name varchar(255) DEFAULT NULL COMMENT '尺码',
    process_name varchar(384) DEFAULT NULL COMMENT '工序',
    inspector_id bigint(20) unsigned NOT NULL COMMENT '委派人员',
    inspection_qty decimal(24,8) unsigned NOT NULL COMMENT '实检件数',
    bad_qty decimal(24,8) unsigned DEFAULT NULL COMMENT '不良件数',
    accepted_qty decimal(24,8) unsigned DEFAULT NULL COMMENT '合格计件',
    defect varchar(500) DEFAULT NULL COMMENT '缺陷说明',
    remark varchar(500) DEFAULT NULL COMMENT '任务备注',
    task_images varchar(200) DEFAULT NULL COMMENT '任务图片文件主键',
    confirm_images varchar(200) DEFAULT NULL COMMENT '确认图片文件主键',
    result_images varchar(200) DEFAULT NULL COMMENT '结果图片文件主键',
    repaired_qty decimal(24,8) unsigned NOT NULL DEFAULT 0 COMMENT '已完成返修件数',
    active_dispatch bigint(20) unsigned GENERATED ALWAYS AS (IF(deleted = 0 AND status <> 'VOID', dispatch_id, NULL)) STORED COMMENT '有效任务占用派工',
    active_project_line bigint(20) unsigned GENERATED ALWAYS AS (IF(deleted = 0 AND status <> 'VOID', project_line_id, NULL)) STORED COMMENT '有效任务占用项目用料行',
    version int unsigned NOT NULL DEFAULT 0 COMMENT '乐观锁版本',
    deleted tinyint unsigned NOT NULL DEFAULT 0 COMMENT '逻辑删除',
    create_by bigint(20) NOT NULL DEFAULT 0 COMMENT '创建人',
    create_time datetime NOT NULL COMMENT '创建时间',
    update_by bigint(20) NOT NULL DEFAULT 0 COMMENT '更新人',
    update_time datetime DEFAULT NULL COMMENT '更新时间',

    PRIMARY KEY (id),
    UNIQUE KEY uk_workshop_number (number),
    UNIQUE KEY uk_workshop_dispatch (active_dispatch),
    UNIQUE KEY uk_workshop_project_line (active_project_line),
    KEY idx_workshop_department (department_id,deleted,create_time),
    KEY idx_workshop_owner (create_by,deleted,create_time),
    CONSTRAINT chk_workshop_source CHECK (
        (dispatch_id IS NOT NULL AND dispatch_no IS NOT NULL AND mps_id IS NOT NULL AND mps_no IS NOT NULL
         AND process_name IS NOT NULL AND project_id IS NULL AND project_line_id IS NULL AND project_number IS NULL AND material_name IS NULL)
        OR (dispatch_id IS NULL AND dispatch_no IS NULL AND mps_id IS NULL AND mps_no IS NULL AND process_name IS NULL
         AND project_id IS NOT NULL AND project_line_id IS NOT NULL AND project_number IS NOT NULL AND material_name IS NOT NULL AND repaired_qty = 0)),
    CONSTRAINT chk_workshop_quantity CHECK (inspection_qty > 0 AND (repaired_qty = 0 OR (status = 'RESULT' AND repaired_qty = bad_qty)) AND
        ((status IN ('DRAFT','ASSIGNED','VOID') AND bad_qty IS NULL AND accepted_qty IS NULL) OR
         (status IN ('CONFIRMED','RESULT') AND bad_qty IS NOT NULL AND accepted_qty IS NOT NULL AND
          bad_qty + accepted_qty = inspection_qty AND (bad_qty = 0 OR CHAR_LENGTH(TRIM(COALESCE(defect,''))) > 0))))
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_as_cs COMMENT='品质管理·车间质检任务与结果';
-- status DRAFT 草稿，ASSIGNED 已委派，CONFIRMED 已确认，RESULT 已出结果，VOID 作废。deleted 0 正常，1 已删除。
