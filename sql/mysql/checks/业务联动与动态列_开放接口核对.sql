-- 升级前及升级完成后首次授权前各执行一次，仅查询 open_endpoint。
-- 与 OpenGateway 一致，按 HTTP 方法和路径模板精确核对当前键与历史 /admin/ 键。
-- 预期 new_operations=33、authorization_keys=66、existing_grants=0。异常时停止升级并核实授权来源。
-- 已按需授权的业务库需与授权基线逐项核对，不能据此自行清理授权。
WITH new_operation AS (
    SELECT 'GET /openapi/cooperation/accessoryin/{id}/approval-plan' AS route
    UNION ALL SELECT 'GET /openapi/cooperation/fabricin/{id}/approval-plan'
    UNION ALL SELECT 'GET /openapi/cooperation/material/{id}/approval-plan'
    UNION ALL SELECT 'GET /openapi/mps/order/suit/candidates'
    UNION ALL SELECT 'GET /openapi/partner/factory/{id}/row-fields/export'
    UNION ALL SELECT 'GET /openapi/partner/supplier/{id}/row-fields/export'
    UNION ALL SELECT 'GET /openapi/sales/order/{id}/row-fields/export'
    UNION ALL SELECT 'GET /openapi/sample/capacity/{id}/row-fields/export'
    UNION ALL SELECT 'GET /openapi/sample/loan/{id}/row-fields/export'
    UNION ALL SELECT 'GET /openapi/sample/order/{id}/row-fields/export'
    UNION ALL SELECT 'GET /openapi/sample/progress/{id}/row-fields/export'
    UNION ALL SELECT 'GET /openapi/sample/quote/{id}/row-fields/export'
    UNION ALL SELECT 'GET /openapi/sample/review/{id}/row-fields/export'
    UNION ALL SELECT 'GET /openapi/sample/schedule/{id}/row-fields/export'
    UNION ALL SELECT 'GET /openapi/sample/wage/{id}/row-fields/export'
    UNION ALL SELECT 'POST /openapi/mps/order/suit'
    UNION ALL SELECT 'POST /openapi/mps/order/transitions/close'
    UNION ALL SELECT 'POST /openapi/mps/order/transitions/reopen'
    UNION ALL SELECT 'POST /openapi/notice/accessory/transitions/autoAllot'
    UNION ALL SELECT 'POST /openapi/notice/fabric/transitions/autoAllot'
    UNION ALL SELECT 'POST /openapi/partner/factory/{id}/row-fields/import'
    UNION ALL SELECT 'POST /openapi/partner/supplier/{id}/row-fields/import'
    UNION ALL SELECT 'POST /openapi/sales/order/{id}/row-fields/import'
    UNION ALL SELECT 'POST /openapi/sample/capacity/{id}/row-fields/import'
    UNION ALL SELECT 'POST /openapi/sample/loan/{id}/row-fields/import'
    UNION ALL SELECT 'POST /openapi/sample/order/{id}/row-fields/import'
    UNION ALL SELECT 'POST /openapi/sample/progress/{id}/row-fields/import'
    UNION ALL SELECT 'POST /openapi/sample/quote/{id}/row-fields/import'
    UNION ALL SELECT 'POST /openapi/sample/review/{id}/row-fields/import'
    UNION ALL SELECT 'POST /openapi/sample/schedule/{id}/row-fields/import'
    UNION ALL SELECT 'POST /openapi/sample/wage/{id}/row-fields/import'
    UNION ALL SELECT 'PUT /openapi/order/material-plan/approve'
    UNION ALL SELECT 'PUT /openapi/order/material-plan/unapprove'
),
grant_key AS (
    SELECT CONVERT(route USING ascii) COLLATE ascii_bin AS route
    FROM new_operation
    UNION ALL
    SELECT CONVERT(REPLACE(route, ' /openapi/', ' /admin/') USING ascii) COLLATE ascii_bin
    FROM new_operation
)
SELECT (SELECT COUNT(DISTINCT route) FROM new_operation) AS new_operations,
       COUNT(DISTINCT k.route) AS authorization_keys,
       COUNT(e.app_id) AS existing_grants
FROM grant_key k
LEFT JOIN open_endpoint e ON e.route=k.route;
