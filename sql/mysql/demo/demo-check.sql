-- MySQL 8.4，只读。选中已完成仓库统一升级、已执行 demo.sql 的开发库。
-- .22 无开放平台表，.25 只计停用、未发钥、未授权的预置应用。以下只预编译固定 SELECT。
SET @demo_open_probe=IF((
    SELECT COUNT(*) FROM information_schema.tables WHERE table_schema=DATABASE()
        AND table_name IN ('open_app','open_endpoint','open_delegate')
)=3,
    'SELECT COUNT(*) INTO @demo_open_qty FROM open_app a WHERE a.id=860724000004001
        AND a.account_id=860724000004002 AND a.enabled=0 AND a.key_hash IS NULL
        AND NOT EXISTS (SELECT 1 FROM open_endpoint e WHERE e.app_id=a.id)
        AND NOT EXISTS (SELECT 1 FROM open_delegate d WHERE d.app_id=a.id)',
    'SELECT 0 INTO @demo_open_qty');
PREPARE demo_open_check FROM @demo_open_probe;
EXECUTE demo_open_check;
DEALLOCATE PREPARE demo_open_check;

-- 未装外协增量的旧库没有这两张表。仅按演示单号和有效明细统计，不依赖连续主键。
SET @demo_coop_probe=IF((
    SELECT COUNT(*) FROM information_schema.tables WHERE table_schema=DATABASE()
        AND table_name IN ('cooperation_document','cooperation_line')
)=2,
    'SELECT COALESCE(JSON_ARRAYAGG(h.kind),JSON_ARRAY()) INTO @demo_coop_kinds
     FROM cooperation_document h
     WHERE h.deleted=0 AND h.number LIKE ''DEMO-COOP-%'' AND h.number=CONCAT(''DEMO-COOP-'',UPPER(h.kind))
         AND EXISTS (SELECT 1 FROM cooperation_line l WHERE l.document_id=h.id AND l.deleted=0)',
    'SELECT JSON_ARRAY() INTO @demo_coop_kinds');
PREPARE demo_coop_check FROM @demo_coop_probe;
EXECUTE demo_coop_check;
DEALLOCATE PREPARE demo_coop_check;

-- 仅在已安装库存扩展的库核对五个新入口。隔离草稿按单号识别，页面办理的样本按备注识别。
SET @demo_ext_probe=IF(EXISTS (
    SELECT 1 FROM information_schema.tables WHERE table_schema=DATABASE() AND table_name='basic_warehouse_rule'
),
    'SELECT
      (SELECT COUNT(*) FROM basic_warehouse_rule WHERE deleted=0 AND name LIKE ''DEMO-EXT-%''),
      (SELECT COUNT(*) FROM stock_document d WHERE d.deleted=0 AND d.kind=''selfin''
       AND (d.number LIKE ''DEMO-EXT-%'' OR d.remark LIKE ''DEMO-EXT-%'')
       AND EXISTS (SELECT 1 FROM stock_line l WHERE l.document_id=d.id AND l.deleted=0 AND l.progress_id IS NOT NULL)),
      (SELECT COUNT(*) FROM cooperation_document d JOIN cooperation_line l ON l.document_id=d.id AND l.deleted=0
       WHERE d.deleted=0 AND d.status=''POSTED'' AND d.kind IN (''fabricpick'',''accessorypick'',''fabricissue'',''accessoryissue'')
         AND (d.number LIKE ''DEMO-COOP-%'' OR d.remark LIKE ''DEMO-EXT-%''
              OR EXISTS (SELECT 1 FROM cooperation_document c WHERE c.source_id=d.id AND c.deleted=0
                         AND c.remark LIKE ''DEMO-EXT-%''))),
      COUNT(IF(h.kind=''refund'',1,NULL)),COUNT(IF(h.kind=''consume'',1,NULL))
     INTO @rule_qty,@selfin_qty,@outside_qty,@refund_qty,@consume_qty
     FROM cooperation_document h
     WHERE h.deleted=0 AND (h.number LIKE ''DEMO-EXT-%'' OR h.remark LIKE ''DEMO-EXT-%'')
       AND EXISTS (SELECT 1 FROM cooperation_line l WHERE l.document_id=h.id AND l.deleted=0)',
    'SELECT 0,0,0,0,0 INTO @rule_qty,@selfin_qty,@outside_qty,@refund_qty,@consume_qty');
PREPARE demo_ext_check FROM @demo_ext_probe;
EXECUTE demo_ext_check;
DEALLOCATE PREPARE demo_ext_check;

-- 按真实来源统计 14 个入口。旧库没有财务、检验或成品月结表时跳过新表查询。
SET @demo_business_probe=IF((
    SELECT COUNT(*) FROM information_schema.tables WHERE table_schema=DATABASE()
      AND table_name IN ('finance_document','finance_line','stock_document','stock_line','stock_month')
)=5,
    'SELECT COALESCE(JSON_ARRAYAGG(x.page_no),JSON_ARRAY()) INTO @demo_business_pages FROM (
         SELECT CONCAT(''FINANCE_'',UPPER(d.kind)) AS page_no FROM finance_document d
         WHERE d.deleted=0 AND (d.number LIKE ''DEMO-BIZ-%'' OR d.remark LIKE ''DEMO-BIZ-%'')
           AND EXISTS (SELECT 1 FROM finance_line l WHERE l.document_id=d.id AND l.deleted=0)
         UNION ALL
         SELECT CONCAT(''STOCK_'',UPPER(d.kind)) FROM stock_document d
         WHERE d.deleted=0 AND d.kind IN (''factoryreject'',''allocate'',''salereturn'')
           AND (d.number LIKE ''DEMO-BIZ-%'' OR d.remark LIKE ''DEMO-BIZ-%'')
           AND EXISTS (SELECT 1 FROM stock_line l WHERE l.document_id=d.id AND l.deleted=0 AND l.lot_id IS NOT NULL
                       AND (d.kind<>''salereturn'' OR l.source_line_id IS NOT NULL))
         UNION ALL
         SELECT IF(q.kind=''FabricQuality'',''SUPPLY_FABRIC_QUALITY'',''SUPPLY_ACCESSORY_QUALITY'')
         FROM supply_record q JOIN supply_record r ON r.id=q.source_id AND r.kind=''Receipt'' AND r.deleted=0
         WHERE q.deleted=0 AND q.kind IN (''FabricQuality'',''AccessoryQuality'') AND q.inspector_id IS NOT NULL
           AND (q.number LIKE ''DEMO-BIZ-%'' OR q.remark LIKE ''DEMO-BIZ-%'')
         UNION ALL
         SELECT DISTINCT ''STOCK_MONTH'' FROM supply_event e
         JOIN (
             SELECT l.id FROM cooperation_line l JOIN cooperation_document d ON d.id=l.document_id
             WHERE d.kind IN (''processin'',''buyin'') AND l.style_id IS NOT NULL
               AND (d.number LIKE ''DEMO-COOP-%'' OR d.remark LIKE ''DEMO-COOP-%'')
             UNION ALL
             SELECT l.id FROM stock_line l JOIN stock_document d ON d.id=l.document_id
             WHERE d.kind IN (''otherin'',''selfin'',''transfer'') AND l.style_id IS NOT NULL
               AND (d.number LIKE ''DEMO-%'' OR d.remark LIKE ''DEMO-%'')
         ) lots ON lots.id=e.lot_id WHERE e.delta<>0
     ) x',
    'SELECT JSON_ARRAY() INTO @demo_business_pages');
