-- DI Plus 开发演示数据 | MySQL 8.4 | 基础样本最低 20261223.07，完整样本请升级到 20261224.22 并完成仓库统一升级，覆盖清单与复核见 demo.md、demo-check.sql
-- 在目标开发库选中整份脚本执行（客户端需支持 DELIMITER）。不自动执行。已存在的样本仅纠正未经编辑、未被使用的旧版克重示例。
-- 使用专用 ID 段 860723000000001 至 860723000009999、860724000001001 至 860724000002499、860724000003000 至 860724000003999。冲突回滚。演示人员全部停用、无登录凭据及业务授权。
-- 审计示例均明确标为 DEMO。缓存、心跳、安全策略、菜单和任务运行状态由系统维护。
-- 本地文件模式随服务包提供 /private/common/di-plus-demo 样本，真实上传、下载仍走统一文件管理。
SET NAMES utf8mb4;
DELIMITER $$
CREATE PROCEDURE di_plus_seed_20261223_07()
seed: BEGIN
    DECLARE EXIT HANDLER FOR SQLEXCEPTION
    BEGIN
        ROLLBACK;
        RESIGNAL;
    END;
    START TRANSACTION;
    IF EXISTS (SELECT 1 FROM config WHERE id=860723000000001 AND config_key='demo.archive.v7') THEN
        COMMIT;
        SELECT '演示数据已经导入，本次未改动' AS result;
        LEAVE seed;
    END IF;
    SET @demo_m=(SELECT id FROM dict_data WHERE data_value='米' AND dict_id=(SELECT id FROM dict WHERE dict_code='product_unit' AND deleted=0) AND deleted=0);
    SET @demo_roll=(SELECT d.id FROM dict_data d JOIN dict t ON t.id=d.dict_id WHERE t.dict_code='product_unit' AND t.deleted=0 AND d.deleted=0 AND d.disabled_flag=0 AND d.data_value='卷');
    SET @demo_unit=(SELECT d.id FROM dict_data d JOIN dict t ON t.id=d.dict_id WHERE t.dict_code='product_unit' AND t.deleted=0 AND d.deleted=0 AND d.disabled_flag=0 AND d.data_value='件');
    SET @demo_kg=(SELECT d.id FROM dict_data d JOIN dict t ON t.id=d.dict_id WHERE t.dict_code='product_unit' AND t.deleted=0 AND d.deleted=0 AND d.disabled_flag=0 AND d.data_value='公斤');
    SET @demo_piece=(SELECT d.id FROM dict_data d JOIN dict t ON t.id=d.dict_id WHERE t.dict_code='product_unit' AND t.deleted=0 AND d.deleted=0 AND d.disabled_flag=0 AND d.data_value='粒');
    SET @demo_set=(SELECT d.id FROM dict_data d JOIN dict t ON t.id=d.dict_id WHERE t.dict_code='product_unit' AND t.deleted=0 AND d.deleted=0 AND d.disabled_flag=0 AND d.data_value='套');
    SET @demo_pack=(SELECT d.id FROM dict_data d JOIN dict t ON t.id=d.dict_id WHERE t.dict_code='product_unit' AND t.deleted=0 AND d.deleted=0 AND d.disabled_flag=0 AND d.data_value='包');
    SET @demo_bag=(SELECT d.id FROM dict_data d JOIN dict t ON t.id=d.dict_id WHERE t.dict_code='product_unit' AND t.deleted=0 AND d.deleted=0 AND d.disabled_flag=0 AND d.data_value='个');
    SET @demo_f=(SELECT d.id FROM dict_data d JOIN dict t ON t.id=d.dict_id WHERE t.dict_code='material_kind' AND t.deleted=0 AND d.deleted=0 AND d.disabled_flag=0 AND d.data_value='面料');
    SET @demo_a=(SELECT d.id FROM dict_data d JOIN dict t ON t.id=d.dict_id WHERE t.dict_code='material_kind' AND t.deleted=0 AND d.deleted=0 AND d.disabled_flag=0 AND d.data_value='车缝辅料');
    SET @demo_b=(SELECT d.id FROM dict_data d JOIN dict t ON t.id=d.dict_id WHERE t.dict_code='material_kind' AND t.deleted=0 AND d.deleted=0 AND d.disabled_flag=0 AND d.data_value='包装辅料');
    SET @demo_year=(SELECT d.id FROM dict_data d JOIN dict t ON t.id=d.dict_id WHERE t.dict_code='material_year' AND t.deleted=0 AND d.deleted=0 AND d.disabled_flag=0 AND d.data_value='2026');
    SET @demo_season=(SELECT d.id FROM dict_data d JOIN dict t ON t.id=d.dict_id WHERE t.dict_code='product_season' AND t.deleted=0 AND d.deleted=0 AND d.disabled_flag=0 AND d.data_value='秋季');
    IF @demo_season IS NULL THEN
        SET @demo_season=(SELECT MIN(d.id) FROM dict_data d JOIN dict t ON t.id=d.dict_id WHERE t.dict_code='product_season' AND d.deleted=0 AND t.deleted=0 AND d.disabled_flag=0);
    END IF;
    IF @demo_year IS NULL OR @demo_season IS NULL OR @demo_m IS NULL OR @demo_unit IS NULL THEN
        SIGNAL SQLSTATE '45000' SET MESSAGE_TEXT='缺少基础年份、季节或计量单位，请核对字典';
    END IF;

    -- 演示组织。独立部门、岗位、用户组和不带权限的角色
    INSERT INTO `department` (id, department_name, parent_id, sort, create_by, create_time) VALUES
        (860723000000010, 'DEMO · 示例事业部', 0, 900, 860723000000030, CURRENT_TIMESTAMP),
        (860723000000011, 'DEMO · 商品开发部', 860723000000010, 901, 860723000000030, CURRENT_TIMESTAMP),
        (860723000000012, 'DEMO · 采购部', 860723000000010, 902, 860723000000030, CURRENT_TIMESTAMP);
    INSERT INTO `position` (id, position_name, position_level, create_by, create_time) VALUES
        (860723000000020, 'DEMO · 设计师', 'P2', 860723000000030, CURRENT_TIMESTAMP),
        (860723000000021, 'DEMO · 跟单员', 'P1', 860723000000030, CURRENT_TIMESTAMP);
    INSERT INTO `user` (id, user_uid, department_id, username, password, real_name, position_id, disabled_flag, administrator_flag, remark, create_by, create_time) VALUES
        (860723000000030, UUID(), 860723000000011, 'demo.archive.1', SHA2(UUID(),256), 'DEMO设计员', 860723000000020, 1, 0, '演示账号，禁止登录', 860723000000030, CURRENT_TIMESTAMP),
        (860723000000031, UUID(), 860723000000012, 'demo.archive.2', SHA2(UUID(),256), 'DEMO采购员', 860723000000021, 1, 0, '演示账号，禁止登录', 860723000000030, CURRENT_TIMESTAMP);
    INSERT INTO `role` (id, role_name, role_code, remark, create_by, create_time) VALUES
        (860723000000034, 'DEMO · 样衣查看员', 'DEMO_SAMPLE', '未授予任何菜单或业务数据权限', 860723000000030, CURRENT_TIMESTAMP);
    INSERT INTO `user_group` (id, group_name, remark, sort_order, status, create_by, create_time) VALUES
        (860723000000035, 'DEMO · 秋季开发组', '示例人员均停用', 900, 1, 860723000000030, CURRENT_TIMESTAMP);
    INSERT INTO `user_group_member` (id, user_group_id, user_id, create_by, create_time) VALUES
        (860723000000036, 860723000000035, 860723000000030, 860723000000030, CURRENT_TIMESTAMP),
        (860723000000037, 860723000000035, 860723000000031, 860723000000030, CURRENT_TIMESTAMP);

    -- 通用字典、品牌、分类、款式、颜色与尺码
    SET @demo_dict=(SELECT id FROM dict WHERE dict_code='product_series' AND deleted=0);
    INSERT INTO `dict_data` (id, dict_id, data_value, data_label, sort_order, create_by, create_time) VALUES
        (860723000000050, @demo_dict, 'DEMO-1', 'DEMO · 秋日工装', 800, 860723000000030, CURRENT_TIMESTAMP);
    SET @demo_dict=(SELECT id FROM dict WHERE dict_code='product_theme' AND deleted=0);
    INSERT INTO `dict_data` (id, dict_id, data_value, data_label, sort_order, create_by, create_time) VALUES
        (860723000000051, @demo_dict, 'DEMO-2', 'DEMO · 城市漫步', 800, 860723000000030, CURRENT_TIMESTAMP);
    SET @demo_dict=(SELECT id FROM dict WHERE dict_code='product_gender' AND deleted=0);
    INSERT INTO `dict_data` (id, dict_id, data_value, data_label, sort_order, create_by, create_time) VALUES
        (860723000000052, @demo_dict, 'DEMO-3', 'DEMO · 中性', 800, 860723000000030, CURRENT_TIMESTAMP);
    SET @demo_dict=(SELECT id FROM dict WHERE dict_code='product_wave' AND deleted=0);
    INSERT INTO `dict_data` (id, dict_id, data_value, data_label, sort_order, create_by, create_time) VALUES
        (860723000000053, @demo_dict, 'DEMO-4', 'DEMO · 初秋一波', 800, 860723000000030, CURRENT_TIMESTAMP);
    SET @demo_dict=(SELECT id FROM dict WHERE dict_code='product_fabric_series' AND deleted=0);
    INSERT INTO `dict_data` (id, dict_id, data_value, data_label, sort_order, create_by, create_time) VALUES
        (860723000000054, @demo_dict, 'DEMO-5', 'DEMO · 棉斜纹', 800, 860723000000030, CURRENT_TIMESTAMP);
    SET @demo_dict=(SELECT id FROM dict WHERE dict_code='product_sample_stage' AND deleted=0);
    INSERT INTO `dict_data` (id, dict_id, data_value, data_label, sort_order, create_by, create_time) VALUES
        (860723000000055, @demo_dict, 'DEMO-6', 'DEMO · 确认样', 800, 860723000000030, CURRENT_TIMESTAMP);
    INSERT INTO `product_category` (id, code, name, parent_id, sort_order, department_id, create_by, create_time) VALUES
        (860723000000100, 'DEMO-C', 'DEMO · 工装系列', NULL, 100, 860723000000011, 860723000000030, CURRENT_TIMESTAMP),
        (860723000000101, 'DEMO-C1', 'DEMO · 外套', 860723000000100, 101, 860723000000011, 860723000000030, CURRENT_TIMESTAMP),
        (860723000000102, 'DEMO-C2', 'DEMO · 长裤', 860723000000100, 102, 860723000000011, 860723000000030, CURRENT_TIMESTAMP);
    INSERT INTO `product_style` (id, name, work_minutes, remark, department_id, create_by, create_time) VALUES
        (860723000000105, 'DEMO · 简约工装', 38.5, '明线装饰，宽松版', 860723000000011, 860723000000030, CURRENT_TIMESTAMP),
        (860723000000106, 'DEMO · 轻户外', 45, '双贴袋', 860723000000011, 860723000000030, CURRENT_TIMESTAMP);
    INSERT INTO `product_brand` (id, code, name, department_id, create_by, create_time) VALUES
        (860723000000110, 'DEMO-B1', 'DEMO · 山屿', 860723000000011, 860723000000030, CURRENT_TIMESTAMP),
        (860723000000111, 'DEMO-B2', 'DEMO · 松野', 860723000000011, 860723000000030, CURRENT_TIMESTAMP);
    INSERT INTO `product_color_category` (id, code, name, department_id, create_by, create_time) VALUES
        (860723000000115, 'DEMO-CC', 'DEMO · 常用色', 860723000000011, 860723000000030, CURRENT_TIMESTAMP);
    INSERT INTO `product_color` (id, category_id, code, name, approved_flag, approved_by, approved_time, common_flag, department_id, create_by, create_time) VALUES
        (860723000000116, 860723000000115, 'DEMO-NV', '藏青', 1, 860723000000030, CURRENT_TIMESTAMP, 1, 860723000000011, 860723000000030, CURRENT_TIMESTAMP),
        (860723000000117, 860723000000115, 'DEMO-BR', '焦糖', 1, 860723000000030, CURRENT_TIMESTAMP, 1, 860723000000011, 860723000000030, CURRENT_TIMESTAMP),
        (860723000000118, 860723000000115, 'DEMO-GN', '橄榄绿', 1, 860723000000030, CURRENT_TIMESTAMP, 1, 860723000000011, 860723000000030, CURRENT_TIMESTAMP);
    INSERT INTO `product_size_group` (id, code, name, department_id, create_by, create_time) VALUES
        (860723000000120, 'DEMO-SG', 'DEMO · 成人标准码', 860723000000011, 860723000000030, CURRENT_TIMESTAMP);
    INSERT INTO `product_size` (id, group_id, code, name, size_spec, sort_order, department_id, create_by, create_time) VALUES
        (860723000000121, 860723000000120, 'S', 'S', '160/84A', 1, 860723000000011, 860723000000030, CURRENT_TIMESTAMP),
        (860723000000122, 860723000000120, 'M', 'M', '165/88A', 2, 860723000000011, 860723000000030, CURRENT_TIMESTAMP),
        (860723000000123, 860723000000120, 'L', 'L', '170/92A', 3, 860723000000011, 860723000000030, CURRENT_TIMESTAMP);

    -- 文件管理。配图与洗护资料均有本地文件实体
    INSERT INTO `file` (id, folder_type, file_name, file_size, file_key, file_type, creator_user_type, creator_name, create_by, create_time) VALUES
        (860723000000130, 1, '藏青工装夹克.png', 15839, 'private/common/di-plus-demo/1.png', 'png', 1, 'DEMO设计员', 860723000000030, CURRENT_TIMESTAMP),
        (860723000000131, 1, '焦糖工装夹克.png', 17306, 'private/common/di-plus-demo/2.png', 'png', 1, 'DEMO设计员', 860723000000030, CURRENT_TIMESTAMP),
        (860723000000132, 1, '橄榄绿工装裤.png', 9409, 'private/common/di-plus-demo/3.png', 'png', 1, 'DEMO设计员', 860723000000030, CURRENT_TIMESTAMP),
        (860723000000133, 1, '藏青棉斜纹.png', 4533, 'private/common/di-plus-demo/4.png', 'png', 1, 'DEMO设计员', 860723000000030, CURRENT_TIMESTAMP),
        (860723000000134, 1, '棕色棉斜纹.png', 4519, 'private/common/di-plus-demo/5.png', 'png', 1, 'DEMO设计员', 860723000000030, CURRENT_TIMESTAMP),
        (860723000000135, 1, '四眼树脂扣.png', 28451, 'private/common/di-plus-demo/6.png', 'png', 1, 'DEMO设计员', 860723000000030, CURRENT_TIMESTAMP),
        (860723000000136, 1, '洗护说明.txt', 107, 'private/common/di-plus-demo/care.txt', 'txt', 1, 'DEMO设计员', 860723000000030, CURRENT_TIMESTAMP);

    -- 两类物料共用分类和单位。两种换算仅在同单位组合未建档时插入
    INSERT INTO `material_category` (id, code, name, parent_id, kind_id, sort_order, create_by, create_time) VALUES
        (860723000000200, 'DEMO-F', 'DEMO · 梭织面料', NULL, @demo_f, 1, 860723000000030, CURRENT_TIMESTAMP),
        (860723000000201, 'DEMO-F1', 'DEMO · 棉布', 860723000000200, @demo_f, 2, 860723000000030, CURRENT_TIMESTAMP),
        (860723000000202, 'DEMO-A', 'DEMO · 车缝辅料', NULL, @demo_a, 3, 860723000000030, CURRENT_TIMESTAMP),
        (860723000000203, 'DEMO-A1', 'DEMO · 纽扣', 860723000000202, @demo_a, 4, 860723000000030, CURRENT_TIMESTAMP),
        (860723000000204, 'DEMO-P', 'DEMO · 包装辅料', NULL, @demo_b, 5, 860723000000030, CURRENT_TIMESTAMP);
    IF NOT EXISTS (SELECT 1 FROM material_conversion WHERE deleted=0 AND purchase_unit_id IN (@demo_m,@demo_kg) AND process_unit_id IN (@demo_m,@demo_kg)) THEN
    INSERT INTO `material_conversion` (id, name, purchase_unit_id, process_unit_id, by_weight, purchase_qty, process_qty, create_by, create_time) VALUES
        (860723000000205, 'DEMO · 克重换算', @demo_kg, @demo_m, 1, NULL, NULL, 860723000000030, CURRENT_TIMESTAMP);
    END IF;
    SET @demo_cm=(SELECT d.id FROM dict_data d JOIN dict t ON t.id=d.dict_id WHERE t.dict_code='product_unit' AND t.deleted=0 AND d.deleted=0 AND d.disabled_flag=0 AND d.data_value='厘米');
    IF NOT EXISTS (SELECT 1 FROM material_conversion WHERE deleted=0 AND purchase_unit_id IN (@demo_m,@demo_cm) AND process_unit_id IN (@demo_m,@demo_cm)) THEN
    INSERT INTO `material_conversion` (id, name, purchase_unit_id, process_unit_id, by_weight, purchase_qty, process_qty, create_by, create_time) VALUES
        (860723000000206, 'DEMO · 米与厘米', @demo_m, @demo_cm, 0, 1, 100, 860723000000030, CURRENT_TIMESTAMP);
    END IF;
    SET @demo_dict=(SELECT id FROM dict WHERE dict_code='material_color' AND deleted=0);
    INSERT INTO `dict_data` (id, dict_id, data_value, data_label, sort_order, create_by, create_time) VALUES
        (860723000000210, @demo_dict, 'DEMO-01', '藏青', 100, 860723000000030, CURRENT_TIMESTAMP),
        (860723000000211, @demo_dict, 'DEMO-02', '焦糖', 101, 860723000000030, CURRENT_TIMESTAMP),
        (860723000000212, @demo_dict, 'DEMO-03', '橄榄绿', 102, 860723000000030, CURRENT_TIMESTAMP);
    INSERT INTO `material_item` (id, code, name, category_id, accessory_flag, specifications, colors, purchase_unit_id, process_unit_id, composition, gram_weight, fabric_width, purchase_price, net_price, cost_price, supplier_name, supplier_code, min_order, lead_days, safety_stock, loss_rate, image_ids, attachment_ids, version, department_id, create_by, create_time) VALUES
        (860723000000220, 'DEMO-ML-01', '全棉斜纹布', 860723000000201, 0, '["150cm","160cm"]', '["DEMO-01","DEMO-02","DEMO-03"]', @demo_m, @demo_m, '棉100%', 220, 150, 24, 21.2389, 21.6, 'DEMO · 样品供应商', 'D-0', 50, 7, 100, 3, '["860723000000133"]', '["860723000000136"]', 1, 860723000000011, 860723000000030, CURRENT_TIMESTAMP),
        (860723000000221, 'DEMO-ML-02', '涤棉里布', 860723000000200, 0, '["145cm"]', '["DEMO-01","DEMO-02","DEMO-03"]', @demo_m, @demo_m, '涤65% 棉35%', 120, 145, 12, 10.6195, 10.8, 'DEMO · 样品供应商', 'D-1', 50, 7, 100, 3, '["860723000000134"]', NULL, 0, 860723000000011, 860723000000030, CURRENT_TIMESTAMP),
        (860723000000222, 'DEMO-FL-01', '哑光四眼扣', 860723000000203, 1, '["15mm","20mm"]', '["DEMO-01","DEMO-02","DEMO-03"]', @demo_piece, @demo_piece, NULL, NULL, NULL, 0.35, 0.3097, 0.315, 'DEMO · 样品供应商', 'D-2', 50, 7, 100, 3, '["860723000000135"]', NULL, 0, 860723000000011, 860723000000030, CURRENT_TIMESTAMP),
        (860723000000223, 'DEMO-FL-02', '牛皮纸包装袋', 860723000000204, 1, '["35×45cm"]', '["本色"]', @demo_bag, @demo_bag, NULL, NULL, NULL, 1.2, 1.0619, 1.08, 'DEMO · 样品供应商', 'D-3', 50, 7, 100, 3, NULL, NULL, 0, 860723000000011, 860723000000030, CURRENT_TIMESTAMP);
    INSERT INTO `material_item_spec` (id, item_id, sort_order, name, code, remark, create_by, create_time) VALUES
        (860723000000230, 860723000000220, 0, '150cm', 'SP1', '大货前核对', 860723000000030, CURRENT_TIMESTAMP),
        (860723000000231, 860723000000220, 1, '160cm', 'SP2', '大货前核对', 860723000000030, CURRENT_TIMESTAMP),
        (860723000000232, 860723000000221, 0, '145cm', 'SP1', '大货前核对', 860723000000030, CURRENT_TIMESTAMP),
        (860723000000234, 860723000000222, 0, '15mm', 'SP1', '大货前核对', 860723000000030, CURRENT_TIMESTAMP),
        (860723000000235, 860723000000222, 1, '20mm', 'SP2', '大货前核对', 860723000000030, CURRENT_TIMESTAMP),
        (860723000000236, 860723000000223, 0, '35×45cm', 'SP1', '大货前核对', 860723000000030, CURRENT_TIMESTAMP);
    INSERT INTO `material_item_season` (id, item_id, sort_order, year_id, season_id, create_by, create_time) VALUES
        (860723000000240, 860723000000220, 0, @demo_year, @demo_season, 860723000000030, CURRENT_TIMESTAMP),
        (860723000000241, 860723000000221, 0, @demo_year, @demo_season, 860723000000030, CURRENT_TIMESTAMP),
        (860723000000242, 860723000000222, 0, @demo_year, @demo_season, 860723000000030, CURRENT_TIMESTAMP),
        (860723000000243, 860723000000223, 0, @demo_year, @demo_season, 860723000000030, CURRENT_TIMESTAMP);
    INSERT INTO `material_item_unit` (id, item_id, sort_order, unit_id, purchase_qty, unit_qty, remark, create_by, create_time) VALUES
        (860723000000245, 860723000000220, 0, @demo_roll, 50, 1, '标准卷长', 860723000000030, CURRENT_TIMESTAMP),
        (860723000000246, 860723000000222, 0, @demo_pack, 100, 1, '每包100粒', 860723000000030, CURRENT_TIMESTAMP);
    INSERT INTO `material_item_element` (id, item_id, sort_order, level_name, name, name_en, ratio, create_by, create_time) VALUES
        (860723000000250, 860723000000220, 0, '面层', '棉', 'Cotton', 100, 860723000000030, CURRENT_TIMESTAMP),
        (860723000000251, 860723000000221, 0, '面层', '涤纶', 'Polyester', 65, 860723000000030, CURRENT_TIMESTAMP),
        (860723000000252, 860723000000221, 1, '面层', '棉', 'Cotton', 35, 860723000000030, CURRENT_TIMESTAMP);
    INSERT INTO `material_item_attribute` (id, item_id, sort_order, name, value_text, create_by, create_time) VALUES
        (860723000000255, 860723000000220, 0, '织法', '斜纹', 860723000000030, CURRENT_TIMESTAMP),
        (860723000000256, 860723000000222, 0, '孔数', '四孔', 860723000000030, CURRENT_TIMESTAMP);
    INSERT INTO `material_item_risk` (id, item_id, sort_order, risk_type, content, advice, create_by, create_time) VALUES
        (860723000000257, 860723000000220, 0, '色差', '不同批次可能偏色', '裁剪前核对缸号', 860723000000030, CURRENT_TIMESTAMP);
    INSERT INTO `material_item_file_note` (id, item_id, sort_order, image_flag, file_id, name, remark, create_by, create_time) VALUES
        (860723000000258, 860723000000220, 0, 1, 860723000000133, '面料样卡', '自然光下核色', 860723000000030, CURRENT_TIMESTAMP),
        (860723000000259, 860723000000220, 0, 0, 860723000000136, '洗护说明', '大货水洗前确认', 860723000000030, CURRENT_TIMESTAMP);

    -- 款号主档、套装、配色、尺码、价格、图档与可查询的规格条码
    INSERT INTO `product_item` (id, code, name, category_id, style_id, unit_id, product_year, season_id, series_id, theme, gender_id, wave_id, fabric_series_id, sample_stage_id, size_group_id, tag_price, out_price, cost_price, set_flag, washing, design_no, department_id, create_by, create_time) VALUES
        (860723000000300, 'DEMO-KH-01', '工装夹克', 860723000000101, 860723000000105, @demo_unit, 2026, @demo_season, 860723000000050, 'DEMO-2', 860723000000052, 860723000000053, 860723000000054, 860723000000055, 860723000000120, 399, 225, 132, 0, '深浅分洗，低温熨烫', 'DEMO-D01', 860723000000011, 860723000000030, CURRENT_TIMESTAMP),
        (860723000000301, 'DEMO-KH-02', '直筒工装裤', 860723000000102, 860723000000106, @demo_unit, 2026, @demo_season, 860723000000050, 'DEMO-2', 860723000000052, 860723000000053, 860723000000054, 860723000000055, 860723000000120, 269, 158, 92, 0, '深浅分洗，低温熨烫', 'DEMO-D02', 860723000000011, 860723000000030, CURRENT_TIMESTAMP),
        (860723000000302, 'DEMO-KH-03', '秋日工装两件套', 860723000000100, 860723000000105, @demo_set, 2026, @demo_season, 860723000000050, 'DEMO-2', 860723000000052, 860723000000053, 860723000000054, 860723000000055, 860723000000120, 599, 358, 215, 1, '深浅分洗，低温熨烫', 'DEMO-D03', 860723000000011, 860723000000030, CURRENT_TIMESTAMP),
        (860723000000303, 'DEMO-KH-04', '短款猎装夹克', 860723000000101, 860723000000106, @demo_unit, 2026, @demo_season, 860723000000050, 'DEMO-2', 860723000000052, 860723000000053, 860723000000054, 860723000000055, 860723000000120, 359, 200, 115, 0, '深浅分洗，低温熨烫', 'DEMO-D04', 860723000000011, 860723000000030, CURRENT_TIMESTAMP);
    INSERT INTO `product_item_brand` (id, item_id, brand_id, primary_flag, create_by, create_time) VALUES
        (860723000000310, 860723000000300, 860723000000110, 1, 860723000000030, CURRENT_TIMESTAMP),
        (860723000000311, 860723000000301, 860723000000110, 1, 860723000000030, CURRENT_TIMESTAMP),
        (860723000000312, 860723000000302, 860723000000110, 1, 860723000000030, CURRENT_TIMESTAMP),
        (860723000000313, 860723000000303, 860723000000111, 1, 860723000000030, CURRENT_TIMESTAMP);
    INSERT INTO `product_item_image` (id, item_id, file_id, image_type, sort_order, create_by, create_time) VALUES
        (860723000000315, 860723000000300, 860723000000130, 1, 0, 860723000000030, CURRENT_TIMESTAMP),
        (860723000000316, 860723000000301, 860723000000132, 1, 0, 860723000000030, CURRENT_TIMESTAMP),
        (860723000000317, 860723000000302, 860723000000130, 1, 0, 860723000000030, CURRENT_TIMESTAMP),
        (860723000000318, 860723000000303, 860723000000131, 1, 0, 860723000000030, CURRENT_TIMESTAMP),
        (860723000000319, 860723000000302, 860723000000132, 3, 1, 860723000000030, CURRENT_TIMESTAMP);
    INSERT INTO `product_item_color` (id, item_id, color_id, code, name, sort_order, image_file_id, create_by, create_time) VALUES
        (860723000000320, 860723000000300, 860723000000116, 'DEMO-NV', '藏青', 1, 860723000000130, 860723000000030, CURRENT_TIMESTAMP),
        (860723000000321, 860723000000300, 860723000000117, 'DEMO-BR', '焦糖', 2, 860723000000131, 860723000000030, CURRENT_TIMESTAMP),
        (860723000000323, 860723000000301, 860723000000118, 'DEMO-GN', '橄榄绿', 1, 860723000000132, 860723000000030, CURRENT_TIMESTAMP),
        (860723000000326, 860723000000302, 860723000000116, 'DEMO-NV', '藏青', 1, 860723000000130, 860723000000030, CURRENT_TIMESTAMP),
        (860723000000329, 860723000000303, 860723000000117, 'DEMO-BR', '焦糖', 1, 860723000000131, 860723000000030, CURRENT_TIMESTAMP);
    INSERT INTO `product_item_size` (id, item_id, size_id, code, name, sort_order, create_by, create_time) VALUES
        (860723000000340, 860723000000300, 860723000000121, 'S', 'S', 1, 860723000000030, CURRENT_TIMESTAMP),
        (860723000000341, 860723000000300, 860723000000122, 'M', 'M', 2, 860723000000030, CURRENT_TIMESTAMP),
        (860723000000342, 860723000000300, 860723000000123, 'L', 'L', 3, 860723000000030, CURRENT_TIMESTAMP),
        (860723000000343, 860723000000301, 860723000000121, 'S', 'S', 1, 860723000000030, CURRENT_TIMESTAMP),
        (860723000000344, 860723000000301, 860723000000122, 'M', 'M', 2, 860723000000030, CURRENT_TIMESTAMP),
        (860723000000345, 860723000000301, 860723000000123, 'L', 'L', 3, 860723000000030, CURRENT_TIMESTAMP),
        (860723000000346, 860723000000302, 860723000000121, 'S', 'S', 1, 860723000000030, CURRENT_TIMESTAMP),
        (860723000000347, 860723000000302, 860723000000122, 'M', 'M', 2, 860723000000030, CURRENT_TIMESTAMP),
        (860723000000348, 860723000000302, 860723000000123, 'L', 'L', 3, 860723000000030, CURRENT_TIMESTAMP),
        (860723000000349, 860723000000303, 860723000000121, 'S', 'S', 1, 860723000000030, CURRENT_TIMESTAMP),
        (860723000000350, 860723000000303, 860723000000122, 'M', 'M', 2, 860723000000030, CURRENT_TIMESTAMP),
        (860723000000351, 860723000000303, 860723000000123, 'L', 'L', 3, 860723000000030, CURRENT_TIMESTAMP);
    INSERT INTO `product_sku` (id, item_id, item_color_id, item_size_id, barcode, tag_price, out_price, cost_price, price_approved_flag, create_by, create_time) VALUES
        (860723000000360, 860723000000300, 860723000000320, 860723000000340, 'DEMO-SKU-111', 399, 225, 132, 1, 860723000000030, CURRENT_TIMESTAMP),
        (860723000000361, 860723000000300, 860723000000320, 860723000000341, 'DEMO-SKU-112', 399, 225, 132, 0, 860723000000030, CURRENT_TIMESTAMP),
        (860723000000362, 860723000000300, 860723000000320, 860723000000342, 'DEMO-SKU-113', 399, 225, 132, 0, 860723000000030, CURRENT_TIMESTAMP),
        (860723000000363, 860723000000300, 860723000000321, 860723000000340, 'DEMO-SKU-121', 399, 225, 132, 1, 860723000000030, CURRENT_TIMESTAMP),
        (860723000000364, 860723000000300, 860723000000321, 860723000000341, 'DEMO-SKU-122', 399, 225, 132, 0, 860723000000030, CURRENT_TIMESTAMP),
        (860723000000365, 860723000000300, 860723000000321, 860723000000342, 'DEMO-SKU-123', 399, 225, 132, 0, 860723000000030, CURRENT_TIMESTAMP),
        (860723000000366, 860723000000301, 860723000000323, 860723000000343, 'DEMO-SKU-211', 269, 158, 92, 1, 860723000000030, CURRENT_TIMESTAMP),
        (860723000000367, 860723000000301, 860723000000323, 860723000000344, 'DEMO-SKU-212', 269, 158, 92, 0, 860723000000030, CURRENT_TIMESTAMP),
        (860723000000368, 860723000000301, 860723000000323, 860723000000345, 'DEMO-SKU-213', 269, 158, 92, 0, 860723000000030, CURRENT_TIMESTAMP),
        (860723000000372, 860723000000302, 860723000000326, 860723000000346, 'DEMO-SKU-311', 599, 358, 215, 1, 860723000000030, CURRENT_TIMESTAMP),
        (860723000000373, 860723000000302, 860723000000326, 860723000000347, 'DEMO-SKU-312', 599, 358, 215, 0, 860723000000030, CURRENT_TIMESTAMP),
        (860723000000374, 860723000000302, 860723000000326, 860723000000348, 'DEMO-SKU-313', 599, 358, 215, 0, 860723000000030, CURRENT_TIMESTAMP);
    INSERT INTO `product_set_part` (id, set_item_id, child_item_id, quantity, primary_flag, sort_order, create_by, create_time) VALUES
        (860723000000390, 860723000000302, 860723000000300, 1, 1, 1, 860723000000030, CURRENT_TIMESTAMP),
        (860723000000391, 860723000000302, 860723000000301, 1, 0, 2, 860723000000030, CURRENT_TIMESTAMP);
    INSERT INTO `product_set_sku` (id, set_sku_id, part_id, child_sku_id, create_by, create_time) VALUES
        (860723000000400, 860723000000372, 860723000000390, 860723000000360, 860723000000030, CURRENT_TIMESTAMP),
        (860723000000401, 860723000000373, 860723000000390, 860723000000361, 860723000000030, CURRENT_TIMESTAMP),
        (860723000000402, 860723000000374, 860723000000390, 860723000000362, 860723000000030, CURRENT_TIMESTAMP),
        (860723000000403, 860723000000372, 860723000000391, 860723000000366, 860723000000030, CURRENT_TIMESTAMP),
        (860723000000404, 860723000000373, 860723000000391, 860723000000367, 860723000000030, CURRENT_TIMESTAMP),
        (860723000000405, 860723000000374, 860723000000391, 860723000000368, 860723000000030, CURRENT_TIMESTAMP);
    INSERT INTO `product_item_material` (id, item_id, material_id, source_version, snapshot, primary_flag, sort_order, usage_name, quantity, spec_name, color_number, style_color, style_size, loss_rate, create_by, create_time) VALUES
        (860723000000430, 860723000000300, 860723000000220, 0, '{"code":"DEMO-ML-01","name":"全棉斜纹布","accessory":false,"colors":["藏青 (DEMO-01)","焦糖 (DEMO-02)","橄榄绿 (DEMO-03)"],"specs":[{"name":"150cm","code":"SP1","remark":"大货前核对"},{"name":"160cm","code":"SP2","remark":"大货前核对"}],"purchasePrice":"22","processUnit":"米","purchaseUnit":"米","units":["50米 = 1卷"],"seasons":["2026 秋季"],"gramWeight":"220","fabricWidth":"150","composition":"棉100%"}', 1, 0, '大身', 1.2, '150cm', '藏青 (DEMO-01)', 'DEMO-NV', 'S', 3, 860723000000030, CURRENT_TIMESTAMP),
        (860723000000431, 860723000000300, 860723000000220, 0, '{"code":"DEMO-ML-01","name":"全棉斜纹布","accessory":false,"colors":["藏青 (DEMO-01)","焦糖 (DEMO-02)","橄榄绿 (DEMO-03)"],"specs":[{"name":"150cm","code":"SP1","remark":"大货前核对"},{"name":"160cm","code":"SP2","remark":"大货前核对"}],"purchasePrice":"22","processUnit":"米","purchaseUnit":"米","units":["50米 = 1卷"],"seasons":["2026 秋季"],"gramWeight":"220","fabricWidth":"150","composition":"棉100%"}', 0, 1, '大身', 1.3, '150cm', '藏青 (DEMO-01)', 'DEMO-NV', 'M', 3, 860723000000030, CURRENT_TIMESTAMP),
        (860723000000432, 860723000000300, 860723000000220, 0, '{"code":"DEMO-ML-01","name":"全棉斜纹布","accessory":false,"colors":["藏青 (DEMO-01)","焦糖 (DEMO-02)","橄榄绿 (DEMO-03)"],"specs":[{"name":"150cm","code":"SP1","remark":"大货前核对"},{"name":"160cm","code":"SP2","remark":"大货前核对"}],"purchasePrice":"22","processUnit":"米","purchaseUnit":"米","units":["50米 = 1卷"],"seasons":["2026 秋季"],"gramWeight":"220","fabricWidth":"150","composition":"棉100%"}', 0, 2, '大身', 1.4, '150cm', '藏青 (DEMO-01)', 'DEMO-NV', 'L', 3, 860723000000030, CURRENT_TIMESTAMP),
        (860723000000433, 860723000000300, 860723000000222, 0, '{"code":"DEMO-FL-01","name":"哑光四眼扣","accessory":true,"colors":["藏青 (DEMO-01)","焦糖 (DEMO-02)","橄榄绿 (DEMO-03)"],"specs":[{"name":"15mm","code":"SP1","remark":"大货前核对"},{"name":"20mm","code":"SP2","remark":"大货前核对"}],"purchasePrice":"0.35","processUnit":"粒","purchaseUnit":"粒","units":["100粒 = 1包"],"seasons":["2026 秋季"]}', 0, 3, '门襟', 6, '15mm', '藏青 (DEMO-01)', 'DEMO-NV', NULL, 1, 860723000000030, CURRENT_TIMESTAMP),
        (860723000000434, 860723000000301, 860723000000220, 1, '{"code":"DEMO-ML-01","name":"全棉斜纹布","accessory":false,"colors":["藏青 (DEMO-01)","焦糖 (DEMO-02)","橄榄绿 (DEMO-03)"],"specs":[{"name":"150cm","code":"SP1","remark":"大货前核对"},{"name":"160cm","code":"SP2","remark":"大货前核对"}],"purchasePrice":"24","processUnit":"米","purchaseUnit":"米","units":["50米 = 1卷"],"seasons":["2026 秋季"],"gramWeight":"220","fabricWidth":"150","composition":"棉100%"}', 1, 0, '裤身', 1.2, '150cm', '橄榄绿 (DEMO-03)', 'DEMO-GN', 'S', 3, 860723000000030, CURRENT_TIMESTAMP),
        (860723000000435, 860723000000301, 860723000000220, 1, '{"code":"DEMO-ML-01","name":"全棉斜纹布","accessory":false,"colors":["藏青 (DEMO-01)","焦糖 (DEMO-02)","橄榄绿 (DEMO-03)"],"specs":[{"name":"150cm","code":"SP1","remark":"大货前核对"},{"name":"160cm","code":"SP2","remark":"大货前核对"}],"purchasePrice":"24","processUnit":"米","purchaseUnit":"米","units":["50米 = 1卷"],"seasons":["2026 秋季"],"gramWeight":"220","fabricWidth":"150","composition":"棉100%"}', 0, 1, '裤身', 1.3, '150cm', '橄榄绿 (DEMO-03)', 'DEMO-GN', 'M', 3, 860723000000030, CURRENT_TIMESTAMP),
        (860723000000436, 860723000000301, 860723000000220, 1, '{"code":"DEMO-ML-01","name":"全棉斜纹布","accessory":false,"colors":["藏青 (DEMO-01)","焦糖 (DEMO-02)","橄榄绿 (DEMO-03)"],"specs":[{"name":"150cm","code":"SP1","remark":"大货前核对"},{"name":"160cm","code":"SP2","remark":"大货前核对"}],"purchasePrice":"24","processUnit":"米","purchaseUnit":"米","units":["50米 = 1卷"],"seasons":["2026 秋季"],"gramWeight":"220","fabricWidth":"150","composition":"棉100%"}', 0, 2, '裤身', 1.4, '150cm', '橄榄绿 (DEMO-03)', 'DEMO-GN', 'L', 3, 860723000000030, CURRENT_TIMESTAMP),
        (860723000000437, 860723000000301, 860723000000222, 0, '{"code":"DEMO-FL-01","name":"哑光四眼扣","accessory":true,"colors":["藏青 (DEMO-01)","焦糖 (DEMO-02)","橄榄绿 (DEMO-03)"],"specs":[{"name":"15mm","code":"SP1","remark":"大货前核对"},{"name":"20mm","code":"SP2","remark":"大货前核对"}],"purchasePrice":"0.35","processUnit":"粒","purchaseUnit":"粒","units":["100粒 = 1包"],"seasons":["2026 秋季"]}', 0, 3, '门襟', 6, '15mm', '橄榄绿 (DEMO-03)', 'DEMO-GN', NULL, 1, 860723000000030, CURRENT_TIMESTAMP),
        (860723000000438, 860723000000303, 860723000000220, 0, '{"code":"DEMO-ML-01","name":"全棉斜纹布","accessory":false,"colors":["藏青 (DEMO-01)","焦糖 (DEMO-02)","橄榄绿 (DEMO-03)"],"specs":[{"name":"150cm","code":"SP1","remark":"大货前核对"},{"name":"160cm","code":"SP2","remark":"大货前核对"}],"purchasePrice":"22","processUnit":"米","purchaseUnit":"米","units":["50米 = 1卷"],"seasons":["2026 秋季"],"gramWeight":"220","fabricWidth":"150","composition":"棉100%"}', 1, 0, '大身', 1.2, '150cm', '焦糖 (DEMO-02)', 'DEMO-BR', 'S', 3, 860723000000030, CURRENT_TIMESTAMP),
        (860723000000439, 860723000000303, 860723000000220, 0, '{"code":"DEMO-ML-01","name":"全棉斜纹布","accessory":false,"colors":["藏青 (DEMO-01)","焦糖 (DEMO-02)","橄榄绿 (DEMO-03)"],"specs":[{"name":"150cm","code":"SP1","remark":"大货前核对"},{"name":"160cm","code":"SP2","remark":"大货前核对"}],"purchasePrice":"22","processUnit":"米","purchaseUnit":"米","units":["50米 = 1卷"],"seasons":["2026 秋季"],"gramWeight":"220","fabricWidth":"150","composition":"棉100%"}', 0, 1, '大身', 1.3, '150cm', '焦糖 (DEMO-02)', 'DEMO-BR', 'M', 3, 860723000000030, CURRENT_TIMESTAMP),
        (860723000000440, 860723000000303, 860723000000220, 0, '{"code":"DEMO-ML-01","name":"全棉斜纹布","accessory":false,"colors":["藏青 (DEMO-01)","焦糖 (DEMO-02)","橄榄绿 (DEMO-03)"],"specs":[{"name":"150cm","code":"SP1","remark":"大货前核对"},{"name":"160cm","code":"SP2","remark":"大货前核对"}],"purchasePrice":"22","processUnit":"米","purchaseUnit":"米","units":["50米 = 1卷"],"seasons":["2026 秋季"],"gramWeight":"220","fabricWidth":"150","composition":"棉100%"}', 0, 2, '大身', 1.4, '150cm', '焦糖 (DEMO-02)', 'DEMO-BR', 'L', 3, 860723000000030, CURRENT_TIMESTAMP),
        (860723000000441, 860723000000303, 860723000000222, 0, '{"code":"DEMO-FL-01","name":"哑光四眼扣","accessory":true,"colors":["藏青 (DEMO-01)","焦糖 (DEMO-02)","橄榄绿 (DEMO-03)"],"specs":[{"name":"15mm","code":"SP1","remark":"大货前核对"},{"name":"20mm","code":"SP2","remark":"大货前核对"}],"purchasePrice":"0.35","processUnit":"粒","purchaseUnit":"粒","units":["100粒 = 1包"],"seasons":["2026 秋季"]}', 0, 3, '门襟', 6, '15mm', '焦糖 (DEMO-02)', 'DEMO-BR', NULL, 1, 860723000000030, CURRENT_TIMESTAMP);
    INSERT INTO `product_item_tech` (id, measurements, crafts, operations, attachments) VALUES
        (860723000000300, '[{"position":"衣长","sizeCode":"S","length":64,"tolerance":0.5,"remark":"平铺测量"},{"position":"衣长","sizeCode":"M","length":66,"tolerance":0.5,"remark":"平铺测量"},{"position":"衣长","sizeCode":"L","length":68,"tolerance":0.5,"remark":"平铺测量"}]', '[{"position":"贴袋","instruction":"袋口两边打枣加固，明线宽0.6厘米"}]', '[{"name":"刺绣","position":"袋口","quantity":1,"remark":"按确认样对位"}]', '["860723000000136"]'),
        (860723000000301, '[{"position":"裤长","sizeCode":"S","length":92,"tolerance":0.5,"remark":"平铺测量"},{"position":"裤长","sizeCode":"M","length":94,"tolerance":0.5,"remark":"平铺测量"},{"position":"裤长","sizeCode":"L","length":96,"tolerance":0.5,"remark":"平铺测量"}]', '[{"position":"贴袋","instruction":"袋口两边打枣加固，明线宽0.6厘米"}]', '[{"name":"刺绣","position":"袋口","quantity":1,"remark":"按确认样对位"}]', '["860723000000136"]');

    -- 系统支撑的明确标记样例。只写演示账号，业务记录与真实操作可区分
    INSERT INTO `change_log` (id, update_version, type, publish_author, public_date, content, create_by, create_time) VALUES
        (860723000000500, 'DEMO-1.0', 2, 'DEMO开发组', CURRENT_DATE, '【DEMO】新增秋日系列，支持主面料与按款码用量', 860723000000030, CURRENT_TIMESTAMP);
    INSERT INTO `feedback` (id, feedback_content, user_id, user_type, user_name, create_by, create_time) VALUES
        (860723000000501, '【DEMO】建议增加不同尺码用料对比', 860723000000030, 1, 'DEMO设计员', 860723000000030, CURRENT_TIMESTAMP);
    INSERT INTO `business_message` (id, message_channel, receiver_user_type, receiver_user_id, title, content, create_by, create_time) VALUES
        (860723000000502, 1, 1, 860723000000030, '【DEMO】款式资料复核', '请检查秋日工装夹克分码用量。', 860723000000030, CURRENT_TIMESTAMP);
    INSERT INTO `help_doc_catalog` (id, name, parent_id, sort, create_by, create_time) VALUES
        (860723000000503, 'DEMO · 商品开发', 0, 900, 860723000000030, CURRENT_TIMESTAMP);
    INSERT INTO `help_doc` (id, help_doc_catalog_id, title, content_text, content_html, sort, author, create_by, create_time) VALUES
        (860723000000504, 860723000000503, '【DEMO】按款码维护用量', '打开工装夹克，在面辅料中核对三个尺码的单耗。', '<p>打开工装夹克，在面辅料中核对三个尺码的单耗。</p>', 900, 'DEMO设计员', 860723000000030, CURRENT_TIMESTAMP);
    INSERT INTO `login_log` (id, user_id, user_type, user_name, login_name, occur_time, login_result, remark, create_by, create_time) VALUES
        (860723000000505, 860723000000030, 1, 'DEMO设计员', 'demo.archive.1', CURRENT_TIMESTAMP, 0, '【DEMO】模拟停用账号拒绝登录，非真实访问', 860723000000030, CURRENT_TIMESTAMP);
    INSERT INTO `operate_log` (id, operate_user_id, operate_user_type, operate_user_name, occur_time, module, content, success_flag, create_by, create_time) VALUES
        (860723000000506, 860723000000030, 1, 'DEMO设计员', CURRENT_TIMESTAMP, 'DEMO · 款号档案', '【DEMO】模拟建立工装夹克', 1, 860723000000030, CURRENT_TIMESTAMP);
    INSERT INTO `error_log` (id, user_id, user_type, user_name, occur_time, module, operation, error_type, error_level, exception_message, create_by, create_time) VALUES
        (860723000000507, 860723000000030, 1, 'DEMO设计员', CURRENT_TIMESTAMP, 'DEMO · 导入示例', '【DEMO】模拟校验', 1, 1, '【DEMO】示例行缺少款名，未实际发生异常', 860723000000030, CURRENT_TIMESTAMP);
    INSERT INTO `data_change_log` (id, target_data_id, business_type, target_data_name, change_action, source_type, operation, operator_user_id, operator_user_name, operator_user_type, occur_time, before_data, after_data, create_by, create_time) VALUES
        (860723000000508, 860723000000220, 201, 'DEMO-ML-01', 2, 2, '【DEMO】采购价变更示例', 860723000000030, 'DEMO设计员', 1, CURRENT_TIMESTAMP, '{"code":"DEMO-ML-01","purchasePrice":"22"}', '{"code":"DEMO-ML-01","purchasePrice":"24"}', 860723000000030, CURRENT_TIMESTAMP);
    INSERT INTO `config` (id, config_name, config_key, config_value, remark, create_by, create_time) VALUES
        (860723000000001, 'DEMO · 样本版本', 'demo.archive.v7', '20261223.07', '仅用于跳过已导入的示例，不参与系统配置', 860723000000030, CURRENT_TIMESTAMP);
    COMMIT;
    SELECT '已导入演示档案，搜索 DEMO 或工装查看' AS result;
