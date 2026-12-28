-- V20261228.50 依赖 .49。仅初始化五张独立布局。采购进度复用来源，物料月结为只读报表。
-- 同一连接执行，若主键或资源码已占用立即停止、回滚，不替换已有布局。
START TRANSACTION;
SET @support_page_design_id = (SELECT COALESCE(MAX(id), 0) FROM support_page_design);
SET @support_page_design_id = @support_page_design_id + 1;
INSERT INTO support_page_design(id,resource_code,layout_text)
VALUES (@support_page_design_id,'mpsOrder','{"fields":[],"actions":[]}');
SET @support_page_design_id = @support_page_design_id + 1;
INSERT INTO support_page_design(id,resource_code,layout_text)
VALUES (@support_page_design_id,'noticeFabric','{"fields":[],"actions":[]}');
SET @support_page_design_id = @support_page_design_id + 1;
INSERT INTO support_page_design(id,resource_code,layout_text)
VALUES (@support_page_design_id,'noticeAccessory','{"fields":[],"actions":[]}');
SET @support_page_design_id = @support_page_design_id + 1;
INSERT INTO support_page_design(id,resource_code,layout_text)
VALUES (@support_page_design_id,'financePrepayment','{"fields":[],"actions":[]}');
SET @support_page_design_id = @support_page_design_id + 1;
INSERT INTO support_page_design(id,resource_code,layout_text)
VALUES (@support_page_design_id,'workday','{"fields":[],"actions":[]}');
COMMIT;
