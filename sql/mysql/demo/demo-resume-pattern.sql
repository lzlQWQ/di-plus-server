-- 仅限获准开发库，单连接执行，遇错立即回滚并断开。版单和报价草稿首次共 6 行，重复 0 行。
SET NAMES utf8mb4 COLLATE utf8mb4_0900_as_cs;
CREATE TEMPORARY TABLE demo_pattern_guard (
    ok tinyint unsigned NOT NULL CHECK (ok=1)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_as_cs;
START TRANSACTION;
SET @maker=860723000000030;
SET @dept=860723000000011;
INSERT INTO demo_pattern_guard (ok)
SELECT DATABASE() IN ('di_plus','di_plus_rehearsal')
    AND EXISTS (SELECT 1 FROM `user` WHERE id=@maker AND username='demo.archive.1'
        AND department_id=@dept AND deleted=0 AND disabled_flag=1 AND administrator_flag=0)
    AND EXISTS (SELECT 1 FROM department WHERE id=@dept AND deleted=0);
-- 仅限已加载固定演示款号的开发副本，依赖 V20261229.37 和既有 demo.sql。
-- 两张草稿，不创建工资、真实账号、授权、开关或审核记录。缺依赖时回滚，重跑不改历史数据。
SET @pv_demo_maker = 860723000000030;
SET @pv_demo_dept = 860723000000011;
SET @pv_demo_style = 860723000000300;
SET @pv_demo_node = (
    SELECT IF(COUNT(*) = 1, MAX(v.data_label), NULL)
    FROM dict_data v INNER JOIN dict d ON d.id = v.dict_id
    WHERE d.dict_code = 'sample_node' AND d.disabled_flag = 0 AND d.deleted = 0
      AND v.data_value = '1' AND v.disabled_flag = 0 AND v.deleted = 0
      AND CHAR_LENGTH(TRIM(v.data_label)) BETWEEN 1 AND 80
);
SET @existing=(SELECT COUNT(*) FROM product_pattern WHERE id IN (864022900142001,864022900142002))
    +(SELECT COUNT(*) FROM sample_document WHERE id=860729000145001)
    +(SELECT COUNT(*) FROM sample_line WHERE id=860729000145002)
    +(SELECT COUNT(*) FROM sample_detail WHERE id IN (860729000145003,860729000145004));
INSERT INTO demo_pattern_guard (ok)
SELECT @existing IN (0,6) AND @pv_demo_node IS NOT NULL AND @pv_demo_node<>'演示复核'
    AND EXISTS (SELECT 1 FROM material_item WHERE id=860723000000220 AND code='DEMO-ML-01' AND deleted=0 AND disabled_flag=0)
    AND EXISTS (SELECT 1 FROM customer_archive WHERE id=860724000002030 AND code='DEMO-CU-01' AND status=1 AND deleted=0);
SET @seed=(@existing=0);
INSERT INTO product_pattern (id, kind, number, name, category, item_id, pattern_code, revision, shape,
    sizes, actions, total_seconds, total_price, remark, department_id, create_by, create_time)
SELECT seed.doc_id, seed.kind, seed.number, seed.name, '演示工装',
       IF(seed.kind='PATTERN', @pv_demo_style, NULL), IF(seed.kind='PATTERN', 'DEMO-PV-01', NULL),
       IF(seed.kind='PATTERN', 'A', NULL), IF(seed.kind='PATTERN', '常规版', NULL),
       IF(seed.kind='PATTERN', JSON_ARRAY(JSON_OBJECT('id', '864022900142210', 'partName', '后衣长',
           'sizeName', 'M', 'measurement', 68, 'ratio', 1)), JSON_ARRAY()),
       JSON_ARRAY(
           JSON_OBJECT('id', CAST(seed.doc_id + 10 AS CHAR), 'sequence','10', 'node', @pv_demo_node, 'operation','整理',
               'motion','取片', 'frequency',2, 'seconds',4, 'rate',0.1, 'rateUnit','SECOND', 'standardSeconds',8, 'price',0.8),
           JSON_OBJECT('id', CAST(seed.doc_id + 20 AS CHAR), 'sequence','20', 'node', @pv_demo_node, 'operation','整理',
               'motion','对齐', 'frequency',1, 'seconds',12, 'rate',0.1, 'rateUnit','SECOND', 'standardSeconds',12, 'price',1.2),
           JSON_OBJECT('id', CAST(seed.doc_id + 30 AS CHAR), 'sequence','30', 'node','演示复核', 'operation','核对',
               'motion','量尺', 'frequency',1, 'seconds',6, 'rate',0.1, 'rateUnit','SECOND', 'standardSeconds',6, 'price',0.6)
       ), 26, 2.6, '演示草稿 · 同组两项动作合计 2 元，复核 0.6 元', @pv_demo_dept, @pv_demo_maker, NOW()
FROM (SELECT 864022900142001 AS doc_id, 'PATTERN' AS kind, 'DEMO-PV-R08' AS number, '演示 · 工装夹克版单' AS name
      UNION ALL SELECT 864022900142002, 'BANK', 'DEMO-CB-R08', '演示 · 夹克整理与复核') seed
LEFT JOIN product_pattern p ON p.id=seed.doc_id OR p.number=seed.number
    OR (seed.kind='PATTERN' AND p.item_id=@pv_demo_style AND p.pattern_code='DEMO-PV-01' AND p.revision='A')
WHERE @seed AND p.id IS NULL AND @pv_demo_node IS NOT NULL AND @pv_demo_node <> '演示复核'
  AND EXISTS (SELECT 1 FROM product_item WHERE id=@pv_demo_style AND code='DEMO-KH-01' AND deleted=0 AND disabled_flag=0)
  AND EXISTS (SELECT 1 FROM `user` WHERE id=@pv_demo_maker AND username='demo.archive.1' AND deleted=0 AND disabled_flag=1 AND department_id=@pv_demo_dept);

-- 独立报价草稿，保留原工费 20 便于对照。按工序重算后应为 11.2，利润 7.47，人民币报价 82.17。
INSERT INTO sample_document
    (id,number,kind,status,department_id,biz_date,style_id,customer_id,labor_cost,other_cost,profit_rate,remark,amount,profit_amount,create_by,create_time)
SELECT 860729000145001,'DEMO-Q145-01','quote','DRAFT',@dept,CURRENT_DATE,@pv_demo_style,860724000002030,
       20,5,10,'DEMO · 夹克工费按车缝与整烫重算',91.85,8.35,@maker,NOW() WHERE @seed;
INSERT INTO sample_line
    (id,document_id,biz_seq,material_id,spec,quantity,price,line_amount,create_by,create_time)
SELECT 860729000145002,860729000145001,1,860723000000220,'150cm',1.95,30,58.50,@maker,NOW() WHERE @seed;
INSERT INTO sample_detail
    (id,document_id,detail_group,biz_seq,operation_name,quantity,price,line_remark,create_by,create_time)
SELECT 860729000145003,860729000145001,'crafts',1,'车缝',2.5,4,'DEMO · 工序核价',@maker,NOW() WHERE @seed
UNION ALL
SELECT 860729000145004,860729000145001,'crafts',2,'整烫',1,1.2,'DEMO · 工序核价',@maker,NOW() WHERE @seed;
INSERT INTO demo_pattern_guard (ok)
SELECT (SELECT COUNT(*) FROM product_pattern WHERE deleted=0 AND approved=0 AND ie_approved=0 AND create_by=@maker
         AND (id,number) IN ((864022900142001,'DEMO-PV-R08'),(864022900142002,'DEMO-CB-R08')))=2
    AND EXISTS (SELECT 1 FROM sample_document WHERE id=860729000145001 AND number='DEMO-Q145-01' AND kind='quote'
        AND status='DRAFT' AND deleted=0 AND labor_cost=20 AND amount=91.85 AND create_by=@maker)
    AND EXISTS (SELECT 1 FROM sample_line WHERE id=860729000145002 AND document_id=860729000145001 AND deleted=0 AND line_amount=58.50)
    AND (SELECT SUM(quantity*price) FROM sample_detail WHERE document_id=860729000145001 AND detail_group='crafts'
         AND deleted=0 AND id IN (860729000145003,860729000145004))=11.2;
COMMIT;
DROP TEMPORARY TABLE demo_pattern_guard;
