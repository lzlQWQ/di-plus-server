-- 只读。V20261228.30、demo.sql、demo-cross.sql 后，核对本机隔离样本及从页面产生的关联记录。
-- 1. 首次和未办理时重跑应全部符合。审批不改变行数，页面删行、重建明细后以实际业务为准。
WITH counts AS (
    SELECT '价格类型' AS part, 1 AS expected, COUNT(*) AS actual FROM dict_data
        WHERE id=860728000007001 AND data_value='DEMO-CROSS-B' AND deleted=0
    UNION ALL SELECT '客户及地址',2,COUNT(*) FROM customer_archive c JOIN customer_address a ON a.customer_id=c.id AND a.deleted=0
        WHERE c.id=860728000007002 AND c.code='DEMO-CROSS-CU' AND c.deleted=0
    UNION ALL SELECT '供应商地址',1,COUNT(*) FROM partner_supplier_address
        WHERE id=860728000007006 AND supplier_id=860723000000613 AND voucher_subject_id=860724000003404 AND covenant_id=860724000002001 AND deleted=0
    UNION ALL SELECT '公司银行账号',1,COUNT(*) FROM basic_bank_account
        WHERE id=860728000007005 AND bank_account='DEMO-CROSS-BANK' AND voucher_subject_id=860724000003407 AND deleted=0
    UNION ALL SELECT '辅料及客户',1,COUNT(*) FROM material_item m
        JOIN material_item_customer c ON c.material_id=m.id AND c.deleted=0 AND c.customer_id=860728000007002
        JOIN material_item_spec s ON s.item_id=m.id AND s.deleted=0 AND s.name='15mm'
        WHERE m.id=860728000007010 AND m.code='DEMO-CROSS-FL' AND m.deleted=0 AND m.clothing_category_id=860723000000101
            AND m.bind_item_id=860723000000303 AND m.voucher_subject_id=860724000003404
    UNION ALL SELECT '子款及价格',2,COUNT(*) FROM product_sku s JOIN product_customer_price p ON p.sku_id=s.id AND p.deleted=0
        WHERE s.id=860728000007020 AND s.item_id=860723000000303 AND s.deleted=0 AND p.id IN (860728000007021,860728000007022)
    UNION ALL SELECT '技术资料',4,COUNT(DISTINCT t.group_code) FROM product_item_tech_version v
        JOIN product_item_tech_line t ON t.item_id=v.item_id AND t.group_code=v.group_code AND t.deleted=0
        WHERE v.item_id=860723000000303 AND v.group_code IN ('consumption','pack','wash','fee')
    UNION ALL SELECT '财务草稿及后续办理',4,COUNT(DISTINCT d.id) FROM finance_document d
        JOIN finance_line l ON l.document_id=d.id AND l.deleted=0
        WHERE d.id BETWEEN 860728000007041 AND 860728000007044 AND d.number LIKE 'DEMO-CROSS-%' AND d.deleted=0
)
SELECT part,expected,actual,IF(actual=expected,'符合','请复核') AS result FROM counts;

-- 2. 主营分类、默认收货地址与历史收货地址。期望两个地址、一个默认。
SELECT c.code,c.price_type,c.main_categories,c.delivery_address,a.address,a.preferred,
       SUM(a.preferred) OVER (PARTITION BY c.id) AS preferred_count
FROM customer_archive c JOIN customer_address a ON a.customer_id=c.id AND a.deleted=0
WHERE c.id=860728000007002 AND c.code='DEMO-CROSS-CU' AND c.deleted=0 ORDER BY a.sort_order;

-- 3. 条码、普通价、等级价和客户价分别审核。手工带价前后比较三种审核状态和有效期。
SELECT s.sub_item_code,s.barcode,s.old_barcode,s.external_barcode,s.barcode_approved_flag,
       s.out_price,s.price_approved_flag,c.code AS customer_code,p.price_type,p.price,p.effective_from,p.effective_to,p.approved_flag
FROM product_sku s JOIN product_customer_price p ON p.sku_id=s.id AND p.deleted=0
LEFT JOIN customer_archive c ON c.id=p.customer_id AND c.deleted=0
WHERE s.id=860728000007020 AND s.item_id=860723000000303 AND s.deleted=0 ORDER BY p.id;

-- 4. 分组保存后只应增加该组版本。配色分码必须保持同款用料来源。
SELECT v.group_code,v.version,t.name,t.scheme_name,t.style_color,t.style_size,t.quantity,t.loss_rate,t.price,m.usage_name,
       CASE WHEN t.id IS NULL THEN '本组无明细' WHEN t.group_code='consumption' AND m.id IS NULL THEN '来源失效' ELSE '符合' END AS result
FROM product_item_tech_version v
LEFT JOIN product_item_tech_line t ON t.item_id=v.item_id AND t.group_code=v.group_code AND t.deleted=0
LEFT JOIN product_item_material m ON m.id=t.material_line_id AND m.item_id=t.item_id AND m.deleted=0
WHERE v.item_id=860723000000303 ORDER BY v.group_code,t.sort_order;

