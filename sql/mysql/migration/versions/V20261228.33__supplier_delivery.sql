-- 面料、辅料送货，依赖 V20261228.20。停写备份并核对四列均不存在后整句执行，禁止重放。
-- 现有收货不回填送货来源。本次不新增授权、不改变单据状态或库存。
ALTER TABLE supply_record
    ADD COLUMN roll_number varchar(200) NULL COMMENT '供应商送货卷号' AFTER batch,
    ADD COLUMN supplier_no varchar(200) NULL COMMENT '供应商原送货单号' AFTER roll_number,
    ADD COLUMN gross_weight decimal(24,10) unsigned NULL COMMENT '送货毛重（千克）' AFTER supplier_no,
    ADD COLUMN net_weight decimal(24,10) unsigned NULL COMMENT '送货净重（千克）' AFTER gross_weight,
    ADD CONSTRAINT chk_supply_delivery_weight CHECK (gross_weight IS NULL OR net_weight IS NULL OR gross_weight >= net_weight);
-- kind 追加 FabricDelivery 面料送货、AccessoryDelivery 辅料送货。
-- Receipt.source_id 可空，非空引用同一采购行的送货批次。source_type 新增 DELIVERY 仅供检验，不产生出入库额度。
-- 核对旧记录新增列全空、原表行数与原有流水不变。失败时暂停服务并从执行前备份恢复，保留之后的业务写入。
