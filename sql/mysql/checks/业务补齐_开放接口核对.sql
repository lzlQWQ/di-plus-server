-- 升级前及升级完成后首次授权前各执行一次，仅查询 open_endpoint。
-- 与 OpenGateway 一致，按 HTTP 方法和路径模板精确核对当前键与历史 /admin/ 键。
-- 预期 new_operations=50、authorization_keys=100、existing_grants=0。异常时停止升级并核实授权来源。
-- 已按需授权的业务库需与授权基线逐项核对，不能据此自行清理授权。
WITH new_operation AS (
    SELECT 'GET /openapi/order/production-order/bom/import-template' AS route
    UNION ALL SELECT 'GET /openapi/order/production-order/{id}/print'
    UNION ALL SELECT 'GET /openapi/sample/capacity/{id}/history'
    UNION ALL SELECT 'GET /openapi/sample/loan/{id}/history'
    UNION ALL SELECT 'GET /openapi/sample/order/{id}/history'
    UNION ALL SELECT 'GET /openapi/sample/progress/{id}/history'
    UNION ALL SELECT 'GET /openapi/sample/quote/{id}/history'
    UNION ALL SELECT 'GET /openapi/sample/review/{id}/evidence-export'
    UNION ALL SELECT 'GET /openapi/sample/review/{id}/history'
    UNION ALL SELECT 'GET /openapi/sample/schedule/{id}/history'
    UNION ALL SELECT 'GET /openapi/sample/wage/{id}/history'
    UNION ALL SELECT 'POST /openapi/order/accessory-requisition/purchases'
    UNION ALL SELECT 'POST /openapi/order/fabric-requisition/purchases'
    UNION ALL SELECT 'POST /openapi/order/production-order/bom/imports'
    UNION ALL SELECT 'POST /openapi/order/production-order/bom/imports/excel'
    UNION ALL SELECT 'POST /openapi/sales/order/approveStyle'
    UNION ALL SELECT 'POST /openapi/sales/order/closeLine'
    UNION ALL SELECT 'POST /openapi/sales/order/financeStyle'
    UNION ALL SELECT 'POST /openapi/sales/order/reopenLine'
    UNION ALL SELECT 'POST /openapi/sales/order/transitions/finance'
    UNION ALL SELECT 'POST /openapi/sales/order/transitions/submit'
    UNION ALL SELECT 'POST /openapi/sales/order/transitions/unfinance'
    UNION ALL SELECT 'POST /openapi/sales/order/transitions/withdraw'
    UNION ALL SELECT 'POST /openapi/sales/order/unapproveStyle'
    UNION ALL SELECT 'POST /openapi/sales/order/unfinanceStyle'
    UNION ALL SELECT 'POST /openapi/sample/capacity/transitions/revoke'
    UNION ALL SELECT 'POST /openapi/sample/loan/transitions/revoke'
    UNION ALL SELECT 'POST /openapi/sample/order/transitions/revoke'
    UNION ALL SELECT 'POST /openapi/sample/progress/transitions/revoke'
    UNION ALL SELECT 'POST /openapi/sample/quote/transitions/revoke'
    UNION ALL SELECT 'POST /openapi/sample/review/transitions/revoke'
    UNION ALL SELECT 'POST /openapi/sample/schedule/transitions/revoke'
    UNION ALL SELECT 'POST /openapi/sample/wage/transitions/revoke'
    UNION ALL SELECT 'POST /openapi/supply/AccessoryQuality/inspection-approvals'
    UNION ALL SELECT 'POST /openapi/supply/FabricQuality/inspection-approvals'
    UNION ALL SELECT 'POST /openapi/supply/Hold/batches'
    UNION ALL SELECT 'POST /openapi/supply/Hold/reservation-transitions/approve'
    UNION ALL SELECT 'POST /openapi/supply/Hold/reservation-transitions/reverse'
    UNION ALL SELECT 'POST /openapi/supply/Hold/reservation-transitions/void'
    UNION ALL SELECT 'POST /openapi/supply/Transit/batches'
    UNION ALL SELECT 'POST /openapi/supply/Transit/reservation-transitions/approve'
    UNION ALL SELECT 'POST /openapi/supply/Transit/reservation-transitions/reverse'
    UNION ALL SELECT 'POST /openapi/supply/Transit/reservation-transitions/void'
    UNION ALL SELECT 'PUT /openapi/order/material-plan/confirm'
    UNION ALL SELECT 'PUT /openapi/order/material-plan/unconfirm'
    UNION ALL SELECT 'PUT /openapi/order/task/batch/completions'
    UNION ALL SELECT 'PUT /openapi/order/task/batch/receipts'
    UNION ALL SELECT 'PUT /openapi/order/task/batch/reminders'
    UNION ALL SELECT 'PUT /openapi/product/item/material/confirm'
    UNION ALL SELECT 'PUT /openapi/product/item/material/unconfirm'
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
