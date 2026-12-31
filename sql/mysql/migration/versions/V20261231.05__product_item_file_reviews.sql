-- 款号资料行审核，依赖 V20261229.17、V20261229.33 及 V20261231.04。存量库仅补一次。
-- 先单独执行以下两项只读核对。第一项须零行，若有结果请停止并按备份核对真实文件归属和正文。
-- 禁止通过去重、重排或猜测文件归属消除差异。处理现存异常后须重查。不得在未停写时整份执行。
WITH attachment_values AS (
    SELECT t.id AS item_id, v.file_key,
           CASE WHEN v.file_key REGEXP '^[1-9][0-9]{0,18}$'
                   AND (CHAR_LENGTH(v.file_key)<19 OR v.file_key<='9223372036854775807')
                THEN CAST(v.file_key AS UNSIGNED) END AS file_id
    FROM product_item_tech t
    JOIN product_item p ON p.id=t.id AND p.deleted=0
    JOIN JSON_TABLE(IF(JSON_TYPE(t.attachments)='ARRAY',t.attachments,JSON_ARRAY()), '$[*]'
        COLUMNS(file_key VARCHAR(128) PATH '$' NULL ON ERROR)) v ON TRUE
), issues AS (
    SELECT t.id AS item_id, NULL AS file_id, '附件正文不是数组或款号缺失' AS problem
    FROM product_item_tech t LEFT JOIN product_item p ON p.id=t.id
    WHERE t.attachments IS NOT NULL AND JSON_TYPE(t.attachments)<>'NULL'
      AND (p.id IS NULL OR (p.deleted=0 AND JSON_TYPE(t.attachments)<>'ARRAY'))
    UNION ALL
    SELECT r.item_id, r.file_id, '附件主键无效或重复'
    FROM attachment_values r GROUP BY r.item_id,r.file_id HAVING r.file_id IS NULL OR COUNT(*)>1
    UNION ALL
    SELECT r.item_id, r.file_id, '附件正文没有有效绑定'
    FROM attachment_values r LEFT JOIN product_item_attachment a
        ON a.item_id=r.item_id AND a.file_id=r.file_id AND a.deleted=0
    WHERE r.file_id IS NOT NULL AND a.file_id IS NULL
    UNION ALL
    SELECT a.item_id, a.file_id, '附件绑定缺少款号、正文或有效文件'
    FROM product_item_attachment a LEFT JOIN product_item p ON p.id=a.item_id
    LEFT JOIN attachment_values r ON r.item_id=a.item_id AND r.file_id=a.file_id
    LEFT JOIN file f ON f.id=a.file_id AND f.deleted=0
    WHERE a.deleted=0 AND (p.id IS NULL OR (p.deleted=0 AND (r.file_id IS NULL OR f.id IS NULL)))
    UNION ALL
    SELECT i.item_id, i.file_id, '款图缺少款号或有效文件'
    FROM product_item_image i LEFT JOIN product_item p ON p.id=i.item_id
    LEFT JOIN file f ON f.id=i.file_id AND f.deleted=0
    WHERE i.deleted=0 AND (p.id IS NULL OR (p.deleted=0 AND f.id IS NULL))
)
SELECT item_id,file_id,problem FROM issues ORDER BY item_id,file_id,problem;

-- 第二项只列出旧空组，不补建行、不推断审核人员。可在升级后由已有整组撤审权限人员解除旧锁。
SELECT p.id AS item_id, p.images_approved_flag, p.attachments_approved_flag
FROM product_item p WHERE p.deleted=0 AND (
    (p.images_approved_flag=1 AND NOT EXISTS (SELECT 1 FROM product_item_image i WHERE i.item_id=p.id AND i.deleted=0))
    OR (p.attachments_approved_flag=1 AND NOT EXISTS (SELECT 1 FROM product_item_attachment a WHERE a.item_id=p.id AND a.deleted=0))
) ORDER BY p.id;