END$$
DELIMITER ;
CALL di_plus_seed_20261223_07();
DROP PROCEDURE di_plus_seed_20261223_07;

-- 20261223.16 之后独立补充往来单位示例，既有样本和业务记录保持不变。
DELIMITER $$
CREATE PROCEDURE di_plus_seed_partner_11()
seed: BEGIN
    DECLARE demo_user BIGINT UNSIGNED DEFAULT 860723000000030;
    DECLARE demo_unit BIGINT UNSIGNED;
    DECLARE EXIT HANDLER FOR SQLEXCEPTION
    BEGIN
        ROLLBACK;
        RESIGNAL;
    END;
    IF NOT EXISTS (SELECT 1 FROM information_schema.columns WHERE table_schema=DATABASE()
                   AND table_name='material_item' AND column_name='supplier_id') THEN
        SELECT '往来单位示例需要版本 20261223.16，升级后重跑本脚本' AS result;
        LEAVE seed;
    END IF;
    IF EXISTS (SELECT 1 FROM config WHERE id=860723000000600 AND config_key='demo.partner.v11') THEN
        SELECT '往来单位样本已存在，本次未修改' AS result;
        LEAVE seed;
    END IF;
    START TRANSACTION;
    SELECT d.id INTO demo_unit FROM dict_data d JOIN dict t ON t.id=d.dict_id
        WHERE t.dict_code='product_unit' AND d.data_value='米' AND d.deleted=0 AND t.deleted=0;
    IF demo_unit IS NULL OR NOT EXISTS (SELECT 1 FROM material_category WHERE id=860723000000201 AND deleted=0)
        OR NOT EXISTS (SELECT 1 FROM department WHERE id=860723000000011 AND deleted=0) THEN
        SIGNAL SQLSTATE '45000' SET MESSAGE_TEXT='请核对原 DEMO 部门、面料分类和计量单位';
    END IF;
    INSERT INTO partner_category(id,category_type,code,name,create_by,create_time) VALUES
        (860723000000601,2,'DEMO-FC','DEMO · 成衣加工',demo_user,NOW()),
        (860723000000602,1,'DEMO-SC','DEMO · 面料供应',demo_user,NOW());
    INSERT INTO partner_archive(id,archive_type,code,name,create_by,create_time) VALUES
        (860723000000611,2,'DEMO-PF-01','DEMO · 晨星制衣',demo_user,NOW()),
        (860723000000612,2,'DEMO-PF-02','DEMO · 云帆针织',demo_user,NOW()),
        (860723000000613,1,'DEMO-PS-01','DEMO · 晴川纺织',demo_user,NOW());
    INSERT INTO partner_factory(id,produce_efficiency,schedule_count,create_by,create_time) VALUES
        (860723000000611,88.50,18,demo_user,NOW()),(860723000000612,90,25,demo_user,NOW());
    INSERT INTO partner_supplier(id,supplier_type,create_by,create_time) VALUES (860723000000613,1,demo_user,NOW());
    INSERT INTO partner_archive_category(id,archive_id,category_id,sort_order,create_by,create_time) VALUES
        (860723000000621,860723000000611,860723000000601,1,demo_user,NOW()),
        (860723000000622,860723000000612,860723000000601,1,demo_user,NOW()),
        (860723000000623,860723000000613,860723000000602,1,demo_user,NOW());
    INSERT INTO partner_factory_line(id,factory_id,factory_premises,group_name,people_qty,default_working_hours,create_by,create_time)
        VALUES (860723000000631,860723000000611,'DEMO · 一厂','缝制一组',18,8,demo_user,NOW());
    INSERT INTO partner_supplier_pay_type(id,supplier_id,name,create_by,create_time)
        VALUES (860723000000632,860723000000613,'DEMO · 月结',demo_user,NOW());
    INSERT INTO partner_bank(id,bank_name,create_by,create_time)
        VALUES (860723000000633,'DEMO · 虚拟银行',demo_user,NOW());
    INSERT INTO partner_account(id,archive_id,payee,bank_name,bank_account,account_type,status,create_by,create_time)
        VALUES (860723000000634,860723000000613,'DEMO · 晴川纺织','DEMO · 虚拟银行','DEMO-ONLY',2,0,demo_user,NOW());
    INSERT INTO product_item(id,code,name,department_id,create_by,create_time)
        VALUES (860723000000640,'DEMO-KH-PF','DEMO · 多厂工装衬衫',860723000000011,demo_user,NOW());
    INSERT INTO product_item_factory(id,item_id,factory_id,factory_item_code,create_by,create_time) VALUES
        (860723000000641,860723000000640,860723000000611,'CX-001',demo_user,NOW()),
        (860723000000642,860723000000640,860723000000612,'YF-001',demo_user,NOW());
    INSERT INTO material_item(id,code,name,category_id,purchase_unit_id,process_unit_id,supplier_id,supplier_name,supplier_code,department_id,create_by,create_time)
        VALUES (860723000000643,'DEMO-ML-PS','DEMO · 工装府绸',860723000000201,demo_unit,demo_unit,860723000000613,
                'DEMO · 晴川纺织','QC-100',860723000000011,demo_user,NOW());
    INSERT INTO config(id,config_name,config_key,config_value,remark,create_by,create_time)
        VALUES (860723000000600,'DEMO · 往来档案样本版本','demo.partner.v11','20261223.11','仅用于识别样本',demo_user,NOW());
    COMMIT;
    SELECT '已补充往来单位、款号指定加工厂和面料供应商示例' AS result;