PREPARE demo_business_check FROM @demo_business_probe;
EXECUTE demo_business_check;
DEALLOCATE PREPARE demo_business_check;

-- .43 至 .50 的七个菜单。制单与通知统计有效单据，报表分别统计带跟进记录的采购行、可试算的物料批次。
-- 旧库不引用未建表，已装菜单但未放入演示数据时仍报告缺少样本。
SET @demo_material_probe=IF((
    SELECT COUNT(*) FROM information_schema.tables WHERE table_schema=DATABASE()
      AND table_name IN ('mps_order','mps_line','notice_document','notice_line','finance_document',
                         'finance_line','purchase_progress_event','basic_workday','stock_month')
)=9,
    'SELECT
       (SELECT COUNT(*) FROM mps_order h
        JOIN trade_order t ON t.id=h.production_id AND t.deleted=0 AND t.kind=''PRODUCTION_ORDER''
        WHERE h.id=862812430000010 AND h.number=''DEMO-MPS-01'' AND h.deleted=0 AND t.order_no=''DEMO-MO-MPS''
          AND EXISTS (SELECT 1 FROM mps_line l JOIN trade_order_line s ON s.id=l.production_line_id
                      WHERE l.order_id=h.id AND l.deleted=0 AND s.order_id=t.id AND s.deleted=0)),
       (SELECT COUNT(*) FROM notice_document h
        WHERE h.id=862812440000001 AND h.kind=''fabric'' AND h.number=''DEMO-NOTICE-F'' AND h.deleted=0
          AND EXISTS (SELECT 1 FROM notice_line l WHERE l.document_id=h.id)),
       (SELECT COUNT(*) FROM notice_document h
        WHERE h.id=862812440000002 AND h.kind=''accessory'' AND h.number=''DEMO-NOTICE-A'' AND h.deleted=0
          AND EXISTS (SELECT 1 FROM notice_line l WHERE l.document_id=h.id)),
       (SELECT COUNT(*) FROM finance_document h
        WHERE h.kind=''prepayment'' AND h.deleted=0
          AND (h.id,h.number) IN ((862812450000001,''DEMO-PRE-FC''),(862812450000002,''DEMO-PRE-CO''))
          AND EXISTS (SELECT 1 FROM finance_line l WHERE l.document_id=h.id AND l.deleted=0 AND l.source_id IS NOT NULL)),
       (SELECT COUNT(*) FROM trade_order_line l JOIN trade_order h ON h.id=l.order_id AND h.deleted=0
        WHERE l.deleted=0 AND h.status IN (''APPROVED'',''FINANCED'',''CLOSED'')
          AND (l.id,h.order_no,h.kind) IN ((860724000003311,''DEMO-FC-WMS'',''FABRIC_PURCHASE''),
                                          (860724000003312,''DEMO-AC-WMS'',''ACCESSORY_PURCHASE''))
          AND EXISTS (SELECT 1 FROM purchase_progress_event e WHERE e.purchase_id=l.id AND e.order_id=h.id)),
       (SELECT COUNT(*) FROM supply_record r JOIN basic_warehouse w ON w.id=r.warehouse_id AND w.deleted=0
        WHERE w.code=''DEMO-MON-WH'' AND r.deleted=0 AND r.kind=''StockLot'' AND r.status=''POSTED''
          AND r.material_id IS NOT NULL AND r.number IN (''DEMO-MON-LOT-F'',''DEMO-MON-LOT-A'')
          AND EXISTS (SELECT 1 FROM supply_event e WHERE e.lot_id=r.id AND e.delta<>0)),
       (SELECT COUNT(*) FROM basic_workday WHERE id BETWEEN 862812480000001 AND 862812480000004
          AND work_date BETWEEN ''2026-12-31'' AND ''2027-01-03'')
     INTO @mps_qty,@notice_f_qty,@notice_a_qty,@prepayment_qty,@progress_qty,@material_month_qty,@workday_qty',
    'SELECT 0,0,0,0,0,0,0 INTO @mps_qty,@notice_f_qty,@notice_a_qty,@prepayment_qty,@progress_qty,@material_month_qty,@workday_qty');
PREPARE demo_material_check FROM @demo_material_probe;
EXECUTE demo_material_check;
DEALLOCATE PREPARE demo_material_check;

