-- V20261228.16 依赖 V20261228.15，初始化 6 种财务、3 种库存和 2 种检验单布局，不授予权限。
-- 条码与价格读取款号动态字段，月结只读，无独立布局。停写后同一连接执行，遇冲突停止并回滚。
START TRANSACTION;
SET @support_page_design_id = (SELECT COALESCE(MAX(id), 0) FROM support_page_design);
SET @support_page_design_id = @support_page_design_id + 1;
INSERT INTO support_page_design(id,resource_code,layout_text)
VALUES (@support_page_design_id,'financePayableopening','{"fields":[],"actions":[]}');
SET @support_page_design_id = @support_page_design_id + 1;
INSERT INTO support_page_design(id,resource_code,layout_text)
VALUES (@support_page_design_id,'financePayableadjust','{"fields":[],"actions":[]}');
SET @support_page_design_id = @support_page_design_id + 1;
INSERT INTO support_page_design(id,resource_code,layout_text)
VALUES (@support_page_design_id,'financePayableexpense','{"fields":[],"actions":[]}');
SET @support_page_design_id = @support_page_design_id + 1;
INSERT INTO support_page_design(id,resource_code,layout_text)
VALUES (@support_page_design_id,'financeReceivableopening','{"fields":[],"actions":[]}');
SET @support_page_design_id = @support_page_design_id + 1;
INSERT INTO support_page_design(id,resource_code,layout_text)
VALUES (@support_page_design_id,'financeAdvance','{"fields":[],"actions":[]}');
SET @support_page_design_id = @support_page_design_id + 1;
INSERT INTO support_page_design(id,resource_code,layout_text)
VALUES (@support_page_design_id,'financeReceivableadjust','{"fields":[],"actions":[]}');
SET @support_page_design_id = @support_page_design_id + 1;
INSERT INTO support_page_design(id,resource_code,layout_text)
VALUES (@support_page_design_id,'stockFactoryreject','{"fields":[],"actions":[]}');
SET @support_page_design_id = @support_page_design_id + 1;
INSERT INTO support_page_design(id,resource_code,layout_text)
VALUES (@support_page_design_id,'stockAllocate','{"fields":[],"actions":[]}');
SET @support_page_design_id = @support_page_design_id + 1;
INSERT INTO support_page_design(id,resource_code,layout_text)
VALUES (@support_page_design_id,'stockSalereturn','{"fields":[],"actions":[]}');
SET @support_page_design_id = @support_page_design_id + 1;
INSERT INTO support_page_design(id,resource_code,layout_text)
VALUES (@support_page_design_id,'supplyFabricQuality','{"fields":[],"actions":[]}');
SET @support_page_design_id = @support_page_design_id + 1;
INSERT INTO support_page_design(id,resource_code,layout_text)
VALUES (@support_page_design_id,'supplyAccessoryQuality','{"fields":[],"actions":[]}');
COMMIT;