END$$
DELIMITER ;
CALL di_plus_seed_partner_11();
DROP PROCEDURE di_plus_seed_partner_11;

-- 版本 14 的独立演示组。只插入新资料，绝不更新或覆盖用户已经编辑的样本。
DELIMITER $$
CREATE PROCEDURE di_plus_seed_variants_14()
seed: BEGIN
    DECLARE dept BIGINT UNSIGNED DEFAULT 860723000000011;
    DECLARE author_id BIGINT UNSIGNED DEFAULT 860723000000030;
    DECLARE metres BIGINT UNSIGNED;
    DECLARE rolls BIGINT UNSIGNED;
    DECLARE kind BIGINT UNSIGNED;
    DECLARE EXIT HANDLER FOR SQLEXCEPTION
    BEGIN
        ROLLBACK;
        RESIGNAL;
    END;
    IF NOT EXISTS (SELECT 1 FROM information_schema.columns WHERE table_schema=DATABASE()
                   AND table_name='material_item_unit' AND column_name='default_unit') THEN
        SELECT '档案明细示例需先升级至 20261223.14' AS result;
        LEAVE seed;
    END IF;
    IF EXISTS (SELECT 1 FROM config WHERE id=860723000000700 AND config_key='demo.variants.v14') THEN
        SELECT '档案明细示例已存在，本次未修改' AS result;
        LEAVE seed;
    END IF;
    START TRANSACTION;
    SELECT MAX(IF(d.data_value='米',d.id,NULL)), MAX(IF(d.data_value='卷',d.id,NULL)) INTO metres, rolls
      FROM dict_data d JOIN dict t ON t.id=d.dict_id
     WHERE t.dict_code='product_unit' AND t.deleted=0 AND d.deleted=0;
    SELECT kind_id INTO kind FROM material_category WHERE id=860723000000201 AND deleted=0;
    IF metres IS NULL OR rolls IS NULL OR kind IS NULL OR NOT EXISTS (SELECT 1 FROM department WHERE id=dept AND deleted=0) THEN
        SIGNAL SQLSTATE '45000' SET MESSAGE_TEXT='请核对 DEMO 部门、面料类型及米、卷两个计量单位';
    END IF;
    INSERT INTO product_category(id,code,name,name_en_abbr,industry_code,standard,customized,department_id,create_by,create_time)
        VALUES (860723000000701,'DEMO-C14','DEMO · 定制夹克','JKT','0014','DEMO 样衣标准',1,dept,author_id,NOW());
    INSERT INTO product_color_category(id,code,name,category_type,department_id,create_by,create_time)
        VALUES (860723000000702,'DEMO-CC14','DEMO · 成衣印花',1,dept,author_id,NOW());
    INSERT INTO product_size_group(id,code,name,group_type,department_id,create_by,create_time)
        VALUES (860723000000703,'DEMO-SG14','DEMO · 夹克尺码',2,dept,author_id,NOW());
    INSERT INTO product_size(id,group_id,code,name,customer_code,customer_product_name,department_id,create_by,create_time)
        VALUES (860723000000704,860723000000703,'M14','M','00014','云纹夹克 M',dept,author_id,NOW());
    INSERT INTO product_item(id,code,name,category_id,size_group_id,department_id,create_by,create_time)
        VALUES (860723000000705,'DEMO-KH-14','DEMO · 云纹夹克',860723000000701,860723000000703,dept,author_id,NOW());
    INSERT INTO product_item_size(id,item_id,size_id,code,name,customer_code,customer_product_name,piece_length,piece_width,piece_height,piece_volume,net_weight,create_by,create_time)
        VALUES (860723000000706,860723000000705,860723000000704,'M14','M','00014','云纹夹克 M',30,25,4,3000,0.421125,author_id,NOW());
    INSERT INTO product_item_color(id,item_id,code,name,embroidery_color_code,embroidery_color_name,create_by,create_time)
        VALUES (860723000000707,860723000000705,'014','海蓝','0005','银灰',author_id,NOW());
    INSERT INTO material_category(id,code,name,kind_id,name_en,weave_type,qualified_line,inspection_minutes,ready_materials,seasonal,create_by,create_time)
        VALUES (860723000000708,'DEMO-F14','DEMO · 夹克面料',kind,'Jacket fabric',2,90,15,1,0,author_id,NOW());
    INSERT INTO material_item(id,code,name,category_id,purchase_unit_id,process_unit_id,specifications,department_id,create_by,create_time)
        VALUES (860723000000709,'DEMO-ML-14','DEMO · 防风斜纹布',860723000000708,metres,metres,'["常规","加宽"]',dept,author_id,NOW());
    INSERT INTO material_item_spec(id,item_id,sort_order,name,code,default_spec,spec_price,spec_weight,spec_width,create_by,create_time)
        VALUES (860723000000710,860723000000709,0,'常规','001',1,23.5,185,'150cm',author_id,NOW()),
               (860723000000711,860723000000709,1,'加宽','002',0,26,185,'165cm',author_id,NOW());
    INSERT INTO material_item_unit(id,item_id,sort_order,unit_id,purchase_qty,unit_qty,default_unit,cloth_weight,space_diff,paper_pot,create_by,create_time)
        VALUES (860723000000712,860723000000709,0,rolls,50,1,1,14.2,0.025,0.3,author_id,NOW());
    INSERT INTO config(id,config_name,config_key,config_value,remark,create_by,create_time)
        VALUES (860723000000700,'DEMO · 档案明细版本','demo.variants.v14','20261223.14','仅用于识别样本',author_id,NOW());
    COMMIT;
    SELECT '已新增夹克、规格和多单位示例' AS result;
