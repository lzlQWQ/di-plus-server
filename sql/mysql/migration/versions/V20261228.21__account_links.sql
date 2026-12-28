-- 补齐原来只能填写历史文字的银行科目、供应商地址科目及合同关联。
-- 不根据名字猜测历史 ID。关联记录只存 ID，未关联记录仍可录入、导出原文。
ALTER TABLE basic_bank_account
    ADD COLUMN voucher_subject_id BIGINT UNSIGNED NULL DEFAULT NULL COMMENT '凭证科目 ID，空时沿用历史文字' AFTER voucher_subject_name,
    ADD KEY idx_bank_subject (voucher_subject_id, deleted);

-- 地址原有四个二级索引，余下一个优先用于合同删除时按关联键复核。
ALTER TABLE partner_supplier_address
    ADD COLUMN voucher_subject_id BIGINT UNSIGNED NULL DEFAULT NULL COMMENT '凭证科目 ID，空时沿用历史文字' AFTER voucher_subject_name,
    ADD COLUMN covenant_id BIGINT UNSIGNED NULL DEFAULT NULL COMMENT '合同条款 ID，空时沿用历史文字' AFTER covenant_name,
    ADD KEY idx_address_covenant (covenant_id, deleted);
