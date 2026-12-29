-- 仅供获准的开发环境演示，在 demo-srm.sql 后执行。同连接显式设置 @actor 为该脚本使用的测试经办人主键。
-- 所有单据均为草稿，不产生实际审批、派工工资、借出及库存流水。检查失败立即回滚并断开，禁止继续。
SET NAMES utf8mb4 COLLATE utf8mb4_0900_as_cs;
CREATE TEMPORARY TABLE demo_sample_review_guard (
    ok tinyint unsigned NOT NULL CHECK (ok=1)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_as_cs;
START TRANSACTION;
INSERT INTO demo_sample_review_guard (ok) SELECT DATABASE() IN ('di_plus','di_plus_rehearsal') AND @actor IS NOT NULL;
SET @demo_sr_base=860729000148000;
SET @demo_sr_source=860729000005061;
SET @demo_sr_stamp=CURRENT_TIMESTAMP;
SET @demo_sr_dept=(SELECT o.department_id FROM sample_document o
    JOIN `user` u ON u.id=o.create_by AND u.department_id=o.department_id AND u.deleted=0 AND u.disabled_flag=0
    JOIN sample_line l ON l.document_id=o.id AND l.id=860729000005062 AND l.deleted=0 AND l.biz_seq=1
        AND l.color='藏青' AND l.biz_size='M' AND l.quantity=2
    WHERE o.id=@demo_sr_source AND o.kind='order' AND o.number='DEMO-SRM-S01' AND o.deleted=0 AND o.status='APPROVED'
        AND o.create_by=@actor AND o.style_id=860723000000300 AND o.customer_id=860724000002030 FOR UPDATE);
SET @demo_sr_node=(SELECT v.id FROM dict_data v JOIN dict d ON d.id=v.dict_id
    WHERE d.dict_code='sample_node' AND d.disabled_flag=0 AND d.deleted=0 AND v.data_value='1'
        AND v.disabled_flag=0 AND v.deleted=0);
INSERT INTO demo_sample_review_guard (ok) SELECT @demo_sr_dept IS NOT NULL AND @demo_sr_node IS NOT NULL;
SET @demo_sr_empty=NOT EXISTS (SELECT 1 FROM sample_document WHERE id BETWEEN @demo_sr_base+1 AND @demo_sr_base+4
        OR number IN ('DEMO-SRM-SR01','DEMO-SRM-SR02','DEMO-SRM-SP01','DEMO-SRM-SP02'))
    AND NOT EXISTS (SELECT 1 FROM sample_line WHERE id BETWEEN @demo_sr_base+11 AND @demo_sr_base+14
        OR document_id BETWEEN @demo_sr_base+1 AND @demo_sr_base+4);
-- 首次由同一条插入语句写入两份同件评审、一份打版排期和一份样板进度。
INSERT INTO sample_document
    (id,number,kind,status,department_id,biz_date,source_id,employee_id,biz_result,remark,create_by,create_time)
SELECT @demo_sr_base+r.n,r.num,r.kind,'DRAFT',@demo_sr_dept,DATE(@demo_sr_stamp),@demo_sr_source,
       IF(r.kind='review',@actor,NULL),r.outcome,r.note,@actor,@demo_sr_stamp
FROM (
    SELECT 1 AS n,'DEMO-SRM-SR01' AS num,'review' AS kind,'返修' AS outcome,'演示 · 工装夹克初评' AS note
    UNION ALL SELECT 2,'DEMO-SRM-SR02','review','通过','演示 · 工装夹克复评'
    UNION ALL SELECT 3,'DEMO-SRM-SP01','schedule',NULL,'演示 · 工装夹克排期'
    UNION ALL SELECT 4,'DEMO-SRM-SP02','progress',NULL,'演示 · 工装夹克进度'
) r WHERE @demo_sr_empty=1;
SET @demo_sr_docs=ROW_COUNT();
INSERT INTO demo_sample_review_guard (ok) SELECT @demo_sr_docs=IF(@demo_sr_empty,4,0);
INSERT INTO sample_line
    (id,document_id,biz_seq,part,issue,suggestion,piece_code,quantity,node_id,employee_id,start_date,end_date,progress,create_by,create_time)
SELECT @demo_sr_base+10+r.n,@demo_sr_base+r.n,1,IF(r.n<=2,'袖口',NULL),r.issue,r.advice,
       IF(r.n<=2,'DEMO-SRM-S01-1-1',NULL),IF(r.n=3,2,1),IF(r.n>=3,@demo_sr_node,NULL),IF(r.n>=3,@actor,NULL),
       IF(r.n=3,DATE(@demo_sr_stamp),NULL),IF(r.n=3,DATE(@demo_sr_stamp)+INTERVAL 2 DAY,NULL),IF(r.n=4,50,NULL),@actor,@demo_sr_stamp
FROM (
    SELECT 1 AS n,'袖口偏紧' AS issue,'放宽 1 cm 后复核' AS advice
    UNION ALL SELECT 2,'已按初评意见放宽 1 cm','保留当前尺寸'
    UNION ALL SELECT 3,NULL,NULL
    UNION ALL SELECT 4,NULL,NULL
) r WHERE @demo_sr_empty=1;
SET @demo_sr_lines=ROW_COUNT();
INSERT INTO demo_sample_review_guard (ok) SELECT @demo_sr_lines=IF(@demo_sr_empty,4,0);
-- 重复执行必须整组匹配，拒绝遗失、占号、软删除或改挂其他样单的记录，绝不覆盖已有内容。
INSERT INTO demo_sample_review_guard (ok)
SELECT COUNT(*)=4
FROM sample_document d JOIN sample_line l ON l.id=d.id+10 AND l.document_id=d.id AND l.deleted=0
WHERE d.deleted=0 AND d.source_id=@demo_sr_source AND d.create_by=@actor AND l.create_by=@actor
  AND (d.id,d.number,d.kind) IN (
    (860729000148001,'DEMO-SRM-SR01','review'),(860729000148002,'DEMO-SRM-SR02','review'),
    (860729000148003,'DEMO-SRM-SP01','schedule'),(860729000148004,'DEMO-SRM-SP02','progress'));
COMMIT;
DROP TEMPORARY TABLE demo_sample_review_guard;
SELECT @demo_sr_docs AS added_documents,@demo_sr_lines AS added_lines;
-- 首次 4/4，再执行 0/0。按同一样单汇总 2 个逐件码、2 条意见。节点跟踪须在独立验收副本审核排期和进度后查看。