END$$
DELIMITER ;
CALL di_plus_seed_variants_14();
DROP PROCEDURE di_plus_seed_variants_14;

-- 仅纠正从未编辑、未被物料使用的旧版克重示例。重复执行不改动已修正数据。
UPDATE material_conversion AS sample
JOIN dict_data AS metre ON metre.id = sample.purchase_unit_id AND metre.data_value = '米' AND metre.deleted = 0
JOIN dict_data AS kg ON kg.id = sample.process_unit_id AND kg.data_value = '公斤' AND kg.deleted = 0
JOIN dict AS units ON units.id = metre.dict_id AND units.id = kg.dict_id AND units.dict_code = 'product_unit' AND units.deleted = 0
LEFT JOIN material_conversion AS other_rule ON other_rule.purchase_unit_id = kg.id
    AND other_rule.process_unit_id = metre.id AND other_rule.deleted = 0
SET sample.purchase_unit_id = kg.id, sample.process_unit_id = metre.id,
    sample.version = sample.version + 1, sample.update_time = CURRENT_TIMESTAMP
WHERE sample.id = 860723000000205 AND sample.name = 'DEMO · 克重换算' AND sample.create_by = 860723000000030
  AND sample.version = 0 AND sample.update_time IS NULL AND sample.update_by = 0
  AND sample.by_weight = 1 AND sample.purchase_qty IS NULL AND sample.process_qty IS NULL
  AND sample.deleted = 0 AND sample.disabled_flag = 0 AND other_rule.id IS NULL
  AND NOT EXISTS (SELECT 1 FROM material_item WHERE deleted = 0 AND purchase_unit_id IN (metre.id, kg.id)
                  AND process_unit_id IN (metre.id, kg.id) AND purchase_unit_id <> process_unit_id);

-- 基础档案样本。虚构单位及汇率，仅用于界面与流程验证，不作业务依据。
DELIMITER $$
CREATE PROCEDURE demo_basic_v17()
samples: BEGIN
    DECLARE actor BIGINT DEFAULT 860723000000030;
    DECLARE EXIT HANDLER FOR SQLEXCEPTION BEGIN ROLLBACK; RESIGNAL; END;
    IF NOT EXISTS (SELECT 1 FROM information_schema.tables WHERE table_schema=DATABASE() AND table_name='basic_company')
       OR EXISTS (SELECT 1 FROM config WHERE config_key='demo.basic.v17') THEN LEAVE samples; END IF;
    START TRANSACTION;
    INSERT INTO config(id,config_name,config_key,config_value,remark,create_by,create_time)
    VALUES (860723000001000,'DEMO · 基础档案样本版本','demo.basic.v17','20261223.17','只用于识别样本',actor,NOW());
    SET @demo_base = NOT EXISTS (SELECT 1 FROM basic_currency WHERE base_flag=1 AND deleted=0);
    INSERT INTO basic_currency (id,code,name,symbol,base_flag,exchange_rate,exchange_rate_type,in_exchange_rate,out_exchange_rate,begin_date,end_date,create_by) VALUES
    (860723000001001,'DEMO-CNY','人民币（示例）','¥',@demo_base,1,'记账',1,1,NULL,NULL,actor),
    (860723000001002,'DEMO-USD','美元（示例）','$',0,7.12,'月度',7.105,7.135,'2025-01-01','2025-12-31',actor),
    (860723000001003,'DEMO-USD','美元（示例）','$',0,7.05,'月度',7.034,7.067,'2026-01-01',NULL,actor),
    (860723000001004,'DEMO-JPY','日元（示例）','¥',0,0.04701234,'现汇',0.047,0.0475,NULL,NULL,actor),
    (860723000001005,'DEMO-EUR','欧元（示例）','€',0,7.83,'计划',NULL,NULL,'2099-01-01',NULL,actor);
    SET @demo_root=EXISTS(SELECT 1 FROM basic_country WHERE id=1);
    INSERT INTO basic_country (id,parent_id,sort_order,short_code,name,en_name,gsp_form_name,gsp_form_no,category_identification,tag_category,main_label,washed_label,size_label,listing_label,name_ja,create_by) VALUES
    (860723000001011,(SELECT 1 WHERE @demo_root=1),10,'CN','DEMO · 中国','China','原产地证明','DEMO-CO-001','境内','常规','织唛','中文洗标','国标','中文吊牌','中国',actor),
    (860723000001012,860723000001011,10,'ZJ','浙江省','Zhejiang',NULL,NULL,'省',NULL,NULL,NULL,NULL,NULL,NULL,actor),
    (860723000001013,860723000001012,10,'HZ','杭州市','Hangzhou',NULL,NULL,'市',NULL,NULL,NULL,NULL,NULL,NULL,actor),
    (860723000001014,860723000001011,20,'JS','江苏省','Jiangsu',NULL,NULL,'省',NULL,NULL,NULL,NULL,NULL,NULL,actor),
    (860723000001015,(SELECT 1 WHERE @demo_root=1),20,'JP','DEMO · 日本','Japan','产地证','DEMO-CO-002','出口','日系','日文织唛','日文洗标','日标','日文吊牌','日本',actor),
    (860723000001016,(SELECT 1 WHERE @demo_root=1),30,'VN','DEMO · 越南','Vietnam',NULL,NULL,'出口',NULL,NULL,NULL,NULL,NULL,'ベトナム',actor);
    INSERT INTO basic_company (id,code,name,short_name,tax_no,bank_name,bank_account,bank_address,company_address,link_name,link_tel,currency_id,settle_currency_id,multiple_vouchers,disabled_flag,name_en,create_by) VALUES
    (860723000001021,'DEMO-GS-01','DEMO · 云梭服饰有限公司','云梭服饰','DEMO-TAX-01','示例银行中城支行','0000-TEST-001','示例路 1 号','示例服装产业园 1 栋','示例联络员甲','000-00000001',860723000001001,860723000001003,0,0,'Demo Apparel',actor),
    (860723000001022,'OLD/GS-02','DEMO · 海岚制衣有限公司','海岚制衣',NULL,NULL,NULL,NULL,'示例服装产业园 2 栋','示例联络员乙','000-00000002',860723000001003,860723000001004,1,0,NULL,actor),
    (860723000001023,'DEMO-GS-03','DEMO · 停用样本公司','停用样本',NULL,NULL,NULL,NULL,NULL,NULL,NULL,NULL,NULL,0,1,NULL,actor);
    COMMIT;
