-- 执行 .45 后，先核对仓储演示及可选外协样本。仅限已备份、停写的 di_plus_p0qa 或开发库 di_plus。
-- 同一连接整段执行，遇错停止并回滚。两笔独立示例只建预付草稿，各占对应演示来源额度，不写流水、核销或授权。
-- 无演示来源、编号冲突、存在其他占用或已办理的示例均跳过。重复执行不重新建单，不恢复已作废或已删除的数据。
SET NAMES utf8mb4;
START TRANSACTION;
SET @pre_stamp=CURRENT_TIMESTAMP;
SET @pre_ready=(
    CAST(DATABASE() AS BINARY) IN ('di_plus','di_plus_p0qa')
    AND EXISTS (SELECT 1 FROM information_schema.table_constraints WHERE table_schema=DATABASE()
        AND table_name='finance_line' AND constraint_name='chk_finance_origin_v45' AND enforced='YES')
    AND EXISTS (SELECT 1 FROM config WHERE id=860724000003999 AND config_key='demo.execution.1224' AND deleted=0)
    AND EXISTS (SELECT 1 FROM `user` WHERE id=860723000000031 AND username='demo.archive.2'
        AND department_id=860723000000012 AND administrator_flag=0 AND disabled_flag=1 AND deleted=0)
    AND EXISTS (SELECT 1 FROM basic_bank_account WHERE id=860724000002010 AND bank_account='DEMO-ACCOUNT-01'
        AND deleted=0 AND disabled_flag=0)
    AND EXISTS (SELECT 1 FROM supply_record WHERE id=860724000003404 AND number='DEMO-WMS-GL-01'
        AND kind='Subject' AND status='APPROVED' AND deleted=0)
);

-- DEMO-FC-WMS 采购单的 10% 订金。先核对专用键、旧引用及来源，不修复或复用既有单据。
SET @pre_doc=862812450000001;
SET @pre_line=862812450000011;
SET @pre_fc=(
    @pre_ready
    AND NOT EXISTS (SELECT 1 FROM finance_document WHERE id=@pre_doc OR number='DEMO-PRE-FC')
    AND NOT EXISTS (SELECT 1 FROM finance_line WHERE id=@pre_line OR document_id=@pre_doc
        OR (source_type='FABRIC_PURCHASE' AND source_id=860724000003301))
    AND NOT EXISTS (SELECT 1 FROM finance_entry WHERE document_id=@pre_doc)
    AND NOT EXISTS (SELECT 1 FROM finance_match WHERE source_id=@pre_doc OR target_id=@pre_doc)
);
INSERT INTO finance_document(id,number,kind,status,department_id,biz_date,partner_type,partner_id,currency_id,
    currency_code,exchange_rate,account_id,receipt_no,remark,total_amount,base_amount,create_by,create_time)
SELECT @pre_doc,'DEMO-PRE-FC','prepayment','DRAFT',h.department_id,DATE(@pre_stamp),'SUPPLIER',h.party_id,b.id,
    b.code,1,860724000002010,'DEMO-PRE-FC-01','DEMO · 斜纹布采购订金',220,220,h.create_by,@pre_stamp
FROM trade_order h JOIN basic_currency b ON b.id=h.currency_id AND b.deleted=0 AND b.exchange_rate=1
    AND (b.begin_date IS NULL OR b.begin_date<=DATE(@pre_stamp)) AND (b.end_date IS NULL OR b.end_date>=DATE(@pre_stamp))
JOIN partner_archive a ON a.id=h.party_id AND a.code='DEMO-PS-01' AND a.deleted=0 AND a.status=1
JOIN partner_supplier p ON p.id=a.id AND p.deleted=0
WHERE @pre_fc AND h.id=860724000003301 AND h.kind='FABRIC_PURCHASE' AND h.order_no='DEMO-FC-WMS'
  AND h.status IN ('APPROVED','FINANCED') AND h.deleted=0 AND h.total_amount=2200
  AND h.create_by=860723000000031 AND h.department_id=860723000000012
  AND h.party_id=860723000000613 AND b.id=860723000001001 AND b.code='DEMO-CNY';
SET @pre_new_fc=ROW_COUNT();
INSERT INTO finance_line(id,document_id,seq,source_type,source_id,subject_id,amount,reason,create_by,create_time)
SELECT @pre_line,@pre_doc,1,'FABRIC_PURCHASE',860724000003301,860724000003404,220,'备料预付 10%',860723000000031,@pre_stamp
WHERE @pre_new_fc=1;

-- 外协演示主键由安装时的最大值递增，按业务键、建档人和工厂复核，不猜测主键。
SET @pre_doc=862812450000002;
SET @pre_line=862812450000012;
SET @pre_process=(
    SELECT h.id FROM cooperation_document h
    JOIN partner_archive a ON a.id=h.factory_id AND a.code='DEMO-PF-01' AND a.deleted=0 AND a.status=1
    JOIN partner_factory f ON f.id=a.id AND f.deleted=0
    WHERE @pre_ready AND h.number='DEMO-COOP-PROCESS' AND h.kind='process' AND h.deleted=0
      AND h.status='APPROVED' AND h.total_amount=52 AND h.factory_id=860723000000611
      AND h.create_by=860723000000030 AND h.department_id=860723000000011
      AND NOT EXISTS (SELECT 1 FROM finance_document WHERE id=@pre_doc OR number='DEMO-PRE-CO')
      AND NOT EXISTS (SELECT 1 FROM finance_line WHERE id=@pre_line OR document_id=@pre_doc
          OR (source_type='PROCESS' AND source_id=h.id))
      AND NOT EXISTS (SELECT 1 FROM finance_entry WHERE document_id=@pre_doc)
      AND NOT EXISTS (SELECT 1 FROM finance_match WHERE source_id=@pre_doc OR target_id=@pre_doc)
);
INSERT INTO finance_document(id,number,kind,status,department_id,biz_date,partner_type,partner_id,currency_id,
    currency_code,exchange_rate,account_id,receipt_no,remark,total_amount,base_amount,create_by,create_time)
SELECT @pre_doc,'DEMO-PRE-CO','prepayment','DRAFT',860723000000012,DATE(@pre_stamp),'FACTORY',860723000000611,
    b.id,b.code,1,860724000002010,'DEMO-PRE-CO-01','DEMO · 夹克加工订金',10,10,860723000000031,@pre_stamp
FROM basic_currency b
WHERE @pre_process IS NOT NULL AND b.id=860723000001001 AND b.code='DEMO-CNY'
  AND b.deleted=0 AND b.base_flag=1 AND b.exchange_rate=1
  AND (b.begin_date IS NULL OR b.begin_date<=DATE(@pre_stamp)) AND (b.end_date IS NULL OR b.end_date>=DATE(@pre_stamp));
SET @pre_new_co=ROW_COUNT();
INSERT INTO finance_line(id,document_id,seq,source_type,source_id,subject_id,amount,reason,create_by,create_time)
SELECT @pre_line,@pre_doc,1,'PROCESS',@pre_process,860724000003404,10,'小批量加工预付',860723000000031,@pre_stamp
WHERE @pre_new_co=1;
COMMIT;
SELECT @pre_new_fc AS inserted_purchase,@pre_new_co AS inserted_process;