-- 5. 核销两端分别累计占用。核销前后原币入账笔数和净额均不变。余额只统计本组四张单据。
WITH docs AS (
    SELECT id,number,kind,status,partner_type,partner_id,currency_code,total_amount
    FROM finance_document WHERE id BETWEEN 860728000007041 AND 860728000007044 AND number LIKE 'DEMO-CROSS-%' AND deleted=0
), used_amounts AS (
    SELECT d.id,SUM(CASE WHEN m.status='DRAFT' THEN m.amount ELSE 0 END) AS reserved,
           SUM(CASE WHEN m.status='CONFIRMED' THEN m.amount ELSE 0 END) AS confirmed
    FROM docs d LEFT JOIN finance_match m ON m.source_id=d.id OR m.target_id=d.id GROUP BY d.id
), ledger AS (
    SELECT d.id,COUNT(e.id) AS events,COALESCE(SUM(e.amount),0) AS net
    FROM docs d LEFT JOIN finance_entry e ON e.document_id=d.id GROUP BY d.id
)
SELECT d.number,d.status,d.total_amount,u.reserved,u.confirmed,
       IF(d.status='POSTED',d.total_amount,0)-u.reserved-u.confirmed AS available,
       l.events,l.net,SUM(l.net) OVER (PARTITION BY d.partner_type,d.partner_id,d.currency_code) AS sample_balance,
       IF(l.events=CASE d.status WHEN 'POSTED' THEN 1 WHEN 'REVERSED' THEN 2 ELSE 0 END
          AND l.net=IF(d.status='POSTED',IF(d.kind='advance',-1,1)*d.total_amount,0)
          AND u.reserved+u.confirmed<=IF(d.status='POSTED',d.total_amount,0),'符合','请复核') AS result
FROM docs d JOIN used_amounts u ON d.id=u.id JOIN ledger l ON d.id=l.id ORDER BY d.id;

-- 6. 仅收货检验可产生后续额度。采购前检、档案检验及入库复检的检验单自身不得增减库存。
SELECT q.number,q.status,COALESCE(q.source_type,'RECEIPT') AS inspection_source,q.quantity,q.rejected,
       IF(COALESCE(q.source_type,'RECEIPT')='RECEIPT' AND q.status='APPROVED',q.quantity-q.rejected,0) AS inbound_limit,
       IF(COALESCE(q.source_type,'RECEIPT')='RECEIPT' AND q.status='APPROVED',q.rejected,0) AS return_limit,
       COALESCE((SELECT SUM(ABS(e.delta)) FROM supply_event e WHERE e.record_id=q.id),0) AS inspection_movement,
       IF(NULLIF(q.defect_images,'') IS NULL,0,1) AS has_images
FROM supply_record q WHERE q.deleted=0 AND q.kind IN ('Quality','FabricQuality','AccessoryQuality')
    AND q.material_id IN (860723000000220,860723000000222,860728000007010) ORDER BY q.id;

-- 7. 按样品订单下的借样明细累计归还，核对分次归还量。旧的整单归还不补造流水。
SELECT d.number,d.status,l.color,l.biz_size,l.quantity,COUNT(r.id) AS return_batches,
       COALESCE(SUM(r.quantity),0) AS returned,
       IF(d.status='RETURNED' AND COUNT(r.id)=0,0,l.quantity-COALESCE(SUM(r.quantity),0)) AS pending
FROM sample_document d JOIN sample_line l ON l.document_id=d.id AND l.deleted=0
LEFT JOIN sample_return r ON r.document_id=d.id AND r.line_id=l.id
WHERE d.kind='loan' AND d.deleted=0 AND d.status IN ('APPROVED','RETURNED') AND d.source_id IN (
    SELECT id FROM sample_document WHERE kind='order' AND deleted=0 AND style_id=860723000000300)
GROUP BY d.id,l.id ORDER BY d.id,l.id;

-- 8. 同一来源最多一条有效工资行。作废及删除释放占用，保留来源。
SELECT s.number AS work_document,w.biz_seq,w.quantity,d.number AS wage_document,d.status,l.line_amount,
       l.active_work_line_id IS NOT NULL AS claimed,
       SUM(l.active_work_line_id IS NOT NULL) OVER (PARTITION BY w.id) AS active_count
FROM sample_document s JOIN sample_line w ON w.document_id=s.id AND w.deleted=0
LEFT JOIN sample_line l ON l.work_line_id=w.id
LEFT JOIN sample_document d ON d.id=l.document_id AND d.kind='wage'
WHERE s.deleted=0 AND s.kind IN ('capacity','progress') AND s.source_id IN (
    SELECT id FROM sample_document WHERE kind='order' AND deleted=0 AND style_id=860723000000300)
ORDER BY s.id,w.id,l.id;

-- 9. 成品联动按 DEMO-KH-04 逐行查看来源和实存变动。调拨按两个批次分别核对，原批次为负、新批次为正。
SELECT d.number,d.kind,d.status,p.number AS source_number,l.quantity,l.price,l.amount,
       (SELECT COALESCE(SUM(e.delta),0) FROM supply_event e WHERE e.record_id=l.id AND e.lot_id=l.lot_id) AS original_lot_delta,
       (SELECT COALESCE(SUM(e.delta),0) FROM supply_event e WHERE e.record_id=l.id AND e.lot_id=l.id) AS new_lot_delta
FROM stock_document d JOIN stock_line l ON l.document_id=d.id AND l.deleted=0
LEFT JOIN stock_line parent_line ON parent_line.id=l.source_line_id AND parent_line.deleted=0
LEFT JOIN stock_document p ON p.id=parent_line.document_id AND p.deleted=0
WHERE d.deleted=0 AND l.style_id=860723000000303 ORDER BY d.id,l.biz_seq;