END$$
DELIMITER ;
CALL demo_basic_v17();
DROP PROCEDURE demo_basic_v17;

-- .18 独立补种，既有开发库也能获取跨档案示例，保留用户已改的关联和汇率
DROP PROCEDURE IF EXISTS demo_basic_v18;
DELIMITER $$
CREATE PROCEDURE demo_basic_v18()
samples: BEGIN
    DECLARE EXIT HANDLER FOR SQLEXCEPTION BEGIN ROLLBACK; RESIGNAL; END;
    IF NOT EXISTS (SELECT 1 FROM information_schema.columns WHERE table_schema=DATABASE() AND table_name='basic_currency' AND column_name='standard_id')
       OR EXISTS (SELECT 1 FROM config WHERE config_key='demo.basic.v18') THEN LEAVE samples; END IF;
    START TRANSACTION;
    INSERT INTO basic_currency (id,code,name,symbol,exchange_rate,begin_date,end_date,standard_id,create_by)
    SELECT 860723000001006,'DEMO-HKD','港币（月度示例）','HK$',0.9012345678,
        DATE_ADD(LAST_DAY(CURRENT_DATE - INTERVAL 2 MONTH), INTERVAL 1 DAY),LAST_DAY(CURRENT_DATE - INTERVAL 1 MONTH),id,create_by
    FROM basic_currency WHERE id=860723000001001 AND base_flag=1 AND deleted=0;
    UPDATE partner_archive a JOIN basic_company c ON c.id=860723000001021 AND c.deleted=0
        JOIN basic_currency m ON m.id=860723000001003 AND m.deleted=0
    SET a.currency_id=m.id,a.currency_name=m.name,a.exchange_rate=m.exchange_rate,a.order_company_ids=JSON_ARRAY(c.id),a.version=a.version+1
    WHERE a.id IN (860723000000611,860723000000613) AND a.code IN ('DEMO-PF-01','DEMO-PS-01') AND a.deleted=0
        AND a.currency_id IS NULL AND a.currency_name IS NULL AND a.exchange_rate IS NULL AND JSON_LENGTH(a.order_company_ids)=0;
    UPDATE partner_factory f JOIN partner_archive a ON a.id=f.id AND a.code='DEMO-PF-01' JOIN basic_company c ON c.id=860723000001022 AND c.deleted=0
    SET f.pay_company_id=c.id WHERE f.id=860723000000611 AND f.pay_company_id IS NULL;
    INSERT INTO config(id,config_name,config_key,config_value,remark,create_by,create_time)
    VALUES (860723000001009,'DEMO · 档案联动样本版本','demo.basic.v18','20261223.18','只用于识别样本',860723000000030,NOW());
    COMMIT;
END$$
DELIMITER ;
CALL demo_basic_v18();
DROP PROCEDURE demo_basic_v18;

-- 配送与供应商地址，独立样本标记保证重复执行不覆盖用户调整。
DROP PROCEDURE IF EXISTS demo_delivery_v24;
DELIMITER $$
CREATE PROCEDURE demo_delivery_v24()
samples: BEGIN
    DECLARE EXIT HANDLER FOR SQLEXCEPTION BEGIN ROLLBACK; RESIGNAL; END;
    IF NOT EXISTS (SELECT 1 FROM information_schema.tables WHERE table_schema=DATABASE() AND table_name='partner_supplier_address')
       OR EXISTS (SELECT 1 FROM config WHERE config_key='demo.delivery.v24') THEN LEAVE samples; END IF;
    START TRANSACTION;
    INSERT INTO basic_transport(id,name,arrival_days,disabled_flag,create_by) VALUES
        (860724000001001,'DEMO · 同城专送',0,0,860723000000030),
        (860724000001002,'DEMO · 公路零担',3,0,860723000000030),
        (860724000001003,'DEMO · 旧线路',7,1,860723000000030);
    INSERT INTO basic_delivery_address(id,code,name,address,link_name,link_tel,postal_code,factory_delivery_address,name_en,address_en,create_by) VALUES
        (860724000001011,'DEMO-SD-01','北区收货仓','示例市北区锦棉路 18 号 2 号门','收货组','010-00000001','001100',0,'North warehouse','Gate 2, 18 Jinmian Road',860723000000030),
        (860724000001012,'DEMO-SD-02','南区加工点','示例市南区样衣园 A 栋','裁剪组','010-00000002','001101',1,NULL,NULL,860723000000030);
    INSERT INTO basic_delivery_category(id,code,name,parent_id,create_by) VALUES
        (860724000001021,'DEMO-SC-01','国内配送',NULL,860723000000030),
        (860724000001022,'DEMO-SC-02','区域专线',860724000001021,860723000000030);
    INSERT INTO basic_delivery_company(id,code,name,short_name,category_id,address,link_name,link_tel,create_by) VALUES
        (860724000001031,'DEMO-SG-01','DEMO · 星桥物流','星桥',860724000001021,'示例市联运路 20 号','调度组','010-00000003',860723000000030),
        (860724000001032,'DEMO-SG-02','DEMO · 江南快运','江南',860724000001022,'示例市联运路 26 号','配载组','010-00000004',860723000000030);
    INSERT INTO partner_supplier_address(id,supplier_id,name,link_address,link_name,link_tel,delivery_type,pay_type,tax_rate,bank_account,create_by)
    SELECT v.n,a.id,v.title,v.addr,v.contact,v.tel,'送货上门','月结',13,'0000000000000123',860723000000030
    FROM partner_archive a JOIN partner_supplier s ON a.id=s.id AND s.deleted=0
    CROSS JOIN (VALUES ROW(860724000001041,'大货收货点','示例市织造路 8 号一楼','仓管组','010-00000005'),
        ROW(860724000001042,'样布寄送点','示例市织造路 8 号三楼','样品组','010-00000006')) AS v(n,title,addr,contact,tel)
    WHERE a.id=860723000000613 AND a.archive_type=1 AND a.code='DEMO-PS-01' AND a.deleted=0;
    INSERT INTO config(id,config_name,config_key,config_value,remark,create_by,create_time)
    VALUES (860724000001099,'DEMO · 配送档案样本版本','demo.delivery.v24','20261224.02','只用于识别样本',860723000000030,NOW());
    COMMIT;
END$$
DELIMITER ;
CALL demo_delivery_v24();
DROP PROCEDURE demo_delivery_v24;

-- 采购与生产订单演示，依赖基础档案和配送样本，生产库禁止执行。
DROP PROCEDURE IF EXISTS demo_orders_1224;
DELIMITER $$
CREATE PROCEDURE demo_orders_1224()
demo: BEGIN
    DECLARE EXIT HANDLER FOR SQLEXCEPTION BEGIN ROLLBACK; RESIGNAL; END;
    IF EXISTS (SELECT 1 FROM config WHERE config_key='demo.orders.1224') THEN LEAVE demo; END IF;
    IF NOT EXISTS (SELECT 1 FROM config WHERE config_key='demo.delivery.v24') THEN
        SIGNAL SQLSTATE '45000' SET MESSAGE_TEXT='请先安装配送档案样本';
    END IF;
    START TRANSACTION;
    SET @creator=860723000000030;
    INSERT INTO basic_covenant(id,name,covenant_type,pay_type,default_flag,covenant,covenant_tw,covenant_en,create_by)
    VALUES (860724000002001,'面料验收约定','面料采购单',NULL,1,'按确认色卡和封样验收，分批交货时附批次清单。','按確認色卡和封樣驗收。','Inspect against the approved sample.',@creator),
           (860724000002002,'辅料包装约定','辅料采购单',NULL,1,'按规格独立装袋，标明数量和批次。',NULL,NULL,@creator);
    INSERT INTO basic_bank_account(id,name,bank_name,bank_account,account_owner,credit_limit,voucher_subject_name,create_by)
    VALUES (860724000002010,'示例结算账户','演示银行云梭支行','DEMO-ACCOUNT-01','DEMO · 云梭服饰有限公司',200000,'银行存款 / 结算户',@creator);
    INSERT INTO product_standard(id,name,standard,safe,create_by)
    VALUES (860724000002020,'梭织外套（演示）','DEMO-Q01','B 类（示例）',@creator),(860724000002021,'针织上装（演示）','DEMO-Q02','A 类（示例）',@creator);
    INSERT INTO customer_archive(id,code,name,historical_name,create_by,create_time)
    VALUES (860724000002030,'DEMO-CU-01','DEMO · 春山服饰','DEMO · 春山服饰',@creator,NOW());
    INSERT INTO trade_order(id,kind,department_id,order_date,delivery_date,party_id,party_name,company_id,company_name,order_no,status,total_qty,total_amount,local_amount,external_no,remark,create_by,approved_by,approved_at)
    SELECT n,kind,860723000000011,CURRENT_DATE,CURRENT_DATE+INTERVAL 15 DAY,
        IF(kind='PRODUCTION_ORDER',860724000002030,860723000000613),
        IF(kind='PRODUCTION_ORDER','DEMO · 春山服饰','DEMO · 晴川纺织'),860723000001021,'DEMO · 云梭服饰有限公司',
        num,stage,qty,amount,amount,ext,'演示单据 · 仅供流程验证',@creator,IF(stage='APPROVED',@creator,NULL),IF(stage='APPROVED',NOW(),NULL)
    FROM (VALUES
        ROW(860724000002040,'FABRIC_PURCHASE','DEMO-FC-01','DRAFT',150.25,3305.5,'DEMO-M01'),
        ROW(860724000002041,'ACCESSORY_PURCHASE','DEMO-AC-01','APPROVED',1000,300,'DEMO-A01'),
        ROW(860724000002042,'PRODUCTION_ORDER','DEMO-MO-01','DRAFT',100,12000,'DEMO-P01')
    ) AS t(n,kind,num,stage,qty,amount,ext);
    INSERT INTO trade_order_line(id,order_id,position_no,item_id,item_code,item_name,spec,color,size_name,quantity,price,amount,unit_name,create_by)
    VALUES (860724000002050,860724000002040,1,860723000000220,'DEMO-ML-01','全棉斜纹布','150cm','藏青',NULL,150.25,22,3305.5,'米',@creator),
        (860724000002051,860724000002041,1,860723000000222,'DEMO-FL-01','哑光四眼扣','15mm','藏青',NULL,1000,0.3,300,'粒',@creator),
        (860724000002052,860724000002042,1,860723000000300,'DEMO-KH-01','工装夹克',NULL,'藏青','S',40,120,4800,'件',@creator),
        (860724000002053,860724000002042,2,860723000000300,'DEMO-KH-01','工装夹克',NULL,'藏青','M',60,120,7200,'件',@creator);
    INSERT INTO config(id,config_name,config_key,config_value,remark,create_by,create_time)
    VALUES (860724000002099,'DEMO · 采购生产样本版本','demo.orders.1224','20261224.04','仅识别样本',@creator,NOW());
    COMMIT;
END$$
DELIMITER ;
CALL demo_orders_1224();
DROP PROCEDURE demo_orders_1224;

-- 同色多 PO、分批交期及采购结算演示。独立版本标记，保留旧模板样本。
DELIMITER $$
CREATE PROCEDURE demo_order_details_1224()
demo: BEGIN
    DECLARE EXIT HANDLER FOR SQLEXCEPTION BEGIN ROLLBACK; RESIGNAL; END;
    IF EXISTS (SELECT 1 FROM config WHERE config_key='demo.order.details.1224') THEN LEAVE demo; END IF;
    IF NOT EXISTS (SELECT 1 FROM config WHERE config_key='demo.orders.1224') THEN
        SIGNAL SQLSTATE '45000' SET MESSAGE_TEXT='缺少订单基础样本';
    END IF;
    START TRANSACTION;
    SET @maker=860723000000030;
    INSERT INTO trade_order(id,kind,department_id,order_date,delivery_date,party_id,party_name,order_no,status,
        total_qty,total_amount,local_amount,external_no,create_by,remark,approved_by,approved_at,ex_factory_date,season,year_name,production_remark,packing_remark)
    VALUES(860724000002100,'PRODUCTION_ORDER',860723000000011,CURRENT_DATE,CURRENT_DATE+INTERVAL 26 DAY,860724000002030,'DEMO · 春山服饰',
        'DEMO-MO-PO','APPROVED',300,37500,37500,'DEMO-CUSTOMER-01',@maker,'同色同码分批交付，支持调整申请',@maker,NOW(),CURRENT_DATE+INTERVAL 18 DAY,'秋季','2026','焦糖色按确认样车缝。','各 PO 独立装箱。');
    INSERT INTO trade_order_line(id,order_id,position_no,item_id,item_code,item_name,po,color,color_code,customer_color,customer_color_code,
        size_name,quantity,price,amount,unit_name,due_date,create_by)
    SELECT 860724000002100+idx,860724000002100,idx,860723000000303,'DEMO-KH-04','短款猎装夹克',po,'焦糖','01','焦糖棕','BR01',sz,qty,125,qty*125,'件',CURRENT_DATE+INTERVAL days_due DAY,@maker
    FROM (VALUES ROW(1,'淘宝','S',60,20),ROW(2,'淘宝','M',100,20),ROW(3,'淘宝','L',40,20),
        ROW(4,'海外','S',30,26),ROW(5,'海外','M',50,26),ROW(6,'海外','L',20,26)) AS sizes(idx,po,sz,qty,days_due);
    INSERT INTO trade_order(id,kind,department_id,order_date,delivery_date,party_id,party_name,order_no,status,total_qty,total_amount,local_amount,
        external_no,create_by,delivery_type,pay_period,notice,invoice_type,take_man,take_address,actual_tax_rate)
    SELECT n,k,860723000000011,CURRENT_DATE,CURRENT_DATE+INTERVAL 12 DAY,860723000000613,'DEMO · 晴川纺织',no_text,'DRAFT',qty,amt,amt,
        CONCAT(no_text,'-EXT'),@maker,'送货上门','两期','同批次分包贴签，附送货清单。','普通发票','收货组','示例市北区收货仓',3
    FROM (VALUES ROW(860724000002110,'FABRIC_PURCHASE','DEMO-FC-PAY',180,3960),ROW(860724000002120,'ACCESSORY_PURCHASE','DEMO-AC-PAY',1200,360)) AS purchases(n,k,no_text,qty,amt);
    INSERT INTO trade_order_line(id,order_id,position_no,item_id,item_code,item_name,spec,color,unit_name,quantity,price,amount,create_by,
        production_no,style_code,part,batch_no,supplier_unit,unit_rate,supplier_qty,supplier_price,planned_due_date,due_date)
    VALUES (860724000002111,860724000002110,1,860723000000220,'DEMO-ML-01','全棉斜纹布','150cm','藏青','米',180,22,3960,@maker,'DEMO-MO-PO','DEMO-KH-04','衣身','B01','米',1,180,22,CURRENT_DATE+INTERVAL 10 DAY,CURRENT_DATE+INTERVAL 12 DAY),
        (860724000002121,860724000002120,1,860723000000222,'DEMO-FL-01','哑光四眼扣','15mm','藏青','粒',1200,0.3,360,@maker,'DEMO-MO-PO','DEMO-KH-04','门襟','A01','包',100,12,30,CURRENT_DATE+INTERVAL 9 DAY,CURRENT_DATE+INTERVAL 12 DAY);
    INSERT INTO trade_order_installment(id,order_id,position_no,period,percentage,pay_date,amount,create_by)
    SELECT t.id+i,t.id,i,seq.period_name,pct,CURRENT_DATE+INTERVAL d DAY,t.total_amount*pct/100,@maker FROM trade_order t
    CROSS JOIN (VALUES ROW(2,'订金',30,1),ROW(3,'尾款',70,14)) AS seq(i,period_name,pct,d)
    WHERE t.id IN (860724000002110,860724000002120);
    INSERT INTO trade_order_expense(id,order_id,position_no,name,quantity,price,amount,create_by)
    SELECT id+4,id,1,'包装费',2,15,30,@maker FROM trade_order WHERE id IN (860724000002110,860724000002120);
    INSERT INTO config(id,config_name,config_key,config_value,remark,create_by,create_time)
    VALUES (860724000002199,'DEMO · 订单明细样本版本','demo.order.details.1224','20261224.09','仅识别样本',@maker,NOW());
    COMMIT;
END$$
DELIMITER ;
CALL demo_order_details_1224();
DROP PROCEDURE demo_order_details_1224;

