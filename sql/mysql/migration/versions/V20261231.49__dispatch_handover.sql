-- .48 完成后停写派工、班组、员工、仓库和库位。仅执行一次。所有历史派工保持原样。
-- 一张派工在一轮有效交接中最多一条可选关联。只记录真实交接归属，不变动库存。
CREATE TABLE dispatch_handover (
    dispatch_id bigint(20) unsigned NOT NULL COMMENT '派工主键',
    send_team_id bigint(20) unsigned DEFAULT NULL COMMENT '送出班组',
    receive_team_id bigint(20) unsigned DEFAULT NULL COMMENT '接收班组',
    warehouse_id bigint(20) unsigned DEFAULT NULL COMMENT '交接仓库',
    location_id bigint(20) unsigned DEFAULT NULL COMMENT '交接库位',
    create_by bigint(20) NOT NULL DEFAULT 0 COMMENT '创建人',
    create_time datetime NOT NULL COMMENT '创建时间',
    update_by bigint(20) NOT NULL DEFAULT 0 COMMENT '更新人',
    update_time datetime DEFAULT NULL COMMENT '更新时间',
    PRIMARY KEY (dispatch_id),
    KEY ix_dh_warehouse (warehouse_id),
    KEY ix_dh_location (location_id),
    CONSTRAINT ck_dh_record CHECK (send_team_id IS NOT NULL OR receive_team_id IS NOT NULL OR warehouse_id IS NOT NULL),
    CONSTRAINT ck_dh_location CHECK (location_id IS NULL OR warehouse_id IS NOT NULL)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_as_cs COMMENT='工序派工与交接 · 本轮交接班组与仓位';
