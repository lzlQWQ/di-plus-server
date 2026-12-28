-- V20261228.09 依赖 V20261228.08，初始化四个可编辑页面。只读台账不另建布局。
-- 停写并使用同一连接执行，布局资源冲突报错即停。
START TRANSACTION;
SET @support_page_design_id = (SELECT COALESCE(MAX(id), 0) FROM support_page_design);
SET @support_page_design_id = @support_page_design_id + 1;
INSERT INTO support_page_design(id,resource_code,layout_text)
VALUES (@support_page_design_id,'cooperationRefund','{"fields":[],"actions":[]}');
SET @support_page_design_id = @support_page_design_id + 1;
INSERT INTO support_page_design(id,resource_code,layout_text)
VALUES (@support_page_design_id,'cooperationConsume','{"fields":[],"actions":[]}');
SET @support_page_design_id = @support_page_design_id + 1;
INSERT INTO support_page_design(id,resource_code,layout_text)
VALUES (@support_page_design_id,'stockSelfin','{"fields":[],"actions":[]}');
SET @support_page_design_id = @support_page_design_id + 1;
INSERT INTO support_page_design(id,resource_code,layout_text)
VALUES (@support_page_design_id,'basicWarehouseRule','{"fields":[],"actions":[]}');
COMMIT;
