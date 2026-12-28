-- 升级前停写并在同一时点备份三张表，任一步失败按该备份点整体恢复，不直接重跑。
-- 历史单据保持 NULL，审批按未勾选、未结案处理。按主键定位来源，不按采购单反查全表。
ALTER TABLE trade_order
    ADD COLUMN auto_close_oddments tinyint unsigned NULL COMMENT '审核时结案采购余料' AFTER request_type;
-- auto_close_oddments 为 1 表示勾选，0 表示未勾选，NULL 表示历史单据或未设置。

ALTER TABLE trade_order_line
    ADD COLUMN closed_by_purchase_id bigint unsigned NULL COMMENT '自动结案申购余料的采购单' AFTER requisition_line_id;

ALTER TABLE trade_order_bom
    ADD COLUMN closed_by_purchase_id bigint unsigned NULL COMMENT '自动结案用料余量的采购单' AFTER price;
