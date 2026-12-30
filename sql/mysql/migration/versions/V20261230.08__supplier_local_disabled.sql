-- 适用于完成 V20261230.07 的主库，先暂停档案、准入和外部同步写入并备份。
-- 一次性增量。结构变更自动提交，已存在同名列时不得重放。
ALTER TABLE `partner_archive`
  ADD COLUMN `local_disabled` tinyint unsigned NOT NULL DEFAULT 0 COMMENT '外部供应商本地停用标记' AFTER `external_basis`;
-- local_disabled：0 无本地停用，1 本地已停用或清退。

-- 只对有效外部接入供应商回填。仅因展示、来源暂停或撤回而停用，不推断为本地停用。
-- 旧本地档、历史下发档、加工厂和已删除档保留默认值。原启停、版本、来源和授权不变。
UPDATE `partner_archive` a
LEFT JOIN `partner_srm_profile` p ON p.`archive_id` = a.`id`
SET a.`local_disabled` = 1
WHERE a.`archive_type` = 1
  AND a.`deleted` = 0
  AND a.`external_mode` IS NOT NULL
  AND a.`local_disabled` = 0
  AND ((a.`external_mode` IN ('MATERIAL', 'PURCHASE') AND a.`status` = 0) OR p.`exited` = 1);