-- .14 独立样本，仅新建演示单据，不给已存在的生产单追加或修改任何行。
DROP PROCEDURE IF EXISTS demo_order_snapshots_1224;
DELIMITER $$
CREATE PROCEDURE demo_order_snapshots_1224()
sample: BEGIN
    DECLARE EXIT HANDLER FOR SQLEXCEPTION BEGIN ROLLBACK; RESIGNAL; END;
    IF EXISTS (SELECT 1 FROM config WHERE config_key='demo.order.snapshots.1224') THEN LEAVE sample; END IF;
    IF NOT EXISTS (SELECT 1 FROM config WHERE config_key='demo.order.details.1224') THEN LEAVE sample; END IF;
    IF NOT EXISTS (SELECT 1 FROM information_schema.columns WHERE table_schema=DATABASE() AND table_name='trade_order' AND column_name='order_pictures') THEN LEAVE sample; END IF;
    IF (SELECT COUNT(*) FROM material_item WHERE id IN (860723000000220,860723000000222) AND deleted=0)<>2
      OR NOT EXISTS(SELECT 1 FROM product_item WHERE id=860723000000303 AND deleted=0) THEN LEAVE sample; END IF;
    START TRANSACTION;
    SET @order_sample=860724000002300;
    SET @creator_sample=(SELECT create_by FROM trade_order WHERE id=860724000002100);
    INSERT INTO trade_order(id,kind,department_id,order_date,delivery_date,party_id,party_name,order_no,status,total_qty,total_amount,local_amount,external_no,create_by,remark,season,year_name,order_class,order_type,size_unit,period_name,cycle_days,planned_offline_date)
    VALUES(@order_sample,'PRODUCTION_ORDER',860723000000011,CURRENT_DATE,CURRENT_DATE+INTERVAL 26 DAY,860724000002030,'DEMO · 春山服饰',
        'DEMO-MO-BOM','DRAFT',300,37500,37500,'DEMO-SNAPSHOT-01',@creator_sample,'订单独立用料与配比样例','秋','2026','服装','订单','cm','常规',18,CURRENT_DATE+INTERVAL 20 DAY);
    INSERT INTO trade_order_line(id,order_id,position_no,item_id,item_code,item_name,po,color,color_code,size_name,quantity,price,amount,unit_name,due_date,create_by)
    SELECT @order_sample+n,@order_sample,n,860723000000303,'DEMO-KH-04','短款猎装夹克',po,'焦糖','01',sz,qty,125,qty*125,'件',CURRENT_DATE+INTERVAL days_due DAY,@creator_sample
    FROM (VALUES ROW(1,'淘宝','S',50,20),ROW(2,'淘宝','M',100,20),ROW(3,'淘宝','L',50,20),
        ROW(4,'海外','S',25,26),ROW(5,'海外','M',50,26),ROW(6,'海外','L',25,26)) AS sizes(n,po,sz,qty,days_due);
    INSERT INTO trade_order_bom(id,order_id,position_no,item_id,item_code,material_id,material_code,material_name,source_version,accessory_flag,usage_name,spec_name,color_number,unit_name,quantity,loss_rate,price,create_by)
    SELECT @order_sample+10+n,@order_sample,n,860723000000303,'DEMO-KH-04',m.id,m.code,m.name,m.version,n-1,part_name,spec,'藏青 (DEMO-01)',unit_name,qty,loss,price,@creator_sample
    FROM (VALUES ROW(1,860723000000220,'衣身','150cm','米',1.2,3,22),ROW(2,860723000000222,'门襟','15mm','粒',6,1,0.3))
      AS usage_rows(n,mid,part_name,spec,unit_name,qty,loss,price) JOIN material_item m ON m.id=mid;
    INSERT INTO trade_order_ratio_plan(id,order_id,position_no,item_id,item_code,plan_name,po,color,size_name,ratio_value,planned_qty,pack_count,create_by)
    SELECT @order_sample+20+n,@order_sample,n,860723000000303,'DEMO-KH-04','常规配码','淘宝','焦糖',sz,num,200,50,@creator_sample
    FROM (VALUES ROW(1,'S',1),ROW(2,'M',2),ROW(3,'L',1)) AS plans(n,sz,num);
    INSERT INTO trade_order_measurement(id,order_id,position_no,item_id,item_code,measure_position,measure_method,size_code,measure_value,tolerance,create_by)
    SELECT @order_sample+30+n,@order_sample,n,860723000000303,'DEMO-KH-04','后中衣长','后领中至下摆',sz,num,0.5,@creator_sample
    FROM (VALUES ROW(1,'S',55),ROW(2,'M',57),ROW(3,'L',59)) AS sizes(n,sz,num);
    INSERT INTO trade_order_milestone(id,order_id,position_no,node_name,planned_date,create_by)
    SELECT @order_sample+40+n,@order_sample,n,stage,CURRENT_DATE+INTERVAL days_due DAY,@creator_sample
    FROM (VALUES ROW(1,'物料到齐',5),ROW(2,'开裁',8),ROW(3,'车缝',14),ROW(4,'质检',20)) AS stages(n,stage,days_due);
    INSERT INTO config(id,config_name,config_key,config_value,remark,create_by,create_time)
    VALUES (@order_sample+99,'DEMO · 订单快照样本版本','demo.order.snapshots.1224','20261224.14','仅识别样本',@creator_sample,NOW());
    COMMIT;
END$$
DELIMITER ;
CALL demo_order_snapshots_1224();
DROP PROCEDURE demo_order_snapshots_1224;

-- .17 订单物料计划、两类申购和分批采购。独立样本，重复执行不重置已使用的演示单据。
DROP PROCEDURE IF EXISTS demo_order_demand_1224;
DELIMITER $$
CREATE PROCEDURE demo_order_demand_1224()
sample: BEGIN
    DECLARE EXIT HANDLER FOR SQLEXCEPTION BEGIN ROLLBACK; RESIGNAL; END;
    IF EXISTS (SELECT 1 FROM config WHERE config_key='demo.order.demand.1224') THEN LEAVE sample; END IF;
    IF NOT EXISTS (SELECT 1 FROM config WHERE config_key='demo.order.snapshots.1224') THEN LEAVE sample; END IF;
    IF NOT EXISTS (SELECT 1 FROM information_schema.columns WHERE table_schema=DATABASE()
        AND table_name='trade_order_line' AND column_name='demand_shares') THEN LEAVE sample; END IF;
    IF (SELECT COUNT(*) FROM material_item WHERE id IN (860723000000220,860723000000222) AND deleted=0)<>2
        OR NOT EXISTS (SELECT 1 FROM product_item WHERE id=860723000000303 AND deleted=0) THEN LEAVE sample; END IF;
    START TRANSACTION;
    SET @mo_plan=860724000002400;
    SET @plan_maker=860723000000030;
    INSERT INTO trade_order(id,kind,department_id,order_date,delivery_date,party_id,party_name,order_no,status,total_qty,
        total_amount,local_amount,external_no,create_by,remark,season,year_name,order_class,order_type,approved_by,approved_at)
    VALUES(@mo_plan,'PRODUCTION_ORDER',860723000000011,CURRENT_DATE,CURRENT_DATE+INTERVAL 26 DAY,
        860724000002030,'DEMO · 春山服饰','DEMO-MO-PLAN','APPROVED',300,37500,37500,'DEMO-PLAN-01',@plan_maker,
        '两组 PO 共用面辅料，按成衣行查看占用。','秋','2026','服装','订单',@plan_maker,NOW());
    INSERT INTO trade_order_line(id,order_id,position_no,item_id,item_code,item_name,po,color,color_code,size_name,quantity,
        price,amount,unit_name,due_date,create_by)
    SELECT @mo_plan+n,@mo_plan,n,860723000000303,'DEMO-KH-04','短款猎装夹克',po,'焦糖','01',sz,qty,125,qty*125,
        '件',CURRENT_DATE+INTERVAL days_due DAY,@plan_maker
    FROM (VALUES ROW(1,'淘宝','S',50,20),ROW(2,'淘宝','M',100,20),ROW(3,'淘宝','L',50,20),
        ROW(4,'海外','S',25,26),ROW(5,'海外','M',50,26),ROW(6,'海外','L',25,26)) AS sizes(n,po,sz,qty,days_due);
    INSERT INTO trade_order_bom(id,order_id,position_no,item_id,item_code,material_id,material_code,material_name,source_version,
        accessory_flag,usage_name,spec_name,color_number,unit_name,quantity,loss_rate,price,create_by)
    SELECT @mo_plan+10+n,@mo_plan,n,860723000000303,'DEMO-KH-04',m.id,m.code,m.name,m.version,n-1,
        part_name,spec,'藏青 (DEMO-01)',unit_name,qty,loss,price,@plan_maker
    FROM (VALUES ROW(1,860723000000220,'衣身','150cm','米',1.2,3,22),ROW(2,860723000000222,'门襟','15mm','粒',6,1,0.3))
        AS usage_rows(n,mid,part_name,spec,unit_name,qty,loss,price) JOIN material_item m ON m.id=mid;

    INSERT INTO trade_order(id,kind,request_type,department_id,order_date,delivery_date,party_id,party_name,order_no,status,
        total_qty,total_amount,local_amount,external_no,create_by,remark,approved_by,approved_at)
    SELECT @mo_plan+n,k,typ,860723000000011,CURRENT_DATE,CURRENT_DATE+INTERVAL 12 DAY,
        IF(n IN (30,50),860723000000613,NULL),IF(n IN (30,50),'DEMO · 晴川纺织',NULL),bill,st,qty,amt,amt,
        CONCAT(bill,'-EXT'),@plan_maker,note,IF(st='APPROVED',@plan_maker,NULL),IF(st='APPROVED',NOW(),NULL)
    FROM (VALUES
        ROW(30,'FABRIC_REQUISITION','ORDER','DEMO-FR-PLAN','APPROVED',50,1100,'衣身用料分批采购，第一批 20 米。'),
        ROW(40,'ACCESSORY_REQUISITION','ORDER','DEMO-AR-PLAN','DRAFT',300,90,'申购门襟纽扣，待核对后转采购。'),
        ROW(50,'FABRIC_PURCHASE',NULL,'DEMO-FC-PLAN','DRAFT',20,440,'由面料申购转入，首批 20 米。'),
        ROW(60,'FABRIC_REQUISITION','SUPPLEMENT','DEMO-FR-EXTRA','DRAFT',5,110,'补料原因为试裁损耗，不扣订单需求。'),
        ROW(70,'ACCESSORY_REQUISITION','INDEPENDENT','DEMO-AR-FREE','APPROVED',100,30,'独立申购样品用扣，供应商待定。'))
        AS bills(n,k,typ,bill,st,qty,amt,note);

    -- 淘宝 S 面料毛需求 61.8 米，待转 30 米、已转 20 米、未覆盖 11.8 米。辅料毛需求 303 粒，未覆盖 3 粒。
    INSERT INTO trade_order_line(id,order_id,position_no,item_id,item_code,item_name,spec,color,color_code,unit_name,
        quantity,price,amount,create_by,production_no,style_code,part,due_date,source_order_id,source_order_version,
        source_bom_id,source_line_ids,po,order_color,order_color_code,order_size,order_qty,single_qty,usage_unit,loss_rate,
        planned_qty,requisition_line_id,demand_shares)
    SELECT t.id+1,t.id,1,b.material_id,b.material_code,b.material_name,b.spec_name,'藏青','DEMO-01',b.unit_name,
        t.total_qty,b.price,t.total_amount,@plan_maker,'DEMO-MO-PLAN',b.item_code,b.usage_name,t.delivery_date,@mo_plan,0,
        b.id,JSON_ARRAY(CAST(@mo_plan+1 AS CHAR)),'淘宝','焦糖','01','S',50,b.quantity,b.unit_name,b.loss_rate,
        50*b.quantity*(1+b.loss_rate/100),IF(t.id=@mo_plan+50,@mo_plan+31,NULL),
        JSON_OBJECT(CAST(@mo_plan+1 AS CHAR),CAST(t.total_qty AS CHAR))
    FROM trade_order t JOIN trade_order_bom b ON b.id=@mo_plan+IF(t.id=@mo_plan+40,12,11)
    WHERE t.id IN (@mo_plan+30,@mo_plan+40,@mo_plan+50);

    INSERT INTO trade_order_line(id,order_id,position_no,item_id,item_code,item_name,spec,color,color_code,unit_name,
        quantity,price,amount,create_by,part,due_date)
    SELECT t.id+1,t.id,1,b.material_id,b.material_code,b.material_name,b.spec_name,'藏青','DEMO-01',b.unit_name,
        t.total_qty,b.price,t.total_amount,@plan_maker,b.usage_name,t.delivery_date
    FROM trade_order t JOIN trade_order_bom b ON b.id=@mo_plan+IF(t.id=@mo_plan+70,12,11)
    WHERE t.id IN (@mo_plan+60,@mo_plan+70);
    INSERT INTO config(id,config_name,config_key,config_value,remark,create_by,create_time)
    VALUES (@mo_plan+99,'DEMO · 订单需求与申购样本版本','demo.order.demand.1224','20261224.17','仅识别样本',@plan_maker,NOW());
    COMMIT;
END$$
DELIMITER ;
CALL demo_order_demand_1224();
DROP PROCEDURE demo_order_demand_1224;

-- 20261223.22 以后的工序档案。独立事务，保留已有的工序、报价、审批和排序。
DROP PROCEDURE IF EXISTS demo_process_1224;
DELIMITER $$
CREATE PROCEDURE demo_process_1224()
sample: BEGIN
    DECLARE p BIGINT DEFAULT 860724000003000;
    DECLARE designer BIGINT DEFAULT 860723000000030;
    DECLARE stamp DATETIME DEFAULT CURRENT_TIMESTAMP - INTERVAL 45 MINUTE;
    DECLARE EXIT HANDLER FOR SQLEXCEPTION BEGIN ROLLBACK; RESIGNAL; END;
    IF EXISTS (SELECT 1 FROM config WHERE config_key='demo.process.1224') THEN LEAVE sample; END IF;
    IF NOT EXISTS (SELECT 1 FROM information_schema.tables WHERE table_schema=DATABASE() AND table_name='process_operation_part')
        THEN LEAVE sample; END IF;
    START TRANSACTION;
    IF NOT EXISTS (SELECT 1 FROM user WHERE id=designer AND username='demo.archive.1'
        AND disabled_flag=1 AND administrator_flag=0 AND deleted=0) THEN
        SIGNAL SQLSTATE '45000' SET MESSAGE_TEXT='工序样本需原始停用演示人员，请检查 demo.archive.v7';
    END IF;

    INSERT INTO process_group(id,code,name,type,sort_order,is_sewing_price,create_by,create_time)
    VALUES (p+1,'DEMO-PG-01','DEMO · 衣身缝制',2,10,1,designer,stamp),
           (p+2,'DEMO-PG-02','DEMO · 成衣尾查',3,20,0,designer,stamp);
    INSERT INTO process_category(id,parent_id,code,name,sort_order,create_by,create_time)
    VALUES (p+3,0,'DEMO-PC-01','DEMO · 梭织成衣',10,designer,stamp),
           (p+4,p+3,'DEMO-PC-02','DEMO · 夹克',10,designer,stamp);
    -- 四种部位页签，工序部位含子级。
    INSERT INTO process_part(id,part_type,parent_id,code,name,sort_order,create_by,create_time)
    VALUES (p+5,1,0,'DEMO-PT-01','DEMO · 衣身裁片',10,designer,stamp),
           (p+6,2,0,'DEMO-PT-02','DEMO · 前片',10,designer,stamp),
           (p+7,2,p+6,'DEMO-PT-03','DEMO · 前门襟',10,designer,stamp),
           (p+8,3,0,'DEMO-PT-04','DEMO · 纽扣',10,designer,stamp),
           (p+9,5,0,'DEMO-PT-05','DEMO · 夹克整件',10,designer,stamp);

    INSERT INTO process_operation(id,category_id,group_id,code,name,operation_price,price,work_hours,
        craft,pre_operation_id,send_type,sort_order,is_inspect,is_group_last,check_state,check_by,check_time,create_by,create_time)
    VALUES (p+10,p+4,p+1,'DEMO-OP-01','DEMO · 缉门襟明线',1.20,1.20,0.08,'两侧明线等宽',NULL,3,10,0,0,1,designer,stamp,designer,stamp),
           (p+11,p+4,p+1,'DEMO-OP-02','DEMO · 门襟锁眼钉扣',5.20,5.20,0.16,'按样板定位六粒扣',p+10,4,20,0,1,1,designer,stamp,designer,stamp),
           (p+12,p+4,p+2,'DEMO-OP-03','DEMO · 成衣检验',0.80,0.80,0.04,'核对扣位和线迹',p+11,5,30,1,1,0,NULL,NULL,designer,stamp);
    INSERT INTO process_operation_part(id,operation_id,part_id,sort_order,create_by,create_time)
    VALUES (p+13,p+10,p+7,1,designer,stamp),(p+14,p+11,p+7,1,designer,stamp),(p+15,p+12,p+6,1,designer,stamp);

    INSERT INTO process_outsource(id,outsource_type,code,name,send_type,price,group_ids,operation_ids,status,create_by,create_time)
    VALUES (p+16,4,'DEMO-OS-01','DEMO · 夹克锁眼钉扣',4,5.20,JSON_ARRAY(p+1),JSON_ARRAY(p+11),1,designer,stamp),
           (p+17,2,'DEMO-OS-02','DEMO · 裁片压衬',2,1.50,JSON_ARRAY(),JSON_ARRAY(),1,designer,stamp),
           (p+18,6,'DEMO-OS-03','DEMO · 面料预缩',6,0.65,JSON_ARRAY(),JSON_ARRAY(),1,designer,stamp);
    INSERT INTO config(id,config_name,config_key,config_value,remark,create_by,create_time)
    VALUES (p+99,'DEMO · 工序与部位样本版本','demo.process.1224','20261223.22','仅识别样本',designer,NOW());
    COMMIT;
