-- 两条已成功执行的 .11 历史在此合流。仅补缺失结构，异常结构阻断升级。
DELIMITER $$
CREATE PROCEDURE di_plus_reconcile_supplier_20261223_16()
BEGIN
    DECLARE has_column INT;
    DECLARE index_columns TEXT;
    SELECT COUNT(*) INTO has_column FROM information_schema.columns
    WHERE table_schema = DATABASE() AND table_name = 'material_item' AND column_name = 'supplier_id';
    SELECT GROUP_CONCAT(column_name ORDER BY seq_in_index) INTO index_columns
    FROM information_schema.statistics
    WHERE table_schema = DATABASE() AND table_name = 'material_item' AND index_name = 'idx_material_supplier';

    IF has_column = 0 AND index_columns IS NULL THEN
        ALTER TABLE material_item
            ADD COLUMN supplier_id BIGINT UNSIGNED NULL COMMENT '关联供应商，空表示手填' AFTER process_unit_id,
            ADD INDEX idx_material_supplier (supplier_id, deleted);
    ELSEIF NOT EXISTS (
        SELECT 1 FROM information_schema.columns WHERE table_schema = DATABASE()
          AND table_name = 'material_item' AND column_name = 'supplier_id'
          AND data_type = 'bigint' AND column_type LIKE '%unsigned' AND is_nullable = 'YES'
    ) OR COALESCE(index_columns, '') <> 'supplier_id,deleted' OR EXISTS (
        SELECT 1 FROM information_schema.statistics WHERE table_schema = DATABASE()
          AND table_name = 'material_item' AND index_name = 'idx_material_supplier' AND non_unique = 0
    ) THEN
        SIGNAL SQLSTATE '45000' SET MESSAGE_TEXT = 'Check material_item.supplier_id and idx_material_supplier before migration';
    END IF;
END$$
DELIMITER ;
CALL di_plus_reconcile_supplier_20261223_16();
DROP PROCEDURE di_plus_reconcile_supplier_20261223_16;

UPDATE menu SET visible_flag = 0, disabled_flag = 1, deleted = 1, update_time = CURRENT_TIMESTAMP
WHERE (api_perms = 'partner:supplier:rows' OR web_perms = 'partner:supplier:rows')
  AND (visible_flag <> 0 OR disabled_flag <> 1 OR deleted <> 1);
