-- 仓库档案 · 页面、20 项操作和关联手册（前置：仓库五表和固定根已就绪）
-- 作者：lzl
-- 暂停菜单和帮助文档维护；检查与写入同在一个过程内，冲突或任一写入失败均回滚。
-- 仅清理仓库菜单安装中断后遗留的过程。
DROP PROCEDURE IF EXISTS di_plus_warehouse_menu_20261224_04;
DROP PROCEDURE IF EXISTS di_plus_warehouse_menu_20261224_17;

DELIMITER $$
CREATE PROCEDURE di_plus_warehouse_menu_20261224_17()
BEGIN
    DECLARE v_parent_no VARCHAR(50);
    DECLARE v_parent_id BIGINT UNSIGNED;
    DECLARE EXIT HANDLER FOR SQLEXCEPTION
    BEGIN
        ROLLBACK;
        RESIGNAL;
    END;

    START TRANSACTION;
    -- 只在没有基础档案编号时复用档案目录。禁用或已删除的编号仍计入检查。
    IF EXISTS (SELECT 1 FROM menu WHERE menu_no = 'BASIC_ROOT') THEN
        SET v_parent_no = 'BASIC_ROOT';
    ELSE
        SET v_parent_no = 'ARCHIVE_ROOT';
    END IF;
    IF (SELECT COUNT(*) FROM menu WHERE menu_no = v_parent_no) <> 1 THEN
        SIGNAL SQLSTATE '45000' SET MESSAGE_TEXT = '仓库档案上级目录缺失或重复，请核对 BASIC_ROOT、ARCHIVE_ROOT';
    END IF;
    SET v_parent_id = (SELECT id FROM menu WHERE menu_no = v_parent_no AND menu_type = 1 AND disabled_flag = 0 AND deleted = 0);
    IF v_parent_id IS NULL THEN
        SIGNAL SQLSTATE '45000' SET MESSAGE_TEXT = '仓库档案上级目录已删除、已禁用或不是目录';
    END IF;
    IF EXISTS (
        SELECT 1 FROM menu
        WHERE menu_no = 'BASIC_WAREHOUSE'
           OR path = '/business/basic/warehouse/list'
           OR component = '/business/basic/warehouse/list.vue'
           OR api_perms LIKE 'basic:warehouse:%' OR web_perms LIKE 'basic:warehouse:%'
           OR api_perms LIKE 'basic:location:%' OR web_perms LIKE 'basic:location:%'
    ) THEN
        SIGNAL SQLSTATE '45000' SET MESSAGE_TEXT = '仓库档案菜单、路由、组件或仓库和库位权限已存在，请核对升级记录';
    END IF;
    IF (SELECT COUNT(*) FROM basic_warehouse WHERE active_root = 1 AND code = 'Warehouse') <> 1 THEN
        SIGNAL SQLSTATE '45000' SET MESSAGE_TEXT = '请先核对仓库档案表结构和固定根';
    END IF;

    SET @menu_id = (SELECT COALESCE(MAX(id), 0) FROM menu);
    SET @menu_id = @menu_id + 1;
    INSERT INTO menu (id, menu_no, menu_name, menu_type, parent_id, sort, path, component, perms_type, icon)
    VALUES (@menu_id, 'BASIC_WAREHOUSE', '仓库档案', 2, v_parent_id, 8, '/business/basic/warehouse/list', '/business/basic/warehouse/list.vue', 1, 'HomeOutlined');
    SET @warehouse_page = @menu_id;

    -- 仓库操作
    SET @menu_id = @menu_id + 1;
    INSERT INTO menu (id, menu_name, menu_type, parent_id, sort, perms_type, api_perms, web_perms, context_menu_id)
    VALUES (@menu_id, '仓库查询', 3, @warehouse_page, 1, 1, 'basic:warehouse:query', 'basic:warehouse:query', @warehouse_page);
    SET @menu_id = @menu_id + 1;
    INSERT INTO menu (id, menu_name, menu_type, parent_id, sort, perms_type, api_perms, web_perms, context_menu_id)
    VALUES (@menu_id, '仓库新增', 3, @warehouse_page, 2, 1, 'basic:warehouse:add', 'basic:warehouse:add', @warehouse_page);
    SET @menu_id = @menu_id + 1;
    INSERT INTO menu (id, menu_name, menu_type, parent_id, sort, perms_type, api_perms, web_perms, context_menu_id)
    VALUES (@menu_id, '仓库修改', 3, @warehouse_page, 3, 1, 'basic:warehouse:update', 'basic:warehouse:update', @warehouse_page);
    SET @menu_id = @menu_id + 1;
    INSERT INTO menu (id, menu_name, menu_type, parent_id, sort, perms_type, api_perms, web_perms, context_menu_id)
    VALUES (@menu_id, '仓库删除', 3, @warehouse_page, 4, 1, 'basic:warehouse:delete', 'basic:warehouse:delete', @warehouse_page);
    SET @menu_id = @menu_id + 1;
    INSERT INTO menu (id, menu_name, menu_type, parent_id, sort, perms_type, api_perms, web_perms, context_menu_id)
    VALUES (@menu_id, '仓库移动', 3, @warehouse_page, 5, 1, 'basic:warehouse:move', 'basic:warehouse:move', @warehouse_page);
    SET @menu_id = @menu_id + 1;
    INSERT INTO menu (id, menu_name, menu_type, parent_id, sort, perms_type, api_perms, web_perms, context_menu_id)
    VALUES (@menu_id, '仓库上移', 3, @warehouse_page, 6, 1, 'basic:warehouse:up', 'basic:warehouse:up', @warehouse_page);
    SET @menu_id = @menu_id + 1;
    INSERT INTO menu (id, menu_name, menu_type, parent_id, sort, perms_type, api_perms, web_perms, context_menu_id)
    VALUES (@menu_id, '仓库下移', 3, @warehouse_page, 7, 1, 'basic:warehouse:down', 'basic:warehouse:down', @warehouse_page);
    SET @menu_id = @menu_id + 1;
    INSERT INTO menu (id, menu_name, menu_type, parent_id, sort, perms_type, api_perms, web_perms, context_menu_id)
    VALUES (@menu_id, '仓库导入', 3, @warehouse_page, 8, 1, 'basic:warehouse:import', 'basic:warehouse:import', @warehouse_page);
    SET @menu_id = @menu_id + 1;
    INSERT INTO menu (id, menu_name, menu_type, parent_id, sort, perms_type, api_perms, web_perms, context_menu_id)
    VALUES (@menu_id, '仓库导出', 3, @warehouse_page, 9, 1, 'basic:warehouse:export', 'basic:warehouse:export', @warehouse_page);
    SET @menu_id = @menu_id + 1;
    INSERT INTO menu (id, menu_name, menu_type, parent_id, sort, perms_type, api_perms, web_perms, context_menu_id)
    VALUES (@menu_id, '操作手册', 3, @warehouse_page, 10, 1, 'basic:warehouse:manual', 'basic:warehouse:manual', @warehouse_page);

    -- 库位操作
    SET @menu_id = @menu_id + 1;
    INSERT INTO menu (id, menu_name, menu_type, parent_id, sort, perms_type, api_perms, web_perms, context_menu_id)
    VALUES (@menu_id, '库位查询', 3, @warehouse_page, 11, 1, 'basic:location:query', 'basic:location:query', @warehouse_page);
    SET @menu_id = @menu_id + 1;
    INSERT INTO menu (id, menu_name, menu_type, parent_id, sort, perms_type, api_perms, web_perms, context_menu_id)
    VALUES (@menu_id, '库位新增', 3, @warehouse_page, 12, 1, 'basic:location:add', 'basic:location:add', @warehouse_page);
    SET @menu_id = @menu_id + 1;
    INSERT INTO menu (id, menu_name, menu_type, parent_id, sort, perms_type, api_perms, web_perms, context_menu_id)
    VALUES (@menu_id, '库位修改', 3, @warehouse_page, 13, 1, 'basic:location:update', 'basic:location:update', @warehouse_page);
    SET @menu_id = @menu_id + 1;
    INSERT INTO menu (id, menu_name, menu_type, parent_id, sort, perms_type, api_perms, web_perms, context_menu_id)
    VALUES (@menu_id, '库位删除', 3, @warehouse_page, 14, 1, 'basic:location:delete', 'basic:location:delete', @warehouse_page);
    SET @menu_id = @menu_id + 1;
    INSERT INTO menu (id, menu_name, menu_type, parent_id, sort, perms_type, api_perms, web_perms, context_menu_id)
    VALUES (@menu_id, '库位移动', 3, @warehouse_page, 15, 1, 'basic:location:move', 'basic:location:move', @warehouse_page);
    SET @menu_id = @menu_id + 1;
    INSERT INTO menu (id, menu_name, menu_type, parent_id, sort, perms_type, api_perms, web_perms, context_menu_id)
    VALUES (@menu_id, '库位批量启用', 3, @warehouse_page, 16, 1, 'basic:location:enable', 'basic:location:enable', @warehouse_page);
    SET @menu_id = @menu_id + 1;
    INSERT INTO menu (id, menu_name, menu_type, parent_id, sort, perms_type, api_perms, web_perms, context_menu_id)
    VALUES (@menu_id, '库位批量停用', 3, @warehouse_page, 17, 1, 'basic:location:disable', 'basic:location:disable', @warehouse_page);
    SET @menu_id = @menu_id + 1;
    INSERT INTO menu (id, menu_name, menu_type, parent_id, sort, perms_type, api_perms, web_perms, context_menu_id)
    VALUES (@menu_id, '库位批量设置空箱', 3, @warehouse_page, 18, 1, 'basic:location:emptyBox', 'basic:location:emptyBox', @warehouse_page);
    SET @menu_id = @menu_id + 1;
    INSERT INTO menu (id, menu_name, menu_type, parent_id, sort, perms_type, api_perms, web_perms, context_menu_id)
    VALUES (@menu_id, '库位导入', 3, @warehouse_page, 19, 1, 'basic:location:import', 'basic:location:import', @warehouse_page);
    SET @menu_id = @menu_id + 1;
    INSERT INTO menu (id, menu_name, menu_type, parent_id, sort, perms_type, api_perms, web_perms, context_menu_id)
    VALUES (@menu_id, '库位导出', 3, @warehouse_page, 20, 1, 'basic:location:export', 'basic:location:export', @warehouse_page);

    -- 仅复用同名有效顶级手册目录，不覆盖原有内容。
    SET @catalog_id = (SELECT id FROM help_doc_catalog WHERE parent_id = 0 AND name = '仓库档案' AND deleted = 0);
    IF @catalog_id IS NULL THEN
        SET @catalog_id = (SELECT COALESCE(MAX(id), 0) FROM help_doc_catalog);
        SET @catalog_id = @catalog_id + 1;
        INSERT INTO help_doc_catalog (id, name, parent_id) VALUES (@catalog_id, '仓库档案', 0);
    END IF;

    SET @doc_title = '仓库与库位操作手册';
    SET @build_warehouse = '建仓：选中「仓库【Warehouse】」新建顶级仓，或选中启用的仓库新建下级仓。填写名称，编码留空时系统自动生成，自动编码不能修改。保存后看不到新仓时，请管理员核对仓库查询范围。';
    SET @build_location = '建库位：单击启用的仓库，在右侧新增库位。填写名称并保存，可继续在同一仓库建位。双击仓库或库位可查看详情。库位的物料选择用于关联辅料，按规格和颜色指定货位请到面辅料档案。';
    SET @imports = '导入：从对应区域下载模板，每批最多 1000 行。新建顶级仓的上级编码填 Warehouse。已有仓库只能更新名称；看不到上级关系或上级编码时留空上级编码，否则填原上级编码。库位须填写相互匹配的仓库编码和名称。发现错误时整批不保存，按行号修正后整批重传。';
    SET @move = '移动：左侧移动整个仓库分支，不能移到自身或下级；上移、下移只交换相邻同级仓库。右侧勾选库位后可移入其他启用仓库。被选为调入库位的，须先解除引用。';
    SET @batch = '批量操作：勾选当前仓库的库位，选择启用、停用或设置空箱为是或否。任一项校验失败时整批不改。遇到超时或断网，请先刷新核对结果，不要直接重复提交。';

    SET @help_doc_id = (SELECT COALESCE(MAX(id), 0) FROM help_doc);
    SET @help_doc_id = @help_doc_id + 1;
    INSERT INTO help_doc (id, help_doc_catalog_id, title, content_text, content_html, author)
    VALUES (@help_doc_id, @catalog_id, @doc_title,
            CONCAT_WS(CHAR(10), @build_warehouse, @build_location, @imports, @move, @batch),
            CONCAT('<p>', CONCAT_WS('</p><p>', @build_warehouse, @build_location, @imports, @move, @batch), '</p>'), 'lzl');

    SET @help_doc_relation_id = (SELECT COALESCE(MAX(id), 0) FROM help_doc_relation);
    SET @help_doc_relation_id = @help_doc_relation_id + 1;
    INSERT INTO help_doc_relation (id, relation_id, relation_name, help_doc_id)
    VALUES (@help_doc_relation_id, @warehouse_page, '仓库档案', @help_doc_id);
    COMMIT;
END$$
DELIMITER ;

CALL di_plus_warehouse_menu_20261224_17();
DROP PROCEDURE di_plus_warehouse_menu_20261224_17;
