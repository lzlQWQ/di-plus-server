-- 开放平台外部供应商接入。历史下发、本地档案两个字段均保持空值。
-- 来源应用使用 source_tenant_id = openapi:<应用 ID>，source_id 为来源档案标识。
ALTER TABLE `partner_archive`
  ADD COLUMN `external_mode` varchar(16) DEFAULT NULL COMMENT '外部供应商接入状态' AFTER `source_id`,
  ADD COLUMN `external_basis` varchar(240) DEFAULT NULL COMMENT '外部供应商状态依据' AFTER `external_mode`;
-- external_mode：DISPLAY 仅展示，MATERIAL 允许关联物料，PURCHASE 允许采购，SUSPENDED 停用，REVOKED 撤回。
