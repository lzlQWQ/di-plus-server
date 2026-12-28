-- 供应链检验来源与缺陷图片，依赖 V20261228.13。停写备份后核实新列未存在，禁止重放。
-- 旧检验的空来源类型按收货处理，不改既有收货、占用和流水。核对旧单数量及额度；失败时停写并恢复备份。
ALTER TABLE supply_record
    ADD COLUMN source_type varchar(16) NULL COMMENT '检验来源类型' AFTER source_id,
    ADD COLUMN defect_images varchar(200) NULL COMMENT '缺陷图片文件编号' AFTER defect;
-- source_type 为 RECEIPT 收货、PURCHASE 采购行、MATERIAL 物料档案、INBOUND 已入库批次。其余业务保持空值。
-- inspection_type 追加 EXEMPT 分类免检。缺陷图片仅存文件管理主键，最多九个，英文逗号分隔。
