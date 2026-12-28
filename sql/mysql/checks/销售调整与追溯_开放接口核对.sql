-- 升级前及升级完成后首次授权前各执行一次，仅查询 open_endpoint。
-- 与 OpenGateway 一致，按 HTTP 方法和路径模板精确核对当前键与历史 /admin/ 键。
-- 预期 new_operations=2、authorization_keys=4、existing_grants=0。异常时停止升级并核实授权来源。
-- 已按需授权的业务库需与授权基线逐项核对，不能据此自行清理授权。
WITH new_operation AS (
    SELECT 'GET /openapi/sales/order/{id}/production' AS route
    UNION ALL SELECT 'PUT /openapi/sales/order/adjust'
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
