-- 仅为逐接口授权增加可空字段。已有应用沿用账号与代办权限，不批量授予字段。
-- 启用字段限制前必须停用旧版网关和授权管理服务，回退前先停用存在字段限制的应用。
-- 同名列已存在但类型、可空性或默认值异常时，重复加列报错并中止，避免误用旧结构。
SET @open_endpoint_fields_ddl = IF(
    EXISTS (
        SELECT 1 FROM information_schema.columns
        WHERE table_schema = DATABASE() AND table_name = 'open_endpoint' AND column_name = 'field_rules'
          AND data_type = 'json' AND is_nullable = 'YES' AND column_default IS NULL
    ),
    'SELECT 1',
    'ALTER TABLE open_endpoint ADD COLUMN field_rules JSON NULL COMMENT ''接口按资源限制查看和修改的字段'' AFTER route'
);
PREPARE open_endpoint_fields_stmt FROM @open_endpoint_fields_ddl;
EXECUTE open_endpoint_fields_stmt;
DEALLOCATE PREPARE open_endpoint_fields_stmt;