-- 确认已备份并停写，以下语句在同一个严格模式会话中执行。任一步报错立即停止，禁止跳过检查。
-- 再查一次归属，存在异常时标量子查询返回多行，必须在第一条 DDL 前停止。
SET @item_file_rows_ready = NULL;
SET @item_file_rows_ready = (
WITH attachment_values AS (
    SELECT t.id AS item_id, v.file_key,
           CASE WHEN v.file_key REGEXP '^[1-9][0-9]{0,18}$'
                   AND (CHAR_LENGTH(v.file_key)<19 OR v.file_key<='9223372036854775807')
                THEN CAST(v.file_key AS UNSIGNED) END AS file_id
    FROM product_item_tech t
    JOIN product_item p ON p.id=t.id AND p.deleted=0
    JOIN JSON_TABLE(IF(JSON_TYPE(t.attachments)='ARRAY',t.attachments,JSON_ARRAY()), '$[*]'
        COLUMNS(file_key VARCHAR(128) PATH '$' NULL ON ERROR)) v ON TRUE
), issues AS (
    SELECT t.id AS item_id, NULL AS file_id, '附件正文不是数组或款号缺失' AS problem
    FROM product_item_tech t LEFT JOIN product_item p ON p.id=t.id
    WHERE t.attachments IS NOT NULL AND JSON_TYPE(t.attachments)<>'NULL'
      AND (p.id IS NULL OR (p.deleted=0 AND JSON_TYPE(t.attachments)<>'ARRAY'))
    UNION ALL
    SELECT r.item_id, r.file_id, '附件主键无效或重复'
    FROM attachment_values r GROUP BY r.item_id,r.file_id HAVING r.file_id IS NULL OR COUNT(*)>1
    UNION ALL
    SELECT r.item_id, r.file_id, '附件正文没有有效绑定'
    FROM attachment_values r LEFT JOIN product_item_attachment a
        ON a.item_id=r.item_id AND a.file_id=r.file_id AND a.deleted=0
    WHERE r.file_id IS NOT NULL AND a.file_id IS NULL
    UNION ALL
    SELECT a.item_id, a.file_id, '附件绑定缺少款号、正文或有效文件'
    FROM product_item_attachment a LEFT JOIN product_item p ON p.id=a.item_id
    LEFT JOIN attachment_values r ON r.item_id=a.item_id AND r.file_id=a.file_id
    LEFT JOIN file f ON f.id=a.file_id AND f.deleted=0
    WHERE a.deleted=0 AND (p.id IS NULL OR (p.deleted=0 AND (r.file_id IS NULL OR f.id IS NULL)))
    UNION ALL
    SELECT i.item_id, i.file_id, '款图缺少款号或有效文件'
    FROM product_item_image i LEFT JOIN product_item p ON p.id=i.item_id
    LEFT JOIN file f ON f.id=i.file_id AND f.deleted=0
    WHERE i.deleted=0 AND (p.id IS NULL OR (p.deleted=0 AND f.id IS NULL))
)
SELECT 1 UNION ALL SELECT 0 WHERE EXISTS (SELECT 1 FROM issues)
);

-- DDL 隐式提交。历史组审只能证明原组状态，不把建档人、最后更新人或迁移人员当作审核人。
ALTER TABLE product_item_image
    ADD COLUMN approved_flag TINYINT UNSIGNED NOT NULL DEFAULT 0 COMMENT '文件行已审核' AFTER sort_order,
    ADD COLUMN approved_by BIGINT(20) UNSIGNED NULL COMMENT '行审核人，历史未知为空' AFTER approved_flag,
    ADD COLUMN approved_time DATETIME(3) NULL COMMENT '行审核时间，历史未知为空' AFTER approved_by,
    ADD CONSTRAINT ck_product_item_image_row_review CHECK (
        approved_flag IN (0,1) AND (approved_flag=0 OR deleted=0)
        AND ((approved_by IS NULL AND approved_time IS NULL)
          OR (approved_flag=1 AND approved_by IS NOT NULL AND approved_by>0 AND approved_time IS NOT NULL))
    );

ALTER TABLE product_item_attachment
    ADD COLUMN approved_flag TINYINT UNSIGNED NOT NULL DEFAULT 0 COMMENT '文件行已审核' AFTER file_id,
    ADD COLUMN approved_by BIGINT(20) UNSIGNED NULL COMMENT '行审核人，历史未知为空' AFTER approved_flag,
    ADD COLUMN approved_time DATETIME(3) NULL COMMENT '行审核时间，历史未知为空' AFTER approved_by,
    ADD COLUMN version INT UNSIGNED NOT NULL DEFAULT 0 COMMENT '技术附件关系版本' AFTER approved_time,
    ADD CONSTRAINT ck_product_item_attachment_row_review CHECK (
        approved_flag IN (0,1) AND (approved_flag=0 OR deleted=0)
        AND ((approved_by IS NULL AND approved_time IS NULL)
          OR (approved_flag=1 AND approved_by IS NOT NULL AND approved_by>0 AND approved_time IS NOT NULL))
    );

-- 仅覆盖明确已整组审核、主档和关系均有效的行。不改款号、行版本、附件 JSON 或现有权限。
START TRANSACTION;
UPDATE product_item_image i JOIN product_item p ON p.id=i.item_id AND p.deleted=0
SET i.approved_flag=1
WHERE @item_file_rows_ready=1 AND p.images_approved_flag=1 AND i.deleted=0 AND i.approved_flag=0;
UPDATE product_item_attachment a JOIN product_item p ON p.id=a.item_id AND p.deleted=0
SET a.approved_flag=1
WHERE @item_file_rows_ready=1 AND p.attachments_approved_flag=1 AND a.deleted=0 AND a.approved_flag=0;
COMMIT;