END$$
DELIMITER ;
CALL demo_process_1224();
DROP PROCEDURE demo_process_1224;

-- 20261224.22 仓储、生产、内部应付。单独订单、专属批次，既有申购与采购额度不变。
DROP PROCEDURE IF EXISTS demo_execution_1224;
DELIMITER $$
CREATE PROCEDURE demo_execution_1224()
sample: BEGIN
    DECLARE designer BIGINT DEFAULT 860723000000030;
    DECLARE buyer BIGINT DEFAULT 860723000000031;
    DECLARE dev_dept BIGINT DEFAULT 860723000000011;
    DECLARE buy_dept BIGINT DEFAULT 860723000000012;
    DECLARE cust BIGINT DEFAULT 860724000003101;
    DECLARE factory BIGINT DEFAULT 860723000000611;
    DECLARE company BIGINT DEFAULT 860723000001021;
    DECLARE cur_id BIGINT DEFAULT 860723000001001;
    DECLARE style BIGINT DEFAULT 860723000000303;
    DECLARE cloth BIGINT DEFAULT 860723000000220;
    DECLARE button_id BIGINT DEFAULT 860723000000222;
    DECLARE mo BIGINT DEFAULT 860724000003300;
    DECLARE s BIGINT DEFAULT 860724000003400;
    DECLARE root_warehouse BIGINT;
    DECLARE last_warehouse_order INT;
    DECLARE stamp DATETIME DEFAULT CURRENT_TIMESTAMP - INTERVAL 30 MINUTE;
    DECLARE EXIT HANDLER FOR SQLEXCEPTION BEGIN ROLLBACK; RESIGNAL; END;
    IF EXISTS (SELECT 1 FROM config WHERE config_key='demo.execution.1224') THEN LEAVE sample; END IF;
    IF NOT EXISTS (SELECT 1 FROM information_schema.columns WHERE table_schema=DATABASE()
        AND table_name='supply_record' AND column_name='customer_id')
       OR NOT EXISTS (SELECT 1 FROM information_schema.statistics WHERE table_schema=DATABASE()
                      AND table_name='supply_record' AND index_name='idx_supply_bin_reference') THEN
        SELECT '尚未完成仓库统一升级，跳过仓储、生产、结算样本' AS result;
        LEAVE sample;
    END IF;
    START TRANSACTION;
    IF NOT EXISTS (SELECT 1 FROM config WHERE config_key='demo.order.demand.1224')
        OR NOT EXISTS (SELECT 1 FROM config WHERE config_key='demo.process.1224')
        OR (SELECT COUNT(*) FROM user WHERE id IN (buyer,designer) AND disabled_flag=1 AND administrator_flag=0 AND deleted=0
            AND ((id=buyer AND username='demo.archive.2' AND department_id=buy_dept)
              OR (id=designer AND username='demo.archive.1' AND department_id=dev_dept)))<>2
        OR NOT EXISTS (SELECT 1 FROM process_outsource WHERE id=860724000003016 AND code='DEMO-OS-01' AND status=1 AND deleted=0)
        OR NOT EXISTS (SELECT 1 FROM basic_company WHERE id=company AND code='DEMO-GS-01' AND deleted=0 AND disabled_flag=0)
        OR NOT EXISTS (SELECT 1 FROM basic_currency WHERE id=cur_id AND code='DEMO-CNY' AND deleted=0)
        OR NOT EXISTS (SELECT 1 FROM basic_country WHERE id=860723000001011 AND deleted=0)
        OR NOT EXISTS (SELECT 1 FROM basic_bank_account WHERE id=860724000002010 AND bank_account='DEMO-ACCOUNT-01' AND deleted=0 AND disabled_flag=0)
        OR NOT EXISTS (SELECT 1 FROM partner_archive a JOIN partner_factory_line l ON a.id=l.factory_id
            WHERE a.id=factory AND a.code='DEMO-PF-01' AND a.status=1 AND a.deleted=0 AND l.id=860723000000631 AND l.deleted=0)
        OR NOT EXISTS (SELECT 1 FROM partner_archive WHERE id=860723000000613 AND code='DEMO-PS-01' AND status=1 AND deleted=0)
        OR NOT EXISTS (SELECT 1 FROM product_brand WHERE id=860723000000111 AND deleted=0)
        OR NOT EXISTS (SELECT 1 FROM product_item WHERE id=style AND code='DEMO-KH-04' AND disabled_flag=0 AND deleted=0)
        OR NOT EXISTS (SELECT 1 FROM product_item_color WHERE item_id=style AND code='DEMO-BR' AND name='焦糖' AND deleted=0)
        OR NOT EXISTS (SELECT 1 FROM product_item_size WHERE item_id=style AND name='M' AND deleted=0)
        OR (SELECT COUNT(*) FROM material_item m JOIN dict_data u ON u.id=m.process_unit_id AND u.deleted=0
            WHERE m.disabled_flag=0 AND m.deleted=0 AND (m.id,m.code,u.data_value) IN
              ((cloth,'DEMO-ML-01','米'),(button_id,'DEMO-FL-01','粒'),(860723000000709,'DEMO-ML-14','米')))<>3
        OR (SELECT COUNT(*) FROM product_item_material WHERE item_id=style AND deleted=0)<>4
        OR (SELECT COUNT(*) FROM product_item_material WHERE item_id=style AND deleted=0 AND id BETWEEN 860723000000438 AND 860723000000441
            AND material_id IN (cloth,button_id))<>4 THEN
        SIGNAL SQLSTATE '45000' SET MESSAGE_TEXT='仓储样本依赖原演示档案，请核对停用账号、工序、工厂、财务和款号用料';
    END IF;
    IF EXISTS (SELECT 1 FROM supply_record WHERE id BETWEEN s AND s+99 FOR UPDATE)
        OR EXISTS (SELECT 1 FROM supply_event WHERE id BETWEEN s+100 AND s+499 FOR UPDATE)
        OR EXISTS (SELECT 1 FROM trade_order WHERE id BETWEEN mo AND mo+2)
        OR EXISTS (SELECT 1 FROM trade_order_line WHERE id BETWEEN mo+10 AND mo+12)
        OR EXISTS (SELECT 1 FROM trade_order_bom WHERE id BETWEEN mo+20 AND mo+21) THEN
        SIGNAL SQLSTATE '45000' SET MESSAGE_TEXT='仓储演示保留编号已被占用，已取消本组写入';
    END IF;

    INSERT INTO customer_archive(id,code,name,historical_name,country_id,default_currency_id,warehouse_id,
        voucher_subject_id,contact_name,address,create_by,create_time)
    VALUES (cust,'DEMO-CU-02','DEMO · 秋岚服饰','DEMO · 秋岚服饰',860723000001011,cur_id,s+5,
        s+6,'演示跟单员','示例产业园 3 栋',designer,stamp);
    INSERT INTO customer_brand(id,customer_id,brand_id,sort_order,create_by,create_time)
    VALUES (cust+1,cust,860723000000111,1,designer,stamp);
    INSERT INTO product_item_customer(id,item_id,customer_id,customer_item_code,customer_item_name,primary_flag,create_by,create_time)
    VALUES (cust+2,style,cust,'DEMO-QL-01','秋岚短款夹克',0,designer,stamp);

    INSERT INTO trade_order(id,kind,department_id,order_date,delivery_date,party_id,party_name,company_id,company_name,
        order_no,status,total_qty,total_amount,local_amount,currency_id,currency_name,exchange_rate,warehouse,
        external_no,remark,create_by,create_time,approved_by,approved_at)
    SELECT mo+n,k,IF(n=0,dev_dept,buy_dept),DATE(stamp),DATE(stamp)+INTERVAL IF(n=0,20,7) DAY,
        IF(n=0,cust,860723000000613),IF(n=0,'DEMO · 秋岚服饰','DEMO · 晴川纺织'),company,'DEMO · 云梭服饰有限公司',
        bill,'APPROVED',qty,amt,amt,cur_id,'人民币（示例）',1,IF(n=0,NULL,'DEMO · 备料仓'),
        CONCAT(bill,'-EXT'),'DEMO · 秋岚夹克分批执行',maker,stamp,maker,stamp+INTERVAL 1 SECOND
    FROM (VALUES ROW(0,'PRODUCTION_ORDER','DEMO-MO-WMS',100,12500,designer),
                 ROW(1,'FABRIC_PURCHASE','DEMO-FC-WMS',100,2200,buyer),
                 ROW(2,'ACCESSORY_PURCHASE','DEMO-AC-WMS',1000,300,buyer)) AS h(n,k,bill,qty,amt,maker);

    INSERT INTO trade_order_line(id,order_id,position_no,item_id,item_code,item_name,spec,color,color_code,size_name,
        quantity,price,amount,unit_name,po,create_by,create_time)
    VALUES (mo+10,mo,1,style,'DEMO-KH-04','短款猎装夹克',NULL,'焦糖','DEMO-BR','M',100,125,12500,'件','淘宝',designer,stamp),
           (mo+11,mo+1,1,cloth,'DEMO-ML-01','全棉斜纹布','150cm','焦糖','DEMO-02',NULL,100,22,2200,'米',NULL,buyer,stamp),
           (mo+12,mo+2,1,button_id,'DEMO-FL-01','哑光四眼扣','15mm','焦糖','DEMO-02',NULL,1000,0.3,300,'粒',NULL,buyer,stamp);
    INSERT INTO trade_order_bom(id,order_id,position_no,item_id,item_code,material_id,material_code,material_name,
        source_version,accessory_flag,usage_name,spec_name,color_number,unit_name,quantity,loss_rate,price,create_by,create_time)
    SELECT mo+19+n,mo,n,style,'DEMO-KH-04',m.id,m.code,m.name,m.version,n-1,part_name,spec,'焦糖 (DEMO-02)',
        unit_name,qty,loss,price,designer,stamp
    FROM (VALUES ROW(1,cloth,'大身','150cm','米',1.3,3,22),ROW(2,button_id,'门襟','15mm','粒',6,1,0.30))
        AS usage_rows(n,mid,part_name,spec,unit_name,qty,loss,price) JOIN material_item m ON m.id=mid;

    -- 仅在本事务新建的演示单据上补齐下列字段。每个动作间隔一秒，先建来源再建下游。
    INSERT INTO supply_record(id,kind,number,status,department_id,biz_date,quantity,version,create_by,create_time,update_by,update_time,remark)
    SELECT s+n,k,CONCAT('DEMO-WMS-',label),stage,IF(actor=buyer,buy_dept,dev_dept),DATE(stamp),qty,
        ver,actor,TIMESTAMPADD(SECOND,n*10,stamp),IF(ver=0,NULL,actor),
        IF(ver=0,NULL,TIMESTAMPADD(SECOND,n*10+ver,stamp)),note
    FROM (VALUES
        ROW(4,'Subject','GL-01','APPROVED',NULL,1,buyer,'材料采购与外发结算'),
        ROW(6,'Subject','GL-02','APPROVED',NULL,1,buyer,'销售应收'),
        ROW(7,'Subject','GL-03','APPROVED',NULL,1,buyer,'公司结算户'),
        ROW(10,'Receipt','RC-01','APPROVED',75,1,buyer,'面料首批，余 25 米未到'),
        ROW(11,'Quality','IQ-01','APPROVED',75,1,buyer,'全检 75 米，合格 70 米'),
        ROW(12,'Inbound','IN-01','POSTED',70,2,buyer,'按合格数入库'),
        ROW(13,'Reject','RJ-01','APPROVED',5,1,buyer,'来料色差，未入库'),
        ROW(14,'Return','RT-01','POSTED',2,2,buyer,'入库后发现布边破损'),
        ROW(15,'Hold','HD-01','APPROVED',30,1,designer,'预留大身用布，已领 20 米'),
        ROW(16,'Transit','TR-01','APPROVED',5,1,designer,'从未分摊在途余量中确认 5 米'),
        ROW(17,'Issue','IS-01','POSTED',20,2,designer,'按已审核库存抵扣单领用'),
        ROW(18,'Extra','EX-01','POSTED',1,2,designer,'额外补料，不占原用量'),
        ROW(19,'Refund','RF-01','POSTED',3,2,designer,'原领料退回，多余裁片余料'),
        ROW(20,'Receipt','RC-02','APPROVED',650,1,buyer,'纽扣首批'),
        ROW(21,'Quality','IQ-02','APPROVED',650,1,buyer,'10 粒孔距不符'),
        ROW(22,'Inbound','IN-02','POSTED',640,2,buyer,'合格纽扣入库'),
        ROW(23,'Reject','RJ-02','APPROVED',10,1,buyer,'退回孔距不符的纽扣'),
        ROW(24,'Receipt','RC-03','DRAFT',100,0,buyer,'第二批待审核，保存占用收货额度'),
        ROW(30,'Bom','BV-01','APPROVED',NULL,1,designer,'审定版，保留款号颜色尺码用料'),
        ROW(31,'Substitute','SB-01','APPROVED',1.05,1,designer,'同单位替代，按系数折算'),
        ROW(32,'Rate','PR-01','APPROVED',NULL,1,designer,'每件锁眼钉扣工价'),
        ROW(33,'Schedule','SC-01','APPROVED',80,1,designer,'缝制一组，当日产能 120 件'),
        ROW(34,'Progress','PG-01','APPROVED',60,1,designer,'已报工 60 件，2 件返修'),
        ROW(35,'Outsource','OS-01','APPROVED',40,1,designer,'第一批外发 40 件'),
        ROW(36,'Accept','AC-01','APPROVED',20,1,designer,'首批验收 20 件，合格 19 件'),
        ROW(37,'Settlement','ST-01','POSTED',50,2,buyer,'面料首批结算 50 米'),
        ROW(38,'Payment','PY-01','POSTED',NULL,2,buyer,'内部登记首款 700，余 400'),
        ROW(39,'Settlement','ST-02','POSTED',19,2,designer,'按外发验收合格数结算'),
        ROW(40,'Payment','PY-02','REVERSED',NULL,3,designer,'冲销示例，外发应付款未核销')
    ) AS docs(n,k,label,stage,qty,ver,actor,note);

    -- 收发、台账和客户关联共用基础档案的固定主键。
    SELECT id INTO root_warehouse FROM basic_warehouse WHERE parent_id IS NULL AND deleted=0 FOR UPDATE;
    IF root_warehouse IS NULL THEN
        SIGNAL SQLSTATE '45000' SET MESSAGE_TEXT='请先安装仓库档案根节点';
    END IF;
    SELECT COALESCE(MAX(sort_order),0) INTO last_warehouse_order FROM basic_warehouse WHERE parent_id=root_warehouse AND deleted=0;
    INSERT INTO basic_warehouse(id,parent_id,sort_order,code,name,type,company_id,customer_id,remark,create_by,create_time)
    VALUES (s+1,root_warehouse,last_warehouse_order+1,'DEMO-WMS-WH-01','DEMO · 备料仓',9,company,NULL,'集中收货，按物料分区',buyer,stamp),
           (s+5,root_warehouse,last_warehouse_order+2,'DEMO-WMS-WH-02','DEMO · 秋岚服饰 · 成品仓',1,company,cust,'秋岚服饰专用成品仓',designer,stamp);
    INSERT INTO basic_location(id,warehouse_id,code,name,natural_code_key,create_by,create_time)
    VALUES (s+2,s+1,'DEMO-WMS-BN-01','A-01-01',CONCAT('DEMO-WMS-BN-',LPAD('01',50,'0')),buyer,stamp),
           (s+8,s+1,'DEMO-WMS-BN-02','B-01-01',CONCAT('DEMO-WMS-BN-',LPAD('02',50,'0')),buyer,stamp);
    UPDATE supply_record SET category=IF(id=s+4,'负债','资产'),
        name=CASE WHEN id=s+4 THEN 'DEMO · 应付账款' WHEN id=s+6 THEN 'DEMO · 应收账款' ELSE 'DEMO · 银行存款' END
    WHERE id IN (s+4,s+6,s+7);

    UPDATE supply_record r JOIN trade_order_line l ON l.id=IF(r.id BETWEEN s+20 AND s+24,mo+12,mo+11)
    SET r.purchase_id=l.id,r.purchase_order_id=l.order_id,r.material_id=l.item_id,r.spec=l.spec,r.color=l.color_code,
        r.unit=l.unit_name,r.unit_cost=l.price,r.currency_id=cur_id,r.party_id=860723000000613,
        r.warehouse_id=IF(r.kind='Transit',NULL,s+1),
        r.bin_id=CASE WHEN r.id=s+22 THEN s+8 WHEN r.id IN (s+12,s+14,s+15,s+17,s+18,s+19,s+37,s+38) THEN s+2 END,
        r.batch=CASE WHEN r.id=s+24 THEN 'DEMO-K02' WHEN r.id BETWEEN s+20 AND s+23 THEN 'DEMO-K01'
            WHEN r.kind<>'Transit' THEN 'DEMO-M01' END,
        r.lot_id=CASE WHEN r.id=s+22 THEN s+22 WHEN r.id IN (s+12,s+14,s+15,s+17,s+18,s+19) THEN s+12 END,
        r.source_id=CASE WHEN r.id IN (s+11,s+12,s+21,s+22,s+38) THEN r.id-1 WHEN r.id IN (s+13,s+19,s+23) THEN r.id-2
            WHEN r.id IN (s+14,s+15,s+17,s+18,s+37) THEN s+12 END
    WHERE r.id BETWEEN s+10 AND s+24 OR r.id IN (s+37,s+38);
    UPDATE supply_record SET rejected=IF(id=s+11,5,10),defect=IF(id=s+11,'色差','孔距偏差') WHERE id IN (s+11,s+21);
    UPDATE supply_record SET order_id=mo,bom_id=mo+20,style_line_id=mo+10,
        reservation_id=IF(id=s+17,s+15,NULL) WHERE id IN (s+15,s+16,s+17,s+19);
    UPDATE supply_record SET order_id=mo,production_id=mo+10,style_id=style,reason='试裁损耗' WHERE id=s+18;

    -- 与 SupplyService.snapshot 的字段、顺序和字符串类型一致。
    UPDATE supply_record SET style_id=style,name='DEMO · 秋岚夹克 V1',
        revision=(SELECT JSON_ARRAYAGG(JSON_OBJECT(
            'materialId',CAST(m.material_id AS CHAR),'quantity',CAST(m.quantity AS CHAR),
            'unitName',COALESCE(m.snapshot->>'$.processUnit',''),'specName',COALESCE(m.spec_name,''),
            'colorNumber',COALESCE(m.color_number,''),'styleColor',COALESCE(m.style_color,''),
            'styleSize',COALESCE(m.style_size,''),'usageName',COALESCE(m.usage_name,''),
            'lossRate',COALESCE(CAST(m.loss_rate AS CHAR),'')
        )) OVER (ORDER BY m.sort_order,m.id ROWS BETWEEN UNBOUNDED PRECEDING AND UNBOUNDED FOLLOWING)
        FROM product_item_material m WHERE m.item_id=style AND m.deleted=0 LIMIT 1)
    WHERE id=s+30;
    UPDATE supply_record SET style_id=style,source_id=s+30,original_id=cloth,material_id=860723000000709 WHERE id=s+31;
    UPDATE supply_record SET factory_id=factory,
        process_id=IF(id IN (s+33,s+34),NULL,860724000003016),
        style_id=IF(id=s+32,NULL,style),order_id=IF(id=s+32,NULL,mo),
        production_id=IF(id IN (s+33,s+34,s+35,s+36),mo+10,NULL),
        source_id=CASE WHEN id=s+34 THEN s+33 WHEN id=s+35 THEN s+32 WHEN id=s+36 THEN s+35
            WHEN id=s+39 THEN s+36 WHEN id=s+40 THEN s+39 END,
        price=IF(id IN (s+32,s+35,s+36,s+39),5.20,NULL),
        amount=CASE WHEN id=s+35 THEN 40*5.20 WHEN id IN (s+36,s+39,s+40) THEN 19*5.20 END,
        rejected=CASE WHEN id=s+34 THEN 2 WHEN id=s+36 THEN 1 END
    WHERE id BETWEEN s+32 AND s+36 OR id IN (s+39,s+40);
    UPDATE supply_record SET line_id=860723000000631,capacity=120 WHERE id=s+33;
    UPDATE supply_record SET due_date=DATE(stamp)+INTERVAL 5 DAY WHERE id=s+35;
    UPDATE supply_record SET subject_id=s+4 WHERE id IN (s+37,s+39);
    UPDATE supply_record SET price=22,amount=50*22 WHERE id=s+37;
    UPDATE supply_record SET account_id=860724000002010,amount=IF(id=s+38,700,19*5.20) WHERE id IN (s+38,s+40);

    -- 单据版本从 0 起，库存只在入退库、领补退料过账时变化。付款冲销没有实物流水。
    INSERT INTO supply_event(id,record_id,record_version,action_name,lot_id,delta,operator_id,event_time)
    SELECT s+100+(r.id-s)*4+step,r.id,step,IF(r.status='VOID' AND step=1,'void',act),r.lot_id,
        CASE WHEN step=2 AND r.kind IN ('Inbound','Refund') THEN r.quantity
             WHEN step=2 AND r.kind IN ('Return','Issue','Extra') THEN -r.quantity ELSE 0 END,
        r.create_by,TIMESTAMPADD(SECOND,step,r.create_time)
    FROM supply_record r JOIN (VALUES ROW(0,'add'),ROW(1,'approve'),ROW(2,'post'),ROW(3,'reverse')) AS steps(step,act)
        ON step<=r.version WHERE r.id BETWEEN s+1 AND s+40;

    IF (SELECT COUNT(*) FROM supply_event WHERE record_id BETWEEN s+1 AND s+40)<>68
        OR (SELECT COUNT(DISTINCT kind) FROM supply_record WHERE id BETWEEN s+1 AND s+40)<>20
        OR (SELECT COALESCE(SUM(delta),0) FROM supply_event WHERE lot_id=s+12)<>50
        OR (SELECT COALESCE(SUM(delta),0) FROM supply_event WHERE lot_id=s+22)<>640 THEN
        SIGNAL SQLSTATE '45000' SET MESSAGE_TEXT='演示单据版本或实存校验失败，已取消本组写入';
    END IF;
    INSERT INTO config(id,config_name,config_key,config_value,remark,create_by,create_time)
    VALUES (s+599,'DEMO · 仓储、生产与结算样本版本','demo.execution.1224','20261224.22','仅识别样本',designer,NOW());
    COMMIT;
    SELECT '已补充 DEMO-WMS 库存、生产、结算样本，可执行 demo-check.sql 复核' AS result;