-- .60 新报表从已有来源读取，不用事先写入成本确认。仅对具备对应结构的库查询专用样本。
SET @demo_execution_probe=IF((
    SELECT COUNT(*) FROM information_schema.tables WHERE table_schema=DATABASE()
      AND table_name IN ('mps_order','mps_line','mps_cost','finance_entry','finance_document',
                         'trade_order','trade_order_line','trade_order_bom')
)=8,
    'SELECT
       (SELECT COUNT(*) FROM trade_order h
        WHERE h.id=862812560000001 AND h.order_no=''DEMO-MO-TRACK'' AND h.kind=''PRODUCTION_ORDER''
          AND h.deleted=0 AND h.status IN (''APPROVED'',''FINANCED'',''CLOSED'')
          AND EXISTS (SELECT 1 FROM trade_order_line l WHERE l.order_id=h.id AND l.deleted=0)
          AND EXISTS (SELECT 1 FROM trade_order_bom b WHERE b.order_id=h.id AND b.deleted=0)),
       (SELECT COUNT(*) FROM finance_entry e JOIN finance_document d ON d.id=e.document_id
        WHERE d.deleted=0 AND d.currency_code=''DEMO-CNY''
          AND d.number IN (''DEMO-LDG-P1'',''DEMO-LDG-P2'',''DEMO-LDG-R1'',''DEMO-LDG-R2'')),
       (SELECT COUNT(*) FROM mps_order h JOIN trade_order t ON t.id=h.production_id AND t.deleted=0
        WHERE h.id=862812590000030 AND h.deleted=0 AND h.status=''APPROVED'' AND h.number=''DEMO-MPS-COST''
          AND t.kind=''PRODUCTION_ORDER'' AND t.order_no=''DEMO-COST-MO''
          AND EXISTS (SELECT 1 FROM mps_line l WHERE l.order_id=h.id AND l.deleted=0))
     INTO @track_orders,@ledger_entries,@cost_sources',
    'SELECT 0,0,0 INTO @track_orders,@ledger_entries,@cost_sources');
PREPARE demo_execution_check FROM @demo_execution_probe;
EXECUTE demo_execution_check;
DEALLOCATE PREPARE demo_execution_check;

