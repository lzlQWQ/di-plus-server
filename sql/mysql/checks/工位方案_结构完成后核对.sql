-- 仅在四表均已创建后执行。首次空结构各项应为零，启用后只核对下方异常数。
SELECT (SELECT COUNT(*) FROM workstation_equipment) AS equipment_count,
       (SELECT COUNT(*) FROM workstation_plan) AS plan_count,
       (SELECT COUNT(*) FROM workstation_line) AS line_count,
       (SELECT COUNT(*) FROM workstation_dispatch) AS link_count;

-- 仅汇总异常数，不回显人员和单号。取消后可保留历史撤行，正常派工须引用有效且已审方案。
SELECT COUNT(*) AS orphaned_or_mismatched
FROM workstation_dispatch w
LEFT JOIN dispatch_job d ON d.id=w.dispatch_id
LEFT JOIN workstation_plan p ON p.id=w.plan_id
LEFT JOIN workstation_line l ON l.id=w.line_id AND l.plan_id=p.id
LEFT JOIN workstation_plan m ON m.id=w.machine_plan_id
LEFT JOIN workstation_line n ON n.id=w.machine_line_id AND n.plan_id=m.id
LEFT JOIN mps_step s ON s.id=l.step_id AND s.order_id=p.mps_id
WHERE d.id IS NULL OR p.id IS NULL OR p.mode<>'PERSON' OR l.id IS NULL OR l.employee_id IS NULL
   OR l.employee_id<>d.employee_id OR s.id IS NULL OR d.process_id<>s.operation_id
   OR (d.status<>'CANCELLED' AND (p.status<>'APPROVED' OR l.deleted<>0))
   OR (w.machine_plan_id IS NOT NULL AND (m.id IS NULL OR n.id IS NULL OR m.mode<>'MACHINE' OR n.equipment_id IS NULL
       OR m.mps_id<>p.mps_id OR n.step_id<>l.step_id OR (d.status<>'CANCELLED' AND (m.status<>'APPROVED' OR n.deleted<>0))));
