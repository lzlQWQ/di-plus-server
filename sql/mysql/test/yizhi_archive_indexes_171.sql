-- 作者：lzl。仅对衣智测试库 cy 的租户 171 生效，按启用领域逐表核对并审核后再执行。
-- 新唯一索引的末列在其他租户为 NULL。替换普通索引时保留前缀及名称。
-- 物料涵盖面料和辅料，部门与外厂共享企业编码。
ALTER TABLE cy.ba_mate
  DROP INDEX idx_code_tenant_id,
  ADD UNIQUE KEY idx_code_tenant_id (code, tenant_id, (IF(tenant_id = 171, 1, NULL)));

ALTER TABLE cy.ba_depot
  DROP INDEX idx_code_tenant_id,
  ADD UNIQUE KEY idx_code_tenant_id (code, tenant_id, (IF(tenant_id = 171, 1, NULL)));

ALTER TABLE cy.ba_brand
  ADD UNIQUE KEY uk_archive_171 (tenant_id, code, (IF(tenant_id = 171, 1, NULL)));

ALTER TABLE cy.ba_delivery_address
  ADD UNIQUE KEY uk_archive_171 (tenant_id, code, (IF(tenant_id = 171, 1, NULL)));

ALTER TABLE cy.ba_delivery_company
  ADD UNIQUE KEY uk_archive_171 (tenant_id, code, (IF(tenant_id = 171, 1, NULL)));

ALTER TABLE cy.ba_item_catgory
  DROP INDEX idx_code_tenant_id,
  ADD UNIQUE KEY idx_code_tenant_id (code, tenant_id, (IF(tenant_id = 171, 1, NULL)));

ALTER TABLE cy.ba_size_part_category
  DROP INDEX idx_tenant_code,
  ADD UNIQUE KEY idx_tenant_code (tenant_id, code, (IF(tenant_id = 171, 1, NULL)));