END$$
DELIMITER ;
CALL demo_execution_1224();
DROP PROCEDURE demo_execution_1224;

-- 供货分类独立段。仅供已完成 V20261229.129 的本机隔离演示副本，依赖原始 demo.archive.v7。
-- 先核对备份和目标库，停写并关闭外发与自动任务。已有演示库只选本段，用同一连接执行，遇错即停。
-- 过程 DDL 独立提交。若执行中断，先核实事务结果及 SHOW CREATE PROCEDURE，勿直接删除重名过程。
-- 使用原演示保留号段末尾的 9901 至 9906。只新增 2 个规范分类及 4 条对应，不产生供方、评分或授权。
SET NAMES utf8mb4;
DELIMITER $$
CREATE PROCEDURE demo_srm_directory_20261229()
SQL SECURITY INVOKER
seed: BEGIN
    DECLARE designer BIGINT UNSIGNED DEFAULT 860723000000030;
    DECLARE fabric BIGINT UNSIGNED DEFAULT 860723000009901;
    DECLARE accessory BIGINT UNSIGNED DEFAULT 860723000009902;
    DECLARE stamp DATETIME DEFAULT CURRENT_TIMESTAMP;
    DECLARE EXIT HANDLER FOR SQLEXCEPTION BEGIN ROLLBACK; RESIGNAL; END;

    IF (SELECT COUNT(*) FROM information_schema.tables WHERE table_schema=DATABASE()
            AND table_name IN ('partner_srm_category','partner_srm_category_node','partner_srm_relation')
            AND engine='InnoDB')<>3
        OR NOT EXISTS (SELECT 1 FROM menu WHERE menu_no='SRM_DIRECTORY' AND deleted=0) THEN
        SELECT '未安装供应商管理目录及菜单，跳过供货分类样本' AS result;
        LEAVE seed;
    END IF;

    START TRANSACTION;
    IF NOT EXISTS (SELECT 1 FROM config WHERE id=860723000000001 AND config_key='demo.archive.v7'
            AND config_value='20261223.07' AND deleted=0)
        OR NOT EXISTS (SELECT 1 FROM user WHERE id=designer AND username='demo.archive.1'
            AND disabled_flag=1 AND administrator_flag=0 AND deleted=0) THEN
        SIGNAL SQLSTATE '45000' SET MESSAGE_TEXT='缺少原始 DEMO 标记或停用演示人员，取消供货分类样本';
    END IF;
    -- 同时核对原节点和父级的专用键、名称、类型与有效性，禁止按名称推断旧分类。
    IF (SELECT COUNT(*) FROM material_category m
        JOIN material_category p ON p.id=m.parent_id AND p.parent_id IS NULL AND p.kind_id=m.kind_id
            AND p.deleted=0 AND p.disabled_flag=0 AND p.create_by=designer
        JOIN dict_data v ON v.id=m.kind_id AND v.deleted=0 AND v.disabled_flag=0
        JOIN dict d ON d.id=v.dict_id AND d.dict_code='material_kind' AND d.deleted=0 AND d.disabled_flag=0
        WHERE m.deleted=0 AND m.disabled_flag=0 AND m.create_by=designer
          AND (m.id,m.code,m.name,p.id,p.code,p.name,v.data_value) IN (
            (860723000000201,'DEMO-F1','DEMO · 棉布',860723000000200,'DEMO-F','DEMO · 梭织面料','面料'),
            (860723000000203,'DEMO-A1','DEMO · 纽扣',860723000000202,'DEMO-A','DEMO · 车缝辅料','车缝辅料')))<>2 THEN
        SIGNAL SQLSTATE '45000' SET MESSAGE_TEXT='请核对原始 DEMO-F1、DEMO-A1 节点、父级与物料字典';
    END IF;

    -- 完整重跑只读；记录残缺、改名或已另建映射时不自动修补。业务键冲突由唯一索引阻断。
    IF EXISTS (SELECT 1 FROM partner_srm_category WHERE id IN (fabric,accessory))
        OR EXISTS (SELECT 1 FROM partner_srm_category_node WHERE category_id IN (fabric,accessory)
            OR id BETWEEN 860723000009903 AND 860723000009906) THEN
        IF (SELECT COUNT(*) FROM partner_srm_category WHERE create_by=designer AND enabled=1 AND version=0
              AND (id,code,main_name,first_name,name,importance,material_category_id) IN (
                (fabric,'DEMO-SRM-F1','面料','DEMO · 梭织面料','DEMO · 棉布',1,860723000000201),
                (accessory,'DEMO-SRM-A1','辅料','DEMO · 车缝辅料','DEMO · 纽扣',2,860723000000203)))<>2
            OR (SELECT COUNT(*) FROM partner_srm_category_node WHERE category_id IN (fabric,accessory))<>4
            OR (SELECT COUNT(*) FROM partner_srm_category_node WHERE create_by=designer AND (
                (id,category_id,material_category_id) IN ((860723000009903,fabric,860723000000201),
                    (860723000009904,accessory,860723000000203))
                OR (id,category_id,alias_name) IN ((860723000009905,fabric,'DEMO · 旧棉布'),
                    (860723000009906,accessory,'DEMO · 旧纽扣'))))<>4 THEN
            SIGNAL SQLSTATE '45000' SET MESSAGE_TEXT='供货分类样本已修改、残缺或专用键被占用，请与备份核对';
        END IF;
        COMMIT;
        SELECT '供货分类样本已存在，本次未改动' AS result;
        LEAVE seed;
    END IF;
    IF EXISTS (SELECT 1 FROM material_item i WHERE i.category_id IN (860723000000201,860723000000203)
        AND i.deleted=0 AND NOT (
            (i.supplier_id IS NULL AND (i.id,i.code,i.category_id) IN (
                (860723000000220,'DEMO-ML-01',860723000000201),(860723000000222,'DEMO-FL-01',860723000000203)))
            OR (i.id=860723000000643 AND i.code='DEMO-ML-PS' AND i.category_id=860723000000201
                AND EXISTS (SELECT 1 FROM partner_archive a WHERE a.id=i.supplier_id AND a.id=860723000000613
                    AND a.code='DEMO-PS-01' AND a.name='DEMO · 晴川纺织' AND a.archive_type=1 AND a.deleted=0))))
        OR EXISTS (SELECT 1 FROM partner_srm_relation WHERE category_id IN (fabric,accessory)) THEN
        SIGNAL SQLSTATE '45000' SET MESSAGE_TEXT='演示节点或分类已被其他资料使用，取消新增';
    END IF;

    INSERT INTO partner_srm_category(id,code,main_name,first_name,name,importance,material_category_id,create_by,create_time)
    VALUES (fabric,'DEMO-SRM-F1','面料','DEMO · 梭织面料','DEMO · 棉布',1,860723000000201,designer,stamp),
           (accessory,'DEMO-SRM-A1','辅料','DEMO · 车缝辅料','DEMO · 纽扣',2,860723000000203,designer,stamp);
    INSERT INTO partner_srm_category_node(id,category_id,material_category_id,alias_name,create_by,create_time)
    VALUES (860723000009903,fabric,860723000000201,NULL,designer,stamp),
           (860723000009904,accessory,860723000000203,NULL,designer,stamp),
           (860723000009905,fabric,NULL,'DEMO · 旧棉布',designer,stamp),
           (860723000009906,accessory,NULL,'DEMO · 旧纽扣',designer,stamp);
    COMMIT;
    SELECT '已新增供货分类 2 条、物料节点对应 2 条、别名 2 条' AS result;
END$$
DELIMITER ;
CALL demo_srm_directory_20261229();
DROP PROCEDURE demo_srm_directory_20261229;

-- 只读核对（已安装供货目录后单独选取）。首次及重复执行均应为 2 行，每行 nodes=2、preferred=1、aliases=1。
-- SELECT c.code,COUNT(n.id) AS nodes,SUM(n.material_category_id=c.material_category_id) AS preferred,
--        COUNT(n.alias_name) AS aliases
-- FROM partner_srm_category c LEFT JOIN partner_srm_category_node n ON n.category_id=c.id
-- WHERE c.id IN (860723000009901,860723000009902) AND c.code IN ('DEMO-SRM-F1','DEMO-SRM-A1')
-- GROUP BY c.id,c.code ORDER BY c.create_time DESC,c.id;

-- 自制入库、仓库规则、外协库位与在外用料须分阶段通过页面办理，不能由主脚本直接过账。
-- 仅本机隔离副本按 demo.md「外协在外与自制入库」运行 demo-stock-extension.sql。
-- V20261228.16 后按 demo.md「财务检验成品与条码价格」分阶段运行 demo-business.sql，核对见 demo-business-check.sql。
-- V20261228.30 后仅本机独立副本按 demo.md「跨模块联动」运行 demo-cross.sql，核对见 demo-cross-check.sql。
-- V20261228.41 后仅本机独立副本按 demo.md「销售送货与样衣联动」运行 demo-flow.sql，核对见 demo-flow-check.sql。
