-- 往来报表历史样本，仅限停写、备份后的 di_plus_p0second 隔离副本，须已运行 demo.sql。
-- 在同一连接整段执行，遇错停止并回滚。四张模拟历史单、五行科目、五笔过账或冲销。
-- 不占期初单号，不改已有数据、权限或核销，不接触外部资金。复跑及部分冲突均整组跳过。
SET NAMES utf8mb4;
START TRANSACTION;
SET @ldg_buyer = 860723000000031;
SET @ldg_dept = 860723000000012;
SET @ldg_supplier = 860723000000613;
SET @ldg_customer = 860724000003101;
SET @ldg_currency = 860723000001001;
SET @ldg_bank = 860724000002010;
SET @ldg_ap = 860724000003404;
SET @ldg_ar = 860724000003406;

-- 演示档案必须同时满足标识、身份和可用状态，禁止按名称推断对象。
SET @ldg_ready = (
    CAST(DATABASE() AS BINARY) = 'di_plus_p0second'
    AND EXISTS (SELECT 1 FROM config WHERE config_key='demo.execution.1224' AND deleted=0)
    AND EXISTS (SELECT 1 FROM `user` WHERE id=@ldg_buyer AND username='demo.archive.2'
                AND department_id=@ldg_dept AND disabled_flag=1 AND administrator_flag=0 AND deleted=0)
    AND EXISTS (SELECT 1 FROM partner_archive a JOIN partner_supplier s ON s.id=a.id AND s.deleted=0
                WHERE a.id=@ldg_supplier AND a.code='DEMO-PS-01' AND a.status=1 AND a.deleted=0)
    AND EXISTS (SELECT 1 FROM customer_archive WHERE id=@ldg_customer AND code='DEMO-CU-02' AND status=1 AND deleted=0)
    AND EXISTS (SELECT 1 FROM basic_currency WHERE id=@ldg_currency AND code='DEMO-CNY'
                AND exchange_rate=1 AND deleted=0
                AND (begin_date IS NULL OR begin_date<='2026-09-28')
                AND (end_date IS NULL OR end_date>='2026-10-02'))
    AND EXISTS (SELECT 1 FROM basic_bank_account WHERE id=@ldg_bank AND bank_account='DEMO-ACCOUNT-01'
                AND deleted=0 AND disabled_flag=0)
    AND (SELECT COUNT(*) FROM supply_record WHERE kind='Subject' AND status='APPROVED' AND deleted=0
         AND (id,number) IN ((@ldg_ap,'DEMO-WMS-GL-01'),(@ldg_ar,'DEMO-WMS-GL-02')))=2
);
SET @ldg_existing = (SELECT COUNT(*) FROM finance_document WHERE number LIKE 'DEMO-LDG-%');
SET @finance_document_id = (SELECT COALESCE(MAX(id),0) FROM finance_document);
SET @finance_document_id = @finance_document_id + 1;
SET @ldg_p1 = @finance_document_id;
SET @finance_document_id = @finance_document_id + 1;
SET @ldg_p2 = @finance_document_id;
SET @finance_document_id = @finance_document_id + 1;
SET @ldg_r1 = @finance_document_id;
SET @finance_document_id = @finance_document_id + 1;
SET @ldg_r2 = @finance_document_id;
SET @ldg_insert = (
    @ldg_ready AND @ldg_existing=0
    AND NOT EXISTS (SELECT 1 FROM finance_line WHERE document_id BETWEEN @ldg_p1 AND @ldg_r2)
    AND NOT EXISTS (SELECT 1 FROM finance_entry WHERE document_id BETWEEN @ldg_p1 AND @ldg_r2)
    AND NOT EXISTS (SELECT 1 FROM finance_match WHERE source_id BETWEEN @ldg_p1 AND @ldg_r2
                     OR target_id BETWEEN @ldg_p1 AND @ldg_r2)
);

-- P1 上季度最后一秒过账，本季度首秒冲销，不能用当前单据状态回写上季度。
-- P2 两行科目归属同一账务事件，汇总不联明细放大金额。R2 录入正额预收，减少应收。
INSERT INTO finance_document (id,number,kind,status,department_id,biz_date,partner_type,partner_id,
    currency_id,currency_code,exchange_rate,account_id,receipt_no,remark,total_amount,base_amount,
    approve_time,post_time,reverse_time,version,create_by,create_time,update_by,update_time)
SELECT v.id,v.bill,v.kind,IF(v.rev IS NULL,'POSTED','REVERSED'),@ldg_dept,DATE(v.posted),
       v.party,v.partner,@ldg_currency,'DEMO-CNY',1,v.bank_id,v.receipt,v.note,v.amt,v.amt,
       v.posted - INTERVAL 5 MINUTE,v.posted,v.rev,IF(v.rev IS NULL,2,3),@ldg_buyer,
       v.posted - INTERVAL 10 MINUTE,@ldg_buyer,COALESCE(v.rev,v.posted)
