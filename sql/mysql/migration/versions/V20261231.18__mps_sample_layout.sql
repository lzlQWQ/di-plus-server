-- 主线 V20261231.18，依赖 V20261231.17。升级前暂停页面发布、样衣业务及授权写入。
-- 按 sql/mysql/README.md 复核备份和 checks/制单样衣账布局_核对.sql。只插入一份独立空布局，不复制生产制单配置。
-- 同一严格模式连接执行一次。只接受新增 1 行，出错停止并回滚，结果不明先回读，不得重放。
START TRANSACTION;
SET @support_page_design_id = (SELECT COALESCE(MAX(id), 0) FROM support_page_design);
SET @support_page_design_id = @support_page_design_id + 1;
INSERT INTO support_page_design(id,resource_code,layout_text)
VALUES (@support_page_design_id,'mpsSample','{"fields":[],"actions":[]}');
COMMIT;
