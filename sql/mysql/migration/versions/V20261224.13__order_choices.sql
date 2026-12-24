-- V20261224.13 三单常用项。前置 .12 和往来单位字典。执行前备份并停写字典。
-- 按编码与选项值、名称判重，不覆盖禁用和历史项。中断回滚事务后复查，再按版本重试。
START TRANSACTION;
SET @order_dict_base = (SELECT COALESCE(MAX(id),0) FROM dict);
INSERT INTO dict(id, dict_code, dict_name)
SELECT @order_dict_base + ROW_NUMBER() OVER (ORDER BY seed.code), seed.code, seed.title
FROM (VALUES
    ROW('order_po', '生产订单 · 常用 PO'),
    ROW('order_class', '生产订单 · 订单类别'),
    ROW('order_priority', '生产订单 · 优先级'),
    ROW('order_difficulty', '生产订单 · 生产难度'),
    ROW('order_period', '生产订单 · 周期方案'),
    ROW('order_purchase_type', '采购单 · 采购类型'),
    ROW('order_production_type', '生产订单 · 订单类型'),
    ROW('order_mate_source', '采购单 · 物料来源'),
    ROW('order_price_type', '采购单 · 价格类型'),
    ROW('order_unit_size', '生产订单 · 尺寸单位'),
    ROW('order_stage', '生产订单 · 周期节点')
) AS seed(code,title)
WHERE NOT EXISTS (SELECT 1 FROM dict d WHERE d.dict_code=seed.code);
SET @order_data_base = (SELECT COALESCE(MAX(id),0) FROM dict_data);
INSERT INTO dict_data(id,dict_id,data_value,data_label,sort_order)
SELECT @order_data_base + ROW_NUMBER() OVER (ORDER BY d.id,seed.position_no), d.id, seed.label, seed.label, seed.position_no
FROM (VALUES
    ROW('order_po', '淘宝', 1),
    ROW('order_po', '海外', 2),
    ROW('order_po', '官方', 3),
    ROW('order_class', '服装', 1),
    ROW('order_class', '假发', 2),
    ROW('order_class', '鞋', 3),
    ROW('order_class', '配件', 4),
    ROW('order_class', '直销品', 5),
    ROW('order_class', '娃/娃衣', 6),
    ROW('order_priority', '1', 1),
    ROW('order_priority', '2', 2),
    ROW('order_priority', '3', 3),
    ROW('order_priority', '4', 4),
    ROW('order_difficulty', '简单', 1),
    ROW('order_difficulty', '常规', 2),
    ROW('order_difficulty', '复杂', 3),
    ROW('order_period', '常规', 1),
    ROW('order_period', '加急', 2),
    ROW('order_purchase_type', '跟单采购', 1),
    ROW('order_purchase_type', '样品采购', 2),
    ROW('order_purchase_type', '备料采购', 3),
    ROW('order_purchase_type', '客供采购', 4),
    ROW('order_purchase_type', '其他', 5),
    ROW('order_production_type', '订单', 1),
    ROW('order_production_type', '板单', 2),
    ROW('order_mate_source', '采购', 1),
    ROW('order_mate_source', '加工', 2),
    ROW('order_mate_source', '客供', 3),
    ROW('order_price_type', 'CMT', 1),
    ROW('order_price_type', 'FOB', 2),
    ROW('order_unit_size', 'cm', 1),
    ROW('order_unit_size', 'mm', 2),
    ROW('order_unit_size', '英寸', 3),
    ROW('order_stage', '确认用料', 1),
    ROW('order_stage', '物料到齐', 2),
    ROW('order_stage', '开裁', 3),
    ROW('order_stage', '车缝', 4),
    ROW('order_stage', '后整', 5),
    ROW('order_stage', '质检', 6),
    ROW('order_stage', '出厂', 7),
    ROW('order_stage', '交货', 8),
    ROW('partner_pay_type', '预付款', 1),
    ROW('partner_pay_type', '到货后付款', 2),
    ROW('partner_pay_type', '月结', 3),
    ROW('partner_pay_type', '款到发货', 4),
    ROW('partner_pay_type', '货到付款', 5),
    ROW('partner_invoice_type', '增值税专用票', 1),
    ROW('partner_invoice_type', '增值税普通票', 2),
    ROW('partner_invoice_type', '无', 3),
    ROW('partner_tax_rate', '0', 1),
    ROW('partner_tax_rate', '1', 2),
    ROW('partner_tax_rate', '3', 3),
    ROW('partner_tax_rate', '6', 4),
    ROW('partner_tax_rate', '9', 5),
    ROW('partner_tax_rate', '13', 6),
    ROW('partner_delivery_type', '送货上门', 1),
    ROW('partner_delivery_type', '自提', 2),
    ROW('partner_delivery_type', '快递', 3),
    ROW('partner_delivery_type', '物流', 4)
) AS seed(code,label,position_no)
JOIN dict d ON d.dict_code=seed.code AND d.deleted=0 AND d.disabled_flag=0
WHERE NOT EXISTS (SELECT 1 FROM dict_data x WHERE x.dict_id=d.id AND (x.data_value=seed.label OR x.data_label=seed.label));
COMMIT;
