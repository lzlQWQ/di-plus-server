package com.diluxue.diplus.boot.module.business.sales.domain.vo;

import com.diluxue.diplus.base.common.json.annotation.SerializeAsString;

/** 审核转产追溯，仅展示有双方记录及相应字段权限的生产单号、状态。 */
public record SalesProductionVO(@SerializeAsString Long id, String orderNo, String status) {}