-- 排产档案升级后核对节点/流程/周期样本、重复/断链引用及历史纯文本订单留存。旧库缺表时跳过。
SET @aps_installed=IF((
    SELECT COUNT(*) FROM information_schema.tables WHERE table_schema=DATABASE()
      AND table_name IN (
          'aps_node','aps_node_ref','partner_factory_node',
          'aps_workflow','aps_workflow_row','aps_workflow_row_ref','aps_workflow_child',
          'aps_workflow_calc','aps_workflow_term',
          'aps_period','aps_period_category','aps_period_row','aps_period_child'
      )
)=13 AND (
    SELECT COUNT(*) FROM information_schema.columns WHERE table_schema=DATABASE()
      AND ((table_name='trade_order' AND column_name='period_id')
           OR (table_name='trade_order_milestone' AND column_name IN ('node_id','workflow_row_id','manual_adjusted_flag')))
)=4, 1, 0);
SET @aps_demo_ready=IF(@aps_installed=1 AND EXISTS (
    SELECT 1 FROM config WHERE config_key='demo.aps.1228' AND deleted=0
), 1, 0);
SET @demo_aps_probe=IF(@aps_installed=1,
    'SELECT
      (SELECT COUNT(*) FROM aps_node WHERE deleted=0 AND id BETWEEN 860728000007001 AND 860728000007999),
      (SELECT COUNT(*) FROM aps_workflow WHERE deleted=0 AND id BETWEEN 860728000007001 AND 860728000007999),
      (SELECT COUNT(*) FROM aps_period WHERE deleted=0 AND id BETWEEN 860728000007001 AND 860728000007999),
      (
        (SELECT COUNT(*) FROM (SELECT node_id,ref_type,ref_id FROM aps_node_ref WHERE deleted=0 GROUP BY node_id,ref_type,ref_id HAVING COUNT(*)>1) d1)
        + (SELECT COUNT(*) FROM (SELECT factory_id,node_id FROM partner_factory_node WHERE deleted=0 GROUP BY factory_id,node_id HAVING COUNT(*)>1) d2)
        + (SELECT COUNT(*) FROM (SELECT workflow_id,node_id FROM aps_workflow_row WHERE deleted=0 GROUP BY workflow_id,node_id HAVING COUNT(*)>1) d3)
        + (SELECT COUNT(*) FROM (SELECT workflow_row_id,ref_type,ref_id FROM aps_workflow_row_ref WHERE deleted=0 GROUP BY workflow_row_id,ref_type,ref_id HAVING COUNT(*)>1) d4)
        + (SELECT COUNT(*) FROM (SELECT workflow_row_id,node_id FROM aps_workflow_child WHERE deleted=0 GROUP BY workflow_row_id,node_id HAVING COUNT(*)>1) d5)
        + (SELECT COUNT(*) FROM (SELECT calc_id,workflow_row_id FROM aps_workflow_term WHERE deleted=0 GROUP BY calc_id,workflow_row_id HAVING COUNT(*)>1) d6)
        + (SELECT COUNT(*) FROM (SELECT period_id,category_id FROM aps_period_category WHERE deleted=0 GROUP BY period_id,category_id HAVING COUNT(*)>1) d7)
        + (SELECT COUNT(*) FROM (SELECT period_id,workflow_row_id FROM aps_period_row WHERE deleted=0 GROUP BY period_id,workflow_row_id HAVING COUNT(*)>1) d8)
        + (SELECT COUNT(*) FROM (SELECT period_row_id,workflow_child_id FROM aps_period_child WHERE deleted=0 GROUP BY period_row_id,workflow_child_id HAVING COUNT(*)>1) d9)
      ),
      (
        (SELECT COUNT(*) FROM partner_factory_node fn LEFT JOIN partner_factory f ON f.id=fn.factory_id AND f.deleted=0 LEFT JOIN aps_node n ON n.id=fn.node_id AND n.deleted=0 WHERE fn.deleted=0 AND (f.id IS NULL OR n.id IS NULL))
        + (SELECT COUNT(*) FROM aps_workflow_row r LEFT JOIN aps_workflow w ON w.id=r.workflow_id AND w.deleted=0 LEFT JOIN aps_node n ON n.id=r.node_id AND n.deleted=0 WHERE r.deleted=0 AND (w.id IS NULL OR n.id IS NULL))
        + (SELECT COUNT(*) FROM aps_workflow_child c LEFT JOIN aps_workflow_row r ON r.id=c.workflow_row_id AND r.deleted=0 LEFT JOIN aps_node n ON n.id=c.node_id AND n.deleted=0 WHERE c.deleted=0 AND (r.id IS NULL OR n.id IS NULL))
        + (SELECT COUNT(*) FROM aps_period p LEFT JOIN aps_workflow w ON w.id=p.workflow_id AND w.deleted=0 WHERE p.deleted=0 AND w.id IS NULL)
        + (SELECT COUNT(*) FROM aps_period_category pc LEFT JOIN aps_period p ON p.id=pc.period_id AND p.deleted=0 LEFT JOIN product_category c ON c.id=pc.category_id AND c.deleted=0 WHERE pc.deleted=0 AND (p.id IS NULL OR c.id IS NULL))
        + (SELECT COUNT(*) FROM aps_period_row pr LEFT JOIN aps_period p ON p.id=pr.period_id AND p.deleted=0 LEFT JOIN aps_workflow_row r ON r.id=pr.workflow_row_id AND r.deleted=0 WHERE pr.deleted=0 AND (p.id IS NULL OR r.id IS NULL))
        + (SELECT COUNT(*) FROM aps_period_child pc LEFT JOIN aps_period_row pr ON pr.id=pc.period_row_id AND pr.deleted=0 LEFT JOIN aps_workflow_child wc ON wc.id=pc.workflow_child_id AND wc.deleted=0 WHERE pc.deleted=0 AND (pr.id IS NULL OR wc.id IS NULL))
      ),
      (SELECT IF(EXISTS (
           SELECT 1 FROM trade_order o
           WHERE o.id=860724000002300 AND o.order_no=''DEMO-MO-BOM'' AND o.deleted=0
             AND o.period_id IS NULL AND o.period_name=''常规'' AND o.cycle_days=18
             AND (SELECT COUNT(*) FROM trade_order_milestone m
                  WHERE m.order_id=o.id AND m.deleted=0 AND m.node_id IS NULL
                    AND m.workflow_row_id IS NULL AND m.manual_adjusted_flag=0)=4
       ), 1, 0)),
      (SELECT IF(
           (SELECT COUNT(DISTINCT order_type) FROM aps_workflow WHERE deleted=0 AND id BETWEEN 860728000007001 AND 860728000007999 AND order_type IN (0,1,2))=3
           AND (SELECT COUNT(*) FROM aps_period WHERE deleted=0 AND id BETWEEN 860728000007001 AND 860728000007999 AND disabled_flag=0)>=1
           AND (SELECT COUNT(*) FROM aps_period WHERE deleted=0 AND id BETWEEN 860728000007001 AND 860728000007999 AND disabled_flag=1)>=1,
       1, 0)),
      (SELECT IF(EXISTS (
           SELECT 1 FROM trade_order o
           WHERE o.id=860728000007301 AND o.order_no=''DEMO-MO-APS'' AND o.deleted=0
             AND o.period_id=860728000007201
             AND (SELECT COUNT(*) FROM trade_order_milestone m WHERE m.order_id=o.id AND m.deleted=0 AND m.workflow_row_id IS NOT NULL AND m.manual_adjusted_flag=0)=1
             AND (SELECT COUNT(*) FROM trade_order_milestone m WHERE m.order_id=o.id AND m.deleted=0 AND m.workflow_row_id IS NOT NULL AND m.manual_adjusted_flag=1)=1
             AND (SELECT COUNT(*) FROM trade_order_milestone m WHERE m.order_id=o.id AND m.deleted=0 AND m.node_id IS NULL AND m.workflow_row_id IS NULL)=1
       ), 1, 0)),
      (
        (SELECT COUNT(*) FROM aps_workflow_row r WHERE r.deleted=0 AND (
             (r.schedule_type=1 AND (r.previous_row_id IS NOT NULL OR r.next_row_id IS NOT NULL))
             OR (r.schedule_type<>1 AND r.previous_row_id IS NOT NULL AND r.next_row_id IS NOT NULL)
             OR (r.control_row_id IS NOT NULL AND r.control_row_id IN (r.id, COALESCE(r.previous_row_id, 0), COALESCE(r.next_row_id, 0)))
         ))
        + (SELECT COUNT(*) FROM aps_node n WHERE n.deleted=0 AND (
             (n.online_flag=1 AND (n.source_type IS NULL OR n.source_type<>3 OR n.process_id IS NOT NULL))
             OR (n.close_need_qty_flag IS NOT NULL AND (n.source_type IS NULL OR n.source_type NOT IN (11,12)))
             OR (n.qty_source IS NOT NULL AND (n.source_type IS NULL OR n.source_type<>40))
             OR (n.actual_rate_type IS NOT NULL AND (n.source_type IS NULL OR n.source_type NOT IN (5,17)))
         ))
      )
     INTO @aps_node_qty,@aps_workflow_qty,@aps_period_qty,@aps_dup_ref_qty,@aps_orphan_ref_qty,
          @aps_legacy_order_ok,@aps_period_status_ok,@aps_bound_order_ok,@aps_rule_conflict_qty',
    'SELECT 0,0,0,0,0,0,0,0,0 INTO @aps_node_qty,@aps_workflow_qty,@aps_period_qty,@aps_dup_ref_qty,@aps_orphan_ref_qty,@aps_legacy_order_ok,@aps_period_status_ok,@aps_bound_order_ok,@aps_rule_conflict_qty');
PREPARE demo_aps_check FROM @demo_aps_probe;
EXECUTE demo_aps_check;
DEALLOCATE PREPARE demo_aps_check;