FROM (VALUES
    ROW(@ldg_p1,'DEMO-LDG-P1','payableadjust','SUPPLIER',@ldg_supplier,NULL,NULL,
        '演示 · 跨季冲销运费',120.00,'2026-09-30 23:59:59','2026-10-01 00:00:00'),
    ROW(@ldg_p2,'DEMO-LDG-P2','payableadjust','SUPPLIER',@ldg_supplier,NULL,NULL,
        '演示 · 两行合并计账',210.00,'2026-10-02 10:00:00',NULL),
    ROW(@ldg_r1,'DEMO-LDG-R1','receivableadjust','CUSTOMER',@ldg_customer,NULL,NULL,
        '演示 · 上季度应收运费',300.00,'2026-09-28 10:00:00',NULL),
    ROW(@ldg_r2,'DEMO-LDG-R2','advance','CUSTOMER',@ldg_customer,@ldg_bank,'DEMO-LDG-ADV',
        '演示 · 本季度预收部分款项',80.00,'2026-10-02 10:10:00',NULL)
) AS v(id,bill,kind,party,partner,bank_id,receipt,note,amt,posted,rev)
WHERE @ldg_insert;
SET @ldg_docs = ROW_COUNT();

SET @finance_line_id = (SELECT COALESCE(MAX(id),0) FROM finance_line);
SET @finance_line_id = @finance_line_id + 1;
SET @ldg_l1 = @finance_line_id;
SET @finance_line_id = @finance_line_id + 1;
SET @ldg_l2 = @finance_line_id;
SET @finance_line_id = @finance_line_id + 1;
SET @ldg_l3 = @finance_line_id;
SET @finance_line_id = @finance_line_id + 1;
SET @ldg_l4 = @finance_line_id;
SET @finance_line_id = @finance_line_id + 1;
SET @ldg_l5 = @finance_line_id;
INSERT INTO finance_line (id,document_id,seq,subject_id,amount,reason,create_by,create_time)
SELECT v.id,d.id,v.seq,v.subject_id,v.amt,v.reason,@ldg_buyer,d.create_time
FROM (VALUES
    ROW(@ldg_l1,@ldg_p1,1,@ldg_ap,120.00,'跨季冲销运费'),
    ROW(@ldg_l2,@ldg_p2,1,@ldg_ap,150.25,'加急费'),
    ROW(@ldg_l3,@ldg_p2,2,@ldg_ap,59.75,'包装费'),
    ROW(@ldg_l4,@ldg_r1,1,@ldg_ar,300.00,'客户承担运费'),
    ROW(@ldg_l5,@ldg_r2,1,@ldg_ar,80.00,'预收运费')
) AS v(id,doc_id,seq,subject_id,amt,reason)
JOIN finance_document d ON d.id=v.doc_id AND d.deleted=0
WHERE @ldg_docs=4;
SET @ldg_lines = ROW_COUNT();

SET @finance_entry_id = (SELECT COALESCE(MAX(id),0) FROM finance_entry);
SET @finance_entry_id = @finance_entry_id + 1;
SET @ldg_e1 = @finance_entry_id;
SET @finance_entry_id = @finance_entry_id + 1;
SET @ldg_e2 = @finance_entry_id;
SET @finance_entry_id = @finance_entry_id + 1;
SET @ldg_e3 = @finance_entry_id;
SET @finance_entry_id = @finance_entry_id + 1;
SET @ldg_e4 = @finance_entry_id;
SET @finance_entry_id = @finance_entry_id + 1;
SET @ldg_e5 = @finance_entry_id;
INSERT INTO finance_entry (id,document_id,event_type,amount,base_amount,create_by,create_time)
SELECT v.id,d.id,v.action_type,v.amt,v.amt,@ldg_buyer,IF(v.rev,d.reverse_time,d.post_time)
FROM (VALUES
    ROW(@ldg_e1,@ldg_r1,'POSTED',300.00,0),
    ROW(@ldg_e2,@ldg_p1,'POSTED',120.00,0),
    ROW(@ldg_e3,@ldg_p1,'REVERSED',-120.00,1),
    ROW(@ldg_e4,@ldg_p2,'POSTED',210.00,0),
    ROW(@ldg_e5,@ldg_r2,'POSTED',-80.00,0)
) AS v(id,doc_id,action_type,amt,rev)
JOIN finance_document d ON d.id=v.doc_id AND d.deleted=0
WHERE @ldg_lines=5;
SET @ldg_events = ROW_COUNT();
COMMIT;
SELECT CASE WHEN NOT @ldg_ready THEN 'CHECK_DATABASE_OR_DEMO'
            WHEN @ldg_existing=4 THEN 'CHECK_EXISTING'
            WHEN @ldg_events=5 THEN 'INSERTED'
            ELSE 'CHECK_CONFLICT' END AS result,
       @ldg_docs AS inserted_documents,@ldg_lines AS inserted_lines,@ldg_events AS inserted_entries;
