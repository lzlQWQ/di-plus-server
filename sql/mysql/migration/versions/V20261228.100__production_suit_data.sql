-- 生产订单的套装组成、规格对照和用料子款归属。依赖 .87、.98。停写备份 trade_order 和 trade_order_bom。
-- 同一连接遇错停止。存量授权检查必须无结果，出现同名角色或个人字段授权时标量查询返回多行并中止。
-- 无历史回填，不授予权限。旧订单首次拆单时冻结有效对照；DDL 失败后停写、恢复备份并核对版本。
-- 验收执行 checks/生产订单套装_核对.sql，确认两列允许空值、旧单可查，新增授权保持为空。
SET @production_suit_permission_check = (
    SELECT 1
    UNION ALL
    SELECT 0 WHERE EXISTS (
        SELECT 'role' AS source_type, resource_code, field_code
        FROM role_field_permission
        WHERE deleted=0 AND resource_code IN ('productionOrderBom', 'productionOrderBomCreate') AND field_code='childItemId'
        UNION ALL
        SELECT 'user', resource_code, field_code
        FROM user_direct_permission
        WHERE deleted=0 AND resource_code IN ('productionOrderBom', 'productionOrderBomCreate') AND field_code='childItemId'
    )
);
ALTER TABLE trade_order
    ADD COLUMN suit_data JSON NULL COMMENT '订单套装组成及规格对照' AFTER total_qty;
ALTER TABLE trade_order_bom
    ADD COLUMN child_item_id bigint unsigned NULL COMMENT '用料所属套装子款' AFTER item_id;
