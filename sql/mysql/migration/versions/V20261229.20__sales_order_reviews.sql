-- 销售订单流转。依赖 V20261228.31，停写备份后确认原约束存在且新增列不存在，仅执行一次。
-- 原已审单和结案单由单头判定全款已审，不回写历史行。若中断，恢复备份后再执行。
ALTER TABLE sales_order
  DROP CHECK chk_so_status,
  ADD CONSTRAINT chk_so_review_status CHECK (status IN ('DRAFT','SUBMITTED','APPROVED','CLOSED','VOID')),
  ADD COLUMN finance_approved tinyint unsigned NOT NULL DEFAULT 0 COMMENT '财审状态' AFTER status,
  ADD CONSTRAINT chk_so_finance CHECK (finance_approved=0 OR (finance_approved=1 AND status IN ('APPROVED','CLOSED')));
-- SUBMITTED 已提交。finance_approved 0 未财审，1 已财审。
ALTER TABLE sales_order_line
  ADD COLUMN style_approved tinyint unsigned NOT NULL DEFAULT 0 COMMENT '逐款审核状态' AFTER line_remark,
  ADD COLUMN style_finance_approved tinyint unsigned NOT NULL DEFAULT 0 COMMENT '逐款财审状态' AFTER style_approved,
  ADD COLUMN line_closed tinyint unsigned NOT NULL DEFAULT 0 COMMENT '明细关闭状态' AFTER style_finance_approved,
  ADD CONSTRAINT chk_so_review_line CHECK (style_approved IN (0,1) AND style_finance_approved IN (0,1) AND line_closed IN (0,1));
-- style_finance_approved 0 未逐款财审，1 已逐款财审。
-- style_approved 0 未逐款审核，1 已逐款审核。line_closed 0 开放，1 关闭未配余量。
