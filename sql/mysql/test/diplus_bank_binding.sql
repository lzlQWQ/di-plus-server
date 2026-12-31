-- 作者：lzl。仅限迪加测试库。逐笔核实衣智 171 原单、真实动作及分类后，按审批结果填入。
-- 每次使用独立会话，先核对停写、备份及两方向作业均已暂停。默认回滚，不授予权限，不写审核结果。
SET @bank_source=NULL, @category_source=NULL, @draft_id=NULL, @draft_version=NULL,
    @category_text=NULL, @checked_name=NULL, @category_link_id=NULL, @bank_link_id=NULL;
START TRANSACTION;
SELECT id, version, approved, JSON_LENGTH(actions) AS action_count
FROM product_pattern WHERE id=@draft_id AND kind='BANK' AND deleted=0 FOR UPDATE;

-- 分类对照可以复用；冲突由唯一约束拒绝，不能覆盖其他关联。
INSERT INTO archive_sync_link(id,source_system,source_scope,local_scope,kind,source_key,local_key)
SELECT @category_link_id,'YIZHI','171','di_plus','product_pattern_category',CAST(@category_source AS CHAR),p.category
FROM product_pattern p
LEFT JOIN archive_sync_link c ON c.kind='product_pattern_category' AND c.local_scope='di_plus'
    AND c.source_system='YIZHI' AND c.source_scope='171'
    AND c.source_key=CAST(@category_source AS CHAR) AND BINARY c.local_key=BINARY p.category
WHERE DATABASE()='di_plus_coop_qa' AND p.id=@draft_id AND p.kind='BANK' AND p.deleted=0 AND p.approved=0
  AND p.version=@draft_version AND BINARY p.name=BINARY @checked_name AND BINARY p.category=BINARY @category_text
  AND TRIM(p.category)<>'' AND JSON_LENGTH(p.actions)>0 AND @category_source>0 AND @category_link_id>0
  AND c.id IS NULL;
INSERT INTO archive_sync_link(id,source_system,source_scope,local_scope,kind,source_key,local_key)
SELECT @bank_link_id,'YIZHI','171','di_plus','product_pattern',CAST(@bank_source AS CHAR),CAST(p.id AS CHAR)
FROM product_pattern p JOIN archive_sync_link c ON c.local_scope='di_plus' AND c.kind='product_pattern_category'
    AND c.source_key=CAST(@category_source AS CHAR) AND BINARY c.local_key=BINARY p.category
WHERE DATABASE()='di_plus_coop_qa' AND p.id=@draft_id AND p.kind='BANK' AND p.deleted=0 AND p.approved=0
  AND p.version=@draft_version AND BINARY p.name=BINARY @checked_name AND BINARY p.category=BINARY @category_text
  AND JSON_LENGTH(p.actions)>0 AND @bank_source>0 AND @bank_link_id>0;
SELECT ROW_COUNT() AS new_bank_links;
-- 必须恰好新增一条工艺库对照。正式提交须另行审核确认完整参数和提交语句。
ROLLBACK;