-- 逐页复核，包括隐藏菜单。「未登记」提醒后续开发者给新菜单补充样本及校验。
WITH demo_skus AS (
    SELECT s.id,s.tag_price,s.out_price,s.cost_price,s.price_approved_flag
    FROM product_sku s
    JOIN product_item i ON i.id=s.item_id AND i.deleted=0 AND i.owner_set_id IS NULL
    JOIN product_item_color c ON c.id=s.item_color_id AND c.item_id=i.id AND c.deleted=0
    JOIN product_item_size z ON z.id=s.item_size_id AND z.item_id=i.id AND z.deleted=0
    WHERE s.deleted=0 AND i.code LIKE 'DEMO-KH-%' AND s.barcode LIKE 'DEMO-SKU-%'
), samples AS (
    SELECT 'OPEN_PLATFORM' AS page_no,@demo_open_qty AS qty
    UNION ALL SELECT 'APS_NODE',@aps_node_qty
    UNION ALL SELECT 'APS_WORKFLOW',@aps_workflow_qty
    UNION ALL SELECT 'APS_PERIOD',@aps_period_qty
    UNION ALL SELECT 'PRODUCT_BARCODE',COUNT(*) FROM demo_skus
    UNION ALL SELECT 'PRODUCT_PRICE',COUNT(*) FROM demo_skus
        WHERE tag_price IS NOT NULL OR out_price IS NOT NULL OR cost_price IS NOT NULL OR price_approved_flag=1
    UNION ALL SELECT b.page_no COLLATE utf8mb4_0900_as_cs,COUNT(*)
        FROM JSON_TABLE(@demo_business_pages,'$[*]' COLUMNS(page_no VARCHAR(64) PATH '$')) b
        WHERE b.page_no<>'FINANCE_PREPAYMENT' GROUP BY b.page_no
    UNION ALL SELECT 'MPS_ORDER',@mps_qty
    UNION ALL SELECT 'NOTICE_FABRIC',@notice_f_qty
    UNION ALL SELECT 'NOTICE_ACCESSORY',@notice_a_qty
    UNION ALL SELECT 'FINANCE_PREPAYMENT',@prepayment_qty
    UNION ALL SELECT 'PURCHASE_PROGRESS',@progress_qty
    UNION ALL SELECT 'STOCK_MATERIAL_MONTH',@material_month_qty
    UNION ALL SELECT 'BASIC_WORKDAY',@workday_qty
    UNION ALL SELECT 'ORDER_TRACK',@track_orders
    UNION ALL SELECT 'FINANCE_LEDGER',@ledger_entries
    UNION ALL SELECT 'MPS_COST',@cost_sources
    UNION ALL SELECT 'BASIC_WAREHOUSE_RULE',@rule_qty
    UNION ALL SELECT 'STOCK_SELFIN',@selfin_qty
    UNION ALL SELECT 'COOPERATION_OUTSIDE',@outside_qty
    UNION ALL SELECT 'COOPERATION_REFUND',@refund_qty
    UNION ALL SELECT 'COOPERATION_CONSUME',@consume_qty
    UNION ALL
    SELECT CONCAT('COOPERATION_',UPPER(kind)) COLLATE utf8mb4_0900_as_cs,COUNT(*)
    FROM JSON_TABLE(@demo_coop_kinds,'$[*]' COLUMNS(kind VARCHAR(32) PATH '$')) AS coop GROUP BY kind
    UNION ALL
    SELECT 'USER_GROUP', COUNT(*) FROM `user_group` WHERE id BETWEEN 860723000000001 AND 860723000009999
    UNION ALL
    SELECT 'USER', COUNT(*) FROM `user` WHERE deleted=0 AND id BETWEEN 860723000000001 AND 860723000009999
    UNION ALL
    SELECT 'DEPARTMENT', COUNT(*) FROM `department` WHERE deleted=0 AND id BETWEEN 860723000000001 AND 860723000009999
    UNION ALL
    SELECT 'POSITION', COUNT(*) FROM `position` WHERE deleted=0 AND id BETWEEN 860723000000001 AND 860723000009999
    UNION ALL
    SELECT 'ROLE', COUNT(*) FROM `role` WHERE deleted=0 AND id BETWEEN 860723000000001 AND 860723000009999
    UNION ALL
    SELECT 'MESSAGE', COUNT(*) FROM `business_message` WHERE deleted=0 AND id BETWEEN 860723000000001 AND 860723000009999
    UNION ALL
    SELECT 'SUPPORT_CHANGE_LOG', COUNT(*) FROM `change_log` WHERE deleted=0 AND id BETWEEN 860723000000001 AND 860723000009999
    UNION ALL
    SELECT 'SUPPORT_CONFIG', COUNT(*) FROM `config` WHERE deleted=0 AND create_by=860723000000030 AND config_key LIKE 'demo.%'
    UNION ALL
    SELECT 'SUPPORT_DATA_CHANGE_LOG', COUNT(*) FROM `data_change_log` WHERE deleted=0 AND id BETWEEN 860723000000001 AND 860723000009999
    UNION ALL
    SELECT 'SUPPORT_DICT', COUNT(*) FROM `dict_data` WHERE deleted=0 AND id BETWEEN 860723000000001 AND 860723000009999
    UNION ALL
    SELECT 'SUPPORT_ERROR_LOG', COUNT(*) FROM `error_log` WHERE deleted=0 AND id BETWEEN 860723000000001 AND 860723000009999
    UNION ALL
    SELECT 'SUPPORT_FEEDBACK', COUNT(*) FROM `feedback` WHERE deleted=0 AND id BETWEEN 860723000000001 AND 860723000009999
    UNION ALL
    SELECT 'SUPPORT_FILE', COUNT(*) FROM `file` WHERE deleted=0 AND id BETWEEN 860723000000001 AND 860723000009999
    UNION ALL
    SELECT 'SUPPORT_HELP_DOC_MANAGEMENT', COUNT(*) FROM `help_doc` WHERE deleted=0 AND id BETWEEN 860723000000001 AND 860723000009999
    UNION ALL
    SELECT 'SUPPORT_LOGIN_LOG', COUNT(*) FROM `login_log` WHERE deleted=0 AND id BETWEEN 860723000000001 AND 860723000009999
    UNION ALL
    SELECT 'SUPPORT_OPERATE_LOG', COUNT(*) FROM `operate_log` WHERE deleted=0 AND id BETWEEN 860723000000001 AND 860723000009999
    UNION ALL
    SELECT 'PRODUCT_CATEGORY', COUNT(*) FROM `product_category` WHERE deleted=0 AND id BETWEEN 860723000000001 AND 860723000009999
    UNION ALL
    SELECT 'PRODUCT_STYLE', COUNT(*) FROM `product_style` WHERE deleted=0 AND id BETWEEN 860723000000001 AND 860723000009999
    UNION ALL
    SELECT 'PRODUCT_BRAND', COUNT(*) FROM `product_brand` WHERE deleted=0 AND id BETWEEN 860723000000001 AND 860723000009999
    UNION ALL
    SELECT 'PRODUCT_COLOR', COUNT(*) FROM `product_color` WHERE deleted=0 AND id BETWEEN 860723000000001 AND 860723000009999
    UNION ALL
    SELECT 'PRODUCT_SIZE_GROUP', COUNT(*) FROM `product_size_group` WHERE deleted=0 AND id BETWEEN 860723000000001 AND 860723000009999
    UNION ALL
    SELECT 'PRODUCT_ITEM', COUNT(*) FROM `product_item` WHERE deleted=0 AND id BETWEEN 860723000000001 AND 860723000009999
    UNION ALL
    SELECT 'MATERIAL_CATEGORY', COUNT(*) FROM `material_category` WHERE deleted=0 AND id BETWEEN 860723000000001 AND 860723000009999
    UNION ALL
    SELECT 'MATERIAL_CONVERSION', COUNT(*) FROM `material_conversion` WHERE deleted=0 AND id BETWEEN 860723000000001 AND 860723000009999
    UNION ALL
    SELECT 'MATERIAL_ITEM', COUNT(*) FROM `material_item` WHERE deleted=0 AND accessory_flag=0 AND id BETWEEN 860723000000001 AND 860723000009999
    UNION ALL
    SELECT 'MATERIAL_ACCESSORY', COUNT(*) FROM `material_item` WHERE deleted=0 AND accessory_flag=1 AND id BETWEEN 860723000000001 AND 860723000009999
    UNION ALL
    SELECT 'PARTNER_FACTORY_CATEGORY', COUNT(*) FROM `partner_category` WHERE deleted=0 AND category_type=2 AND id BETWEEN 860723000000001 AND 860723000009999
    UNION ALL
    SELECT 'PARTNER_SUPPLIER_CATEGORY', COUNT(*) FROM `partner_category` WHERE deleted=0 AND category_type=1 AND id BETWEEN 860723000000001 AND 860723000009999
    UNION ALL
    SELECT 'PARTNER_FACTORY', COUNT(*) FROM `partner_factory` WHERE deleted=0 AND id BETWEEN 860723000000001 AND 860723000009999
    UNION ALL
    SELECT 'PARTNER_SUPPLIER', COUNT(*) FROM `partner_supplier` WHERE deleted=0 AND id BETWEEN 860723000000001 AND 860723000009999
    UNION ALL
    SELECT 'BASIC_CURRENCY', COUNT(*) FROM `basic_currency` WHERE deleted=0 AND id BETWEEN 860723000001000 AND 860723000001099
    UNION ALL
    SELECT 'BASIC_COUNTRY', COUNT(*) FROM `basic_country` WHERE deleted=0 AND id BETWEEN 860723000001000 AND 860723000001099
    UNION ALL
    SELECT 'BASIC_COMPANY', COUNT(*) FROM `basic_company` WHERE deleted=0 AND id BETWEEN 860723000001000 AND 860723000001099
    UNION ALL
    SELECT 'BASIC_TRANSPORT', COUNT(*) FROM `basic_transport` WHERE deleted=0 AND id BETWEEN 860724000001001 AND 860724000002100
    UNION ALL
    SELECT 'BASIC_DELIVERY_ADDRESS', COUNT(*) FROM `basic_delivery_address` WHERE deleted=0 AND id BETWEEN 860724000001001 AND 860724000002100
    UNION ALL
    SELECT 'BASIC_DELIVERY_CATEGORY', COUNT(*) FROM `basic_delivery_category` WHERE deleted=0 AND id BETWEEN 860724000001001 AND 860724000002100
    UNION ALL
    SELECT 'BASIC_DELIVERY_COMPANY', COUNT(*) FROM `basic_delivery_company` WHERE deleted=0 AND id BETWEEN 860724000001001 AND 860724000002100
    UNION ALL
    SELECT 'PARTNER_SUPPLIER_ADDRESS', COUNT(*) FROM `partner_supplier_address` WHERE deleted=0 AND id BETWEEN 860724000001001 AND 860724000002100
    UNION ALL
    SELECT 'CUSTOMER_ARCHIVE', COUNT(*) FROM `customer_archive` WHERE deleted=0 AND id IN (860724000002030,860724000003101)
    UNION ALL
    SELECT 'BASIC_COVENANT', COUNT(*) FROM `basic_covenant` WHERE deleted=0 AND id BETWEEN 860724000001001 AND 860724000002100
    UNION ALL
    SELECT 'BASIC_BANK_ACCOUNT', COUNT(*) FROM `basic_bank_account` WHERE deleted=0 AND id BETWEEN 860724000001001 AND 860724000002100
    UNION ALL
    SELECT 'PRODUCT_STANDARD', COUNT(*) FROM `product_standard` WHERE deleted=0 AND id BETWEEN 860724000001001 AND 860724000002100
    UNION ALL
    SELECT 'PROCESS_GROUP', COUNT(*) FROM `process_group` WHERE deleted=0 AND id BETWEEN 860724000003001 AND 860724000003018
    UNION ALL
    SELECT 'PROCESS_OPERATION', COUNT(*) FROM `process_operation` WHERE deleted=0 AND id BETWEEN 860724000003001 AND 860724000003018
    UNION ALL
    SELECT 'PROCESS_OUTSOURCE', COUNT(*) FROM `process_outsource` WHERE deleted=0 AND id BETWEEN 860724000003001 AND 860724000003018
    UNION ALL
    SELECT 'PROCESS_PART', COUNT(*) FROM `process_part` WHERE deleted=0 AND id BETWEEN 860724000003001 AND 860724000003018
    UNION ALL
    SELECT kind COLLATE utf8mb4_0900_as_cs, COUNT(*) FROM trade_order WHERE deleted=0 AND id BETWEEN 860724000002040 AND 860724000003302
        AND order_no LIKE 'DEMO-%' GROUP BY kind
    UNION ALL
    SELECT 'MATERIAL_PLAN', COUNT(DISTINCT t.id) FROM trade_order t
        JOIN trade_order_bom b ON b.order_id=t.id AND b.deleted=0
        JOIN trade_order_line l ON l.order_id=t.id AND l.item_id=b.item_id AND l.deleted=0
        WHERE t.kind='PRODUCTION_ORDER' AND t.status='APPROVED' AND t.deleted=0
          AND t.id BETWEEN 860724000002040 AND 860724000003302 AND t.order_no LIKE 'DEMO-%'
    UNION ALL
    SELECT 'BASIC_WAREHOUSE',COUNT(*) FROM basic_warehouse WHERE id IN (860724000003401,860724000003405) AND deleted=0
    UNION ALL
    SELECT CONCAT('SUPPLY_',UPPER(kind)) COLLATE utf8mb4_0900_as_cs, COUNT(*) FROM supply_record
        WHERE id BETWEEN 860724000003401 AND 860724000003440 AND deleted=0 AND number LIKE 'DEMO-WMS-%'
        GROUP BY kind
    UNION ALL
    SELECT 'SUPPLY_INVENTORY',COUNT(*) FROM supply_record
        WHERE id IN (860724000003412,860724000003422) AND kind='Inbound' AND status='POSTED' AND deleted=0
),
coverage AS (
    SELECT m.id,m.menu_no,m.menu_name,p.qty,CASE
        WHEN p.qty>0 THEN '已有样本'
        WHEN m.menu_no IN ('MENU','SUPPORT_CODE_GENERATOR','SUPPORT_BIZ_NO') THEN '读取系统定义'
        WHEN m.menu_no IN ('SUPPORT_HEART_BEAT','SUPPORT_RELOAD','SUPPORT_SERIAL_NUMBER','SUPPORT_CACHE',
            'SUPPORT_LEVEL3PROTECT_CONFIG','SUPPORT_API_ENCRYPT') THEN '仅用运行环境'
        WHEN p.qty=0 OR m.menu_no LIKE 'SUPPLY%' OR m.menu_no REGEXP '^COOPERATION_'
            OR m.menu_no IN ('APS_NODE','APS_WORKFLOW','APS_PERIOD')
            OR m.menu_no IN ('FINANCE_PAYABLEOPENING','FINANCE_PAYABLEADJUST','FINANCE_PAYABLEEXPENSE',
                'FINANCE_RECEIVABLEOPENING','FINANCE_ADVANCE','FINANCE_RECEIVABLEADJUST',
                'STOCK_FACTORYREJECT','STOCK_ALLOCATE','STOCK_SALERETURN','STOCK_MONTH') OR m.menu_no IN
            ('FABRIC_PURCHASE','ACCESSORY_PURCHASE','PRODUCTION_ORDER','FABRIC_REQUISITION','ACCESSORY_REQUISITION')
            THEN '缺少样本'
        ELSE '未登记' END AS result
    FROM menu m LEFT JOIN samples p ON m.menu_no=p.page_no WHERE m.menu_type=2 AND m.deleted=0
)
SELECT menu_no,menu_name,qty,result,COUNT(*) OVER (PARTITION BY result) AS same_result_pages
FROM coverage ORDER BY FIELD(result,'缺少样本','未登记','已有样本','读取系统定义','仅用运行环境'),id;

