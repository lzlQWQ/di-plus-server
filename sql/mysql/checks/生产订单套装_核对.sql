-- 迁移前后均可只读运行。上线前两类授权均应无记录，禁止同名旧授权隐式生效。
SELECT 'role' AS source_type, resource_code, field_code
FROM role_field_permission
WHERE deleted=0 AND resource_code IN ('productionOrderBom', 'productionOrderBomCreate') AND field_code='childItemId'
UNION ALL
SELECT 'user', resource_code, field_code
FROM user_direct_permission
WHERE deleted=0 AND resource_code IN ('productionOrderBom', 'productionOrderBomCreate') AND field_code='childItemId';
-- 升级前无行，升级后应返回两行，分别为可空的 json 及 bigint unsigned。
SELECT table_name, column_name, column_type, is_nullable
FROM information_schema.columns
WHERE table_schema=DATABASE()
  AND ((table_name='trade_order' AND column_name='suit_data')
      OR (table_name='trade_order_bom' AND column_name='child_item_id'));
