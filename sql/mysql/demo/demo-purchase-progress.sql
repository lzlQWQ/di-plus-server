-- V20261228.46 采购进度样本。先安装 demo.sql 的仓储样本，再在已备份、停写的开发库或隔离库执行。
-- 仅给原始演示采购行各写一条未复核备注，保留现有人工操作。缺少来源、已有记录或编号冲突的行跳过。
-- 不模拟复核，不改收货、检验、库存、权限。执行后查看 checks/采购进度_升级核对.sql。
SET NAMES utf8mb4;
INSERT INTO purchase_progress_event
    (id,purchase_id,order_id,revision,`action`,reviewed,remark1,remark2,remark3,remark4,remark5,create_by,create_time)
SELECT d.event_id,l.id,h.id,1,'NOTE',0,d.reason_text,d.follow_up,d.delivery_note,d.inspection_note,
       'DEMO · 采购进度跟进',h.create_by,CURRENT_TIMESTAMP
FROM (VALUES
    ROW(862812460000001,860724000003301,860724000003311,'DEMO-FC-WMS','FABRIC_PURCHASE',860723000000220,100,
        '首批到货，余料待染整','催供应商确认余料色差','余料分批送达','重点检查布边和色差'),
    ROW(862812460000002,860724000003302,860724000003312,'DEMO-AC-WMS','ACCESSORY_PURCHASE',860723000000222,1000,
        '纽扣分批发运','跟进第二批物流','以供应商回单为准','抽查孔距')
) AS d(event_id,order_id,line_id,bill,order_kind,material_id,ordered_qty,reason_text,follow_up,delivery_note,inspection_note)
JOIN trade_order h ON h.id=d.order_id AND h.order_no=d.bill COLLATE utf8mb4_0900_as_cs
    AND h.kind=d.order_kind COLLATE utf8mb4_0900_as_cs AND h.deleted=0 AND h.status='APPROVED'
    AND h.create_by=860723000000031 AND h.department_id=860723000000012 AND h.party_id=860723000000613
JOIN trade_order_line l ON l.id=d.line_id AND l.order_id=h.id AND l.deleted=0 AND l.create_by=h.create_by
    AND l.item_id=d.material_id AND l.quantity=d.ordered_qty
JOIN `user` u ON u.id=h.create_by AND u.username='demo.archive.2' AND u.deleted=0 AND u.disabled_flag=1 AND u.administrator_flag=0
JOIN config c ON c.id=860724000003999 AND c.config_key='demo.execution.1224' AND c.deleted=0
LEFT JOIN purchase_progress_event prior_row ON prior_row.purchase_id=l.id
LEFT JOIN purchase_progress_event occupied ON occupied.id=d.event_id
WHERE CAST(DATABASE() AS BINARY) IN ('di_plus','di_plus_p0qa') AND prior_row.id IS NULL AND occupied.id IS NULL;
SELECT ROW_COUNT() AS inserted_progress_notes;