-- 按原始样本状态核对。已在页面处理过的演示业务也会出现差异，不会在重放时自动恢复。
WITH records AS (
    SELECT * FROM supply_record WHERE id BETWEEN 860724000003401 AND 860724000003440
        AND deleted=0 AND number LIKE 'DEMO-WMS-%'
), events AS (
    SELECT e.* FROM supply_event e JOIN records r ON r.id=e.record_id
), checks AS (
    SELECT '停用演示人员' AS item, 2 AS expected, COUNT(*) AS actual FROM user
        WHERE id IN (860723000000030,860723000000031) AND disabled_flag=1 AND administrator_flag=0 AND deleted=0
    UNION ALL SELECT '演示员工绑定角色',0,COUNT(*) FROM user_role WHERE user_id IN (860723000000030,860723000000031)
    UNION ALL SELECT '演示员工直接授权',0,COUNT(*) FROM user_direct_permission WHERE user_id IN (860723000000030,860723000000031) AND deleted=0
    UNION ALL SELECT '演示角色授予菜单',0,COUNT(*) FROM role_menu WHERE role_id=860723000000034
    UNION ALL SELECT '备料仓直属库位',2,COUNT(*) FROM basic_location WHERE warehouse_id=860724000003401 AND id IN (860724000003402,860724000003408) AND deleted=0
    UNION ALL SELECT '示例文件',7,COUNT(*) FROM file WHERE id BETWEEN 860723000000130 AND 860723000000136
        AND file_key LIKE 'private/common/di-plus-demo/%' AND deleted=0
    UNION ALL SELECT '工序及部位绑定',3,COUNT(*) FROM process_operation_part p
        JOIN process_operation o ON o.id=p.operation_id AND o.deleted=0
        JOIN process_part b ON b.id=p.part_id AND b.deleted=0
        JOIN process_group g ON g.id=o.group_id AND g.deleted=0
        JOIN process_category c ON c.id=o.category_id AND c.deleted=0
        WHERE p.id BETWEEN 860724000003013 AND 860724000003015 AND p.deleted=0
    UNION ALL SELECT '客户成品仓、科目和品牌',1,COUNT(*) FROM customer_archive c
        JOIN basic_warehouse w ON w.customer_id=c.id AND c.warehouse_id=w.id AND w.type=1 AND w.enabled=1 AND w.deleted=0
        JOIN records a ON a.id=c.voucher_subject_id AND a.kind='Subject' AND a.status='APPROVED'
        JOIN customer_brand b ON b.customer_id=c.id AND b.deleted=0
        JOIN product_item_customer i ON i.customer_id=c.id AND i.item_id=860723000000303 AND i.deleted=0
        WHERE c.id=860724000003101 AND c.deleted=0
    UNION ALL SELECT '仓储关联订单行',3,COUNT(*) FROM trade_order o
        JOIN trade_order_line l ON l.order_id=o.id AND l.deleted=0 AND l.quantity=o.total_qty AND l.amount=o.total_amount
        WHERE o.id BETWEEN 860724000003300 AND 860724000003302 AND o.status='APPROVED' AND o.deleted=0
    UNION ALL SELECT '仓储执行种类',20,COUNT(DISTINCT kind) FROM records
    UNION ALL SELECT '分批记录',29,COUNT(*) FROM records
    UNION ALL SELECT '状态事件',68,COUNT(*) FROM events
    UNION ALL SELECT '缺失版本或审计归属',0,COUNT(*) FROM records r
        WHERE (SELECT COUNT(*) FROM events e WHERE e.record_id=r.id)<>r.version+1
           OR NOT EXISTS (SELECT 1 FROM events e WHERE e.record_id=r.id AND e.record_version=r.version
                AND e.operator_id=COALESCE(r.update_by,r.create_by) AND e.event_time=COALESCE(r.update_time,r.create_time))
           OR NOT EXISTS (SELECT 1 FROM user u WHERE u.id=r.create_by AND u.department_id=r.department_id)
    UNION ALL SELECT '缺失下游来源',0,COUNT(*) FROM records r LEFT JOIN records o ON o.id=r.source_id
        WHERE r.source_id IS NOT NULL AND o.id IS NULL
    UNION ALL SELECT '不匹配的采购来源',0,COUNT(*) FROM records r
        WHERE r.purchase_id IS NOT NULL AND NOT EXISTS (SELECT 1 FROM trade_order_line l WHERE l.id=r.purchase_id
            AND l.order_id=r.purchase_order_id AND l.item_id=r.material_id AND l.spec=r.spec COLLATE utf8mb4_0900_as_cs AND l.color_code=r.color COLLATE utf8mb4_0900_as_cs
            AND l.unit_name=r.unit COLLATE utf8mb4_0900_as_cs AND l.price=r.unit_cost AND l.deleted=0)
    UNION ALL SELECT '库存及在途对应生产需求',2,COUNT(*) FROM records r
        JOIN trade_order_bom b ON b.id=r.bom_id AND b.order_id=r.order_id AND b.material_id=r.material_id AND b.deleted=0
        JOIN trade_order_line l ON l.id=r.style_line_id AND l.order_id=r.order_id AND l.item_id=b.item_id AND l.deleted=0
        WHERE r.kind IN ('Hold','Transit') AND r.status='APPROVED'
    UNION ALL SELECT '面料实存（米）',50,SUM(delta) FROM events WHERE lot_id=860724000003412
    UNION ALL SELECT '纽扣实存（粒）',640,SUM(delta) FROM events WHERE lot_id=860724000003422
    UNION ALL SELECT '面料未领抵扣（米）',15,SUM(IF(kind='Issue',-quantity,quantity)) FROM records
        WHERE kind IN ('Hold','Transit','Issue') AND status IN ('APPROVED','POSTED')
    UNION ALL SELECT '净领料（米，不计补料）',17,SUM(IF(kind='Issue',quantity,-quantity)) FROM records
        WHERE kind IN ('Issue','Refund') AND status='POSTED'
    UNION ALL SELECT 'BOM 版本用料',4,MAX(JSON_LENGTH(revision)) FROM records WHERE id=860724000003430
    UNION ALL SELECT '日排产不超产能',1,COUNT(*) FROM records r JOIN partner_factory_line l
        ON l.factory_id=r.factory_id AND l.id=r.line_id AND l.deleted=0
        WHERE r.kind='Schedule' AND r.quantity<=r.capacity
    UNION ALL SELECT '外发结算金额',98.8,SUM(a.amount) FROM records a
        JOIN records b ON a.source_id=b.id AND b.kind='Accept' AND a.quantity=b.quantity-b.rejected
        JOIN records c ON b.source_id=c.id AND c.kind='Outsource' AND c.process_id=b.process_id
        JOIN records d ON c.source_id=d.id AND d.kind='Rate' AND d.price=a.price
        WHERE a.kind='Settlement' AND a.status='POSTED'
    UNION ALL SELECT '已过账应付减已过账付款',498.8,SUM(IF(kind='Payment',-amount,amount)) FROM records
        WHERE kind IN ('Settlement','Payment') AND status='POSTED'
    UNION ALL SELECT '排产档案重复有效引用',0,@aps_dup_ref_qty
    UNION ALL SELECT '排产档案无效或断链引用',0,@aps_orphan_ref_qty
    UNION ALL SELECT '排产演示节点与流程结构规则冲突',0,@aps_rule_conflict_qty
    UNION ALL SELECT '历史订单 DEMO-MO-BOM 保留原值与空来源',IF(@aps_installed=1,1,0),@aps_legacy_order_ok
    UNION ALL SELECT '排产三类流程与启禁用周期样本',IF(@aps_demo_ready=1,1,0),@aps_period_status_ok
    UNION ALL SELECT '绑定周期演示订单与三态里程碑',IF(@aps_demo_ready=1,1,0),@aps_bound_order_ok
)
SELECT item,TRIM(TRAILING '.' FROM TRIM(TRAILING '0' FROM CAST(expected AS CHAR))) AS expected,
       TRIM(TRAILING '.' FROM TRIM(TRAILING '0' FROM CAST(actual AS CHAR))) AS actual,
       IF(expected=actual,'符合','请复核') AS result FROM checks;
